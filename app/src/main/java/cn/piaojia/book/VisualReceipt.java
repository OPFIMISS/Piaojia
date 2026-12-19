package cn.piaojia.book;

import java.util.*;

/** A payment-window lookup can only enrich an existing amount. Ignore the Android status
 * strip (including decimal network speeds), then join glyphs on the same physical line. */
final class VisualReceipt {
    private static List<LocalOcr.Line> paymentLines(List<LocalOcr.Line> lines,int width){
        List<LocalOcr.Line> visible=new ArrayList<>();
        for(LocalOcr.Line l:lines){
            if(l.cy()<width*.084f&&l.h()<width*.064f&&!Trade.has(l.text,PaymentPage.SUCCESS))continue;
            visible.add(l);
        }
        visible.sort(Comparator.comparingInt(LocalOcr.Line::cy));
        List<LocalOcr.Line> out=new ArrayList<>();
        for(int i=0;i<visible.size();){
            LocalOcr.Line first=visible.get(i);
            int end=i+1;
            while(end<visible.size()&&visible.get(end).cy()-first.cy()<=Math.max(3,Math.min(first.h(),visible.get(end).h())*.52f))end++;
            List<LocalOcr.Line> group=new ArrayList<>(visible.subList(i,end));
            group.sort(Comparator.comparingInt(l->l.left));
            LocalOcr.Line line=null;
            for(LocalOcr.Line l:group){
                if(line==null||l.left-line.right>Math.max(width*.043f,Math.min(l.h(),line.h())*.90f)){
                    line=new LocalOcr.Line(l.left,l.top,l.right,l.bottom);out.add(line);
                    line.score=1;line.min=1;
                }
                line.text+=l.text;line.top=Math.min(line.top,l.top);line.bottom=Math.max(line.bottom,l.bottom);
                line.right=Math.max(line.right,l.right);line.score=Math.min(line.score,l.score);
                line.min=Math.min(line.min,l.min);line.disputed|=l.disputed;
            }
            i=end;
        }
        return out;
    }
    static final class Result {
        final String name;
        final long amount;
        Result(String name,long amount){this.name=name;this.amount=amount;}
    }
    static final String BLANK="支付窗口暂未显示文字",NO_TOTAL="图中未找到付款金额",NO_NAME="图中未读到可靠的商户名称";
    private static final String MISMATCH="图中金额与原账不符",MULTIPLE="图中出现多个金额",
            MULTIPLE_ANCHORS="图中有多处付款金额",MULTIPLE_NAMES="图中出现多个商户候选";
    static boolean conflicting(String issue){
        return MISMATCH.equals(issue)||MULTIPLE.equals(issue)||MULTIPLE_ANCHORS.equals(issue)||MULTIPLE_NAMES.equals(issue);
    }
    static final class Analysis {
        final Result result;
        final String issue;
        Analysis(String reason){result=null;issue=reason;}
        Analysis(String name,long amount){result=new Result(name,amount);issue="";}
    }
    static String visualName(List<LocalOcr.Line> source,int w,long amount){
        Result result=read(source,w,amount,false);
        return result==null?"":result.name;
    }
    static Result read(List<LocalOcr.Line> source,int w,long expected,boolean early){
        return analyze(source,w,expected,early).result;
    }
    // Accept only a high-confidence label and its own value, including two-column layouts.
    private static Payee labelledName(List<LocalOcr.Line> lines,int width){
        StringBuilder fields=new StringBuilder();
        String label="(?:收款方(?:全称|名称)?|收款商户|商户(?:名称|全称|简称)|商家(?:名称|全称|简称)|交易对方|收款单位)";
        for(int i=0;i<lines.size();i++){
            LocalOcr.Line l=lines.get(i);
            if(!reliable(l,width))continue;
            String field=PaymentPage.canonical(l.text);
            if(!field.matches(label+".*"))continue;
            if(field.matches(label+":?")){
                if(i+1>=lines.size())continue;
                LocalOcr.Line value=lines.get(i+1);
                if(!reliable(value,width)||Math.abs(l.cy()-value.cy())>Math.min(l.h(),value.h())*.55f||value.left<l.right)continue;
                field+=":"+PaymentPage.canonical(value.text);
            }
            fields.append(field).append('\n');
        }
        return Payee.explicit(fields.toString());
    }
    private static boolean reliable(LocalOcr.Line l,int width){
        return !l.disputed&&l.score>=.90f&&l.min>=.56f&&l.h()>=width*.021f;
    }
    static Analysis analyze(List<LocalOcr.Line> source,int w,long expected,boolean early){
        if(w<=0||expected<0||expected==0&&!early)return new Analysis("没有可核对的原账");
        List<LocalOcr.Line> lines=paymentLines(source,w);
        if(lines.isEmpty())return new Analysis(BLANK);
        StringBuilder visible=new StringBuilder();
        for(LocalOcr.Line l:lines)visible.append(l.text).append('\n');
        String text=PaymentPage.canonical(visible.toString());
        boolean resultCard=resultCard(text,expected);
        if((PaymentPage.unsafe(text)&&!resultCard)||Trade.has(text,"收款成功|已收款|退款|转账|红包|收款到账|已存入零钱|聊天信息"))
            return new Analysis("已排除非付款结果图像");
        if(early&&!Trade.has(text,"支付成功|付款成功|扣款成功|交易成功"))return new Analysis("图中缺少支付成功标志");
        Set<Long> totals=PaymentPage.totals(text);
        if(totals.isEmpty())return new Analysis(NO_TOTAL);
        if(totals.size()!=1)return new Analysis(MULTIPLE);
        long amount=totals.iterator().next();
        if(expected>0&&amount!=expected)return new Analysis(MISMATCH);
        int anchor=-1;
        for(int i=0;i<lines.size();i++){
            LocalOcr.Line l=lines.get(i);
            if(l.disputed||l.h()<w*.05f||l.score<.80f||Math.abs((l.left+l.right)/2f-w/2f)>w*.2f||
                    !PaymentPage.matches(PaymentPage.canonical(l.text),amount))continue;
            if(early&&(l.score<.90f||l.min<.50f))return new Analysis("金额识别置信度不足");
            if(anchor>=0)return new Analysis(MULTIPLE_ANCHORS);
            anchor=i;
        }
        if(anchor<0)return new Analysis("无法确认付款金额的位置或读数");
        Payee fieldName=labelledName(lines,w);
        if(fieldName.conflict)return new Analysis(MULTIPLE_NAMES);
        if(PaymentPage.validName(fieldName.name))return new Analysis(fieldName.name,amount);
        LocalOcr.Line total=lines.get(anchor);
        Set<String> candidates=new LinkedHashSet<>();
        for(int index:new int[]{anchor-1,anchor+1,anchor-2,anchor+2}){
            if(index<0||index>=lines.size())continue;
            LocalOcr.Line name=lines.get(index);
            if(name.disputed||name.score<.9f||name.min<.56f||Math.abs(name.cy()-total.cy())>w*.31f||
               name.h()<w*.022f||Math.abs((name.left+name.right)/2f-w/2f)>w*.22f)continue;
            String field=PaymentPage.canonical(name.text);
            if(index>0&&PaymentPage.canonical(lines.get(index-1).text).matches("(?:商品说明|商品名称|摘要|备注|扣费内容|支付方式|付款方式|付款人|付款方):?"))continue;
            String candidate=PaymentPage.counterparty(field+"\n"+total.text+"\n完成",amount,true);
            if(candidate.isEmpty())continue;
            candidates.add(candidate);
        }
        // A custom payment surface may expose only the app name, payment method,
        // amount and a transaction-details affordance. The app name is useful
        // evidence when it is isolated in the upper part of that same result card.
        if(resultCard&&candidates.isEmpty()){
            for(LocalOcr.Line line:lines){
                if(line.cy()>=total.cy()-w*.08f||line.cy()>w*.56f||!reliable(line,w))continue;
                String value=PaymentPage.canonical(line.text);
                if(Trade.has(value,"支付|付款|零钱|余额|银行卡|花呗|交易|详情|完成|成功|订单|优惠|服务|会员|下单|打开|返回"))continue;
                Payee isolated=Payee.isolated(value);
                if(PaymentPage.validName(isolated.name))candidates.add(isolated.name);
            }
        }
        Set<String> names=candidates;
        if(names.isEmpty())return new Analysis(NO_NAME);
        return names.size()==1?new Analysis(names.iterator().next(),amount):new Analysis(MULTIPLE_NAMES);
    }
    private static boolean resultCard(String text,long amount){
        if(amount<=0||text.length()>900||!PaymentPage.matches(text,amount))return false;
        if(!Trade.has(text,"交易详情|使用(?:零钱|银行卡|余额宝|余额|花呗|信用卡|储蓄卡)支付"))return false;
        return !Trade.has(text,"确认付款|确认支付|立即付款|立即支付|待付款|待支付|输入密码|验证码|付款码|收款码|退款|转账|收款成功|已收款|聊天信息");
    }
    private VisualReceipt(){}
}
