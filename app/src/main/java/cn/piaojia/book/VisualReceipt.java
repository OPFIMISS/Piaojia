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
    static String visualName(List<LocalOcr.Line> source,int w,long amount){
        Result result=read(source,w,amount,false);
        return result==null?"":result.name;
    }
    static Result read(List<LocalOcr.Line> source,int w,long expected,boolean early){
        if(w<=0||expected<0||expected==0&&!early)return null;
        List<LocalOcr.Line> lines=paymentLines(source,w);
        StringBuilder visible=new StringBuilder();
        for(LocalOcr.Line l:lines)visible.append(l.text).append('\n');
        String text=PaymentPage.canonical(visible.toString());
        if(PaymentPage.unsafe(text)||Trade.has(text,"收款成功|已收款|退款|转账|红包|收款到账|已存入零钱|聊天信息"))return null;
        if(early&&!Trade.has(text,"支付成功|付款成功|扣款成功|交易成功"))return null;
        Set<Long> totals=PaymentPage.totals(text);
        if(totals.size()!=1)return null;
        long amount=totals.iterator().next();
        if(expected>0&&amount!=expected)return null;
        int anchor=-1;
        for(int i=0;i<lines.size();i++){
            LocalOcr.Line l=lines.get(i);
            if(l.disputed||l.h()<w*.05f||l.score<.80f||Math.abs((l.left+l.right)/2f-w/2f)>w*.2f||
                    !PaymentPage.matches(PaymentPage.canonical(l.text),amount))continue;
            if(early&&(l.score<.90f||l.min<.50f))return null;
            if(anchor>=0)return null;
            anchor=i;
        }
        if(anchor<0)return null;
        LocalOcr.Line total=lines.get(anchor);
        for(int index:new int[]{anchor-1,anchor+1,anchor-2}){
            if(index<0||index>=lines.size())continue;
            LocalOcr.Line name=lines.get(index);
            if(name.disputed||name.score<.9f||name.min<.56f||Math.abs(name.cy()-total.cy())>w*.31f||
               name.h()<w*.022f||Math.abs((name.left+name.right)/2f-w/2f)>w*.22f)continue;
            String candidate=PaymentPage.counterparty(name.text+"\n"+total.text+"\n完成",amount,true);
            if(!candidate.isEmpty())return new Result(candidate,amount);
        }
        return null;
    }
    private VisualReceipt(){}
}
