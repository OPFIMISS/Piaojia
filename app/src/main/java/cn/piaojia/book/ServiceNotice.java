package cn.piaojia.book;

import java.util.*;
import java.util.regex.*;

/** WeChat Pay Score can announce the provider before a final price exists.
 * Never create a bill here. An unlinked provider is only a user-confirmable draft. */
final class ServiceNotice {
    static final long TTL=90_000L;
    private static final Pattern ORDER=Pattern.compile("(?:服务订单号|服务单号|商户订单号|商户单号|订单号)[:\\s]*([a-zA-Z0-9_-]{8,80})(?=\\s|[,;。]|$)");
    private static final List<ServiceNotice> recent=new ArrayList<>();
    private final long at;
    private final String order;
    private final Payee merchant;
    private ServiceNotice(long at,String order,Payee merchant){
        this.at=at;this.order=order;this.merchant=merchant;
    }
    private static String order(String text){
        Matcher ids=ORDER.matcher(text);
        String result="";
        while(ids.find()){
            String next=Book.key(ids.group(1));
            if(!result.isEmpty()&&!result.equals(next))return "";
            result=next;
        }
        return result;
    }
    static synchronized void clear(){recent.clear();}
    static synchronized void expire(long now){recent.removeIf(item->now<item.at||now-item.at>=TTL);}
    static synchronized boolean remember(String channel,String title,String text,long at){
        if(!"微信".equals(channel)||!title.matches("微信支付(?:分)?(?:服务使用通知|服务通知|通知|服务)?")||
                !Trade.has(title+"\n"+text,"服务使用通知|先享后付服务通知")||!Trade.has(text,"服务商家|服务商户")||
                Trade.has(text,"签约|取消|关闭|退款|失败|待支付|支付成功|扣款成功|扣费成功|验证码")||
                DebitNotice.actualLine(text)||!PaymentPage.totals(text).isEmpty())return false;
        String value=PaymentPage.canonical(text);
        Payee merchant=Payee.explicit(value);
        if(!merchant.explicit||!PaymentPage.validName(merchant.name))return false;
        expire(at);
        String order=order(value);
        recent.removeIf(item->item.order.equals(order)&&item.merchant.name.equals(merchant.name));
        if(recent.size()>=6)recent.remove(0);
        recent.add(new ServiceNotice(at,order,merchant));
        return true;
    }
    static synchronized void match(Trade t,String title,String text){
        if(recent.isEmpty()||!t.backgroundDebit||t.bankNotice||!"微信".equals(t.channel)||t.amount<=0||t.pending)return;
        expire(t.time);
        String key=order(PaymentPage.canonical(text));
        boolean score=Trade.has(title+"\n"+text,"微信支付分|先享后付|先购后付|先用后付|通过零钱扣款");
        List<ServiceNotice> matches=new ArrayList<>();
        for(ServiceNotice item:recent){
            if(!key.isEmpty()&&!item.order.isEmpty()){
                if(item.order.equals(key))matches.add(item);
            }else if(score)matches.add(item);
        }
        boolean linked=!key.isEmpty()&&matches.stream().anyMatch(item->item.order.equals(key));
        if(linked)matches.removeIf(item->!item.order.equals(key));
        recent.removeAll(matches);
        if(matches.size()!=1||t.payee.conflict||t.payee.explicit)return;
        Payee merchant=matches.get(0).merchant;
        if(linked){
            t.payee=merchant;t.name=merchant.name;t.cat=Trade.category(t.name,t.kind);t.serviceMatched=true;
        }else if(t.payee==Payee.NONE)t.serviceCandidate=merchant.name;
    }
}
