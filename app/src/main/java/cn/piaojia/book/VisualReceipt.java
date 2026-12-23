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
            for(int k=0;k<group.size();k++){
                LocalOcr.Line l=group.get(k);
                // A wordmark and a card title share a baseline. Drop the icon before
                // joining glyphs so its text and low confidence cannot taint the title.
                if(k==0&&group.size()>1&&icon(l,width)){
                    LocalOcr.Line next=group.get(1);
                    if(next.left>=width*.135f&&next.left<width*.27f&&next.w()>=width*.067f&&
                            next.left>=l.right&&next.h()>=width*.025f)continue;
                }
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
        final String name,evidence;
        final long amount;
        Result(String name,long amount,String evidence){this.name=name;this.amount=amount;this.evidence=evidence;}
    }
    static final String BLANK="支付窗口暂未显示文字",NO_TOTAL="图中未找到付款金额",NO_NAME="图中未读到可靠的商户名称";
    static final String ICON_ONLY="已排除图标小字，未读到完整店名",DISPUTED="两次识别的商户名称不一致";
    private static final String MISMATCH="图中金额与原账不符",MULTIPLE="图中出现多个金额",
            MULTIPLE_ANCHORS="图中有多处付款金额",MULTIPLE_NAMES="图中出现多个商户候选";
    static boolean conflicting(String issue){
        return MISMATCH.equals(issue)||MULTIPLE.equals(issue)||MULTIPLE_ANCHORS.equals(issue)||MULTIPLE_NAMES.equals(issue);
    }
    static final class Analysis {
        final Result result;
        final String issue;
        Analysis(String reason){result=null;issue=reason;}
        Analysis(String name,long amount,String evidence){result=new Result(name,amount,evidence);issue="";}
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
        String label="(?:"+Payee.RECIPIENT+")";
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
    private static boolean icon(LocalOcr.Line line,int width){
        if(line.text.matches("[¥￥+\\-\\d.]+"))return false;
        return line.left<width*.12f&&line.right<=width*.15f&&line.w()<=width*.085f;
    }
    private static boolean titleSize(LocalOcr.Line line,int w){
        if(!reliable(line,w)||icon(line,w)||line.h()<w*.024f)return false;
        String word=line.text.replaceAll("\\s+","");
        // A tiny high-confidence brand printed inside a logo is not a title.
        if(word.matches("[A-Za-z0-9]{3,}")){
            if(line.h()<w*.03f||line.w()<w*.082f||line.w()<word.length()*line.h()*.30f)return false;
        }
        return true;
    }
    private static Analysis card(List<LocalOcr.Line> lines,int w,int method,int anchor,long amount){
        LocalOcr.Line payment=lines.get(method),total=lines.get(anchor);
        if(!reliable(payment,w)||Math.abs((payment.left+payment.right)/2f-w/2f)>w*.18f||
                total.cy()-payment.cy()>w*.26f||method!=anchor-1)return new Analysis(NO_NAME);
        // A previous card's footer can be above the current title. Only inspect
        // named fields below this charge, up to the next card boundary.
        int end=anchor+1;
        while(end<lines.size()){
            LocalOcr.Line line=lines.get(end);
            if(line.cy()-total.cy()>w*.62f||Trade.has(line.text,"查看订单详情|查看交易详情|我的账单|留言|服务使用通知"))break;
            end++;
        }
        Payee field=labelledName(lines.subList(anchor+1,end),w);
        if(field.conflict)return new Analysis(MULTIPLE_NAMES);
        if(PaymentPage.validName(field.name))return new Analysis(field.name,amount,"已核对同张付款卡片的商户字段");
        if(method<1)return new Analysis(NO_NAME);
        LocalOcr.Line header=lines.get(method-1);
        if(icon(header,w))return new Analysis(ICON_ONLY);
        if(header.disputed)return new Analysis(DISPUTED);
        if(!titleSize(header,w)||header.left<w*.115f||header.left>w*.65f||
                payment.cy()-header.cy()<w*.05f||payment.cy()-header.cy()>w*.36f)return new Analysis(NO_NAME);
        if(method>=2){
            LocalOcr.Line before=lines.get(method-2);
            if(PaymentPage.canonical(before.text).matches(Payee.CAPTION+"|(?:"+Payee.RECIPIENT+"):?")||
                    !icon(before,w)&&Math.abs(before.cy()-header.cy())<=header.h()*.60f)return new Analysis(NO_NAME);
        }
        String title=PaymentPage.canonical(header.text);
        String name=Payee.isolated(title).name;
        if(!PaymentPage.validName(name))return new Analysis(NO_NAME);
        return new Analysis(name,amount,"已核对付款卡片标题、付款方式与金额");
    }
    static Analysis analyze(List<LocalOcr.Line> source,int w,long expected,boolean early){
        if(w<=0||expected<0||expected==0&&!early)return new Analysis("没有可核对的原账");
        List<LocalOcr.Line> lines=paymentLines(source,w);
        if(lines.isEmpty())return new Analysis(BLANK);
        StringBuilder visible=new StringBuilder();
        for(LocalOcr.Line l:lines)visible.append(l.text).append('\n');
        String text=PaymentPage.canonical(visible.toString());
        if(Trade.has(text,"支付成功|付款成功"))text=text.replace("对方已收款","");
        if(Trade.has(text,"收款成功|已收款|退款|转账|红包|收款到账|已存入零钱|聊天|输入框|按住说话|发送消息")||
                PaymentPage.datedCard(text)&&!PaymentPage.successPanel(text))
            return new Analysis("已排除非付款结果图像");
        if(early&&!Trade.has(text,"支付成功|付款成功|扣款成功|交易成功"))return new Analysis("图中缺少支付成功标志");
        Set<Long> totals=PaymentPage.totals(text);
        if(totals.isEmpty())return new Analysis(NO_TOTAL);
        if(totals.size()!=1)return new Analysis(MULTIPLE);
        long amount=totals.iterator().next();
        if(expected>0&&amount!=expected)return new Analysis(MISMATCH);
        int anchor=-1,method=-1;
        for(int i=0;i<lines.size();i++){
            LocalOcr.Line l=lines.get(i);
            if(PaymentPage.cardMethod(PaymentPage.canonical(l.text))){
                if(method>=0)return new Analysis(MULTIPLE_ANCHORS);
                method=i;
            }
            if(l.disputed||l.h()<w*.05f||l.score<.80f||Math.abs((l.left+l.right)/2f-w/2f)>w*.2f||
                    !PaymentPage.matches(PaymentPage.canonical(l.text),amount))continue;
            if(early&&(l.score<.90f||l.min<.50f))return new Analysis("金额识别置信度不足");
            if(anchor>=0)return new Analysis(MULTIPLE_ANCHORS);
            anchor=i;
        }
        if(anchor<0)return new Analysis("无法确认付款金额的位置或读数");
        if(method>=0&&method<anchor&&expected>0){
            String controls=text.replaceAll("(?m)^(?:我的账单|支付服务|优惠|(?:查看)?(?:交易|账单)详情[>›]?|按时支付[^\\n]*支付分记录)$","");
            if(PaymentPage.unsafe(controls)||Trade.has(text,"服务使用通知|待扣|扣款前|未扣款"))return new Analysis("已排除非付款结果图像");
            return card(lines,w,method,anchor,amount);
        }
        if(PaymentPage.unsafe(text)||!Trade.has(text,PaymentPage.SUCCESS+"|"+PaymentPage.FINISH))
            return new Analysis("已排除非付款结果图像");
        Payee fieldName=labelledName(lines,w);
        if(fieldName.conflict)return new Analysis(MULTIPLE_NAMES);
        if(PaymentPage.validName(fieldName.name))return new Analysis(fieldName.name,amount,"已核对收款方字段与金额");
        LocalOcr.Line total=lines.get(anchor);
        Set<String> candidates=new LinkedHashSet<>();
        for(int index:new int[]{anchor-1,anchor+1,anchor-2,anchor+2}){
            if(index<0||index>=lines.size())continue;
            LocalOcr.Line name=lines.get(index);
            if(!titleSize(name,w)||Math.abs(name.cy()-total.cy())>w*.31f||
               Math.abs((name.left+name.right)/2f-w/2f)>w*.22f)continue;
            String field=PaymentPage.canonical(name.text);
            if(index>0&&PaymentPage.canonical(lines.get(index-1).text).matches(Payee.CAPTION))continue;
            String candidate=PaymentPage.counterparty(field+"\n"+total.text+"\n完成",amount,true);
            if(candidate.isEmpty())continue;
            candidates.add(candidate);
        }
        if(candidates.isEmpty())return new Analysis(NO_NAME);
        return candidates.size()==1?new Analysis(candidates.iterator().next(),amount,"已核对支付结果页的金额相邻名称"):new Analysis(MULTIPLE_NAMES);
    }
    private VisualReceipt(){}
}
