package cn.piaojia.book;

import android.service.notification.*;
import android.app.Notification;
import android.os.*;
import android.content.*;
import java.util.*;

public class Capture extends NotificationListenerService {
    static final String WX="com.tencent.mm", ALI="com.eg.android.AlipayGphone";
    static volatile boolean bound;
    private static Capture active;
    @Override public void onListenerConnected(){
        super.onListenerConnected();
        active=this;bound=true;
        getSharedPreferences("local",MODE_PRIVATE).edit().putLong("noticeConnectedAt",System.currentTimeMillis()).apply();
        AccessState.signal(this);
    }
    private void disconnect(){
        if(active!=this)return;
        active=null;bound=false;
        ServiceNotice.clear();
        AccessState.signal(this);
        AccessState.disconnected(this);
    }
    @Override public void onListenerDisconnected(){disconnect();super.onListenerDisconnected();}
    @Override public void onDestroy(){disconnect();super.onDestroy();}
    static String channel(String pkg){return WX.equals(pkg)?"微信":ALI.equals(pkg)?"支付宝":null;}
    static String smsPackage(Context context){
        try{return android.provider.Telephony.Sms.getDefaultSmsPackage(context);}
        catch(RuntimeException unavailable){return null;}
    }
    private void bankNotification(StatusBarNotification n,Notification notification,Bundle e){
        SharedPreferences local=getSharedPreferences("local",MODE_PRIVATE);
        if(!local.getBoolean("bankAlerts",false)||!n.getPackageName().equals(smsPackage(this)))return;
        String title=String.valueOf(e.getCharSequence(Notification.EXTRA_TITLE,"")).trim();
        Parcelable[] messages=e.getParcelableArray(Notification.EXTRA_MESSAGES);
        Bundle latest=messages!=null&&messages.length>0&&messages[messages.length-1] instanceof Bundle item?item:null;
        String sender=latest==null?"":String.valueOf(latest.getCharSequence("sender","")).trim();
        if(latest!=null&&Build.VERSION.SDK_INT>=28&&latest.getParcelable("sender_person") instanceof android.app.Person person&&person.getName()!=null)
            sender=person.getName().toString();
        CharSequence text=latest==null?e.getCharSequence(Notification.EXTRA_BIG_TEXT):latest.getCharSequence("text");
        if(text==null||text.length()==0)text=e.getCharSequence(Notification.EXTRA_TEXT);
        if(text==null||text.length()>560)return;
        String who=sender.isEmpty()?title:sender;
        String body=text.toString();
        if(!DebitNotice.bankSender(who,body))return;
        long at=n.getPostTime(),messageAt=latest==null?0:latest.getLong("time",0);
        String key=n.getKey();long when=notification.when;
        Book.io.execute(()->{
            if(!local.getBoolean("bankAlerts",false)||!Book.get(this).cfg().optBoolean("listen",true))return;
            Trade debit=DebitNotice.bank(who,body,at);
            if(debit==null)return;
            debit.noticeKeys=Match.noticeKeys(key,when,at,messageAt);
            local.edit().putLong("lastBank",System.currentTimeMillis()).putLong("lastNotice",System.currentTimeMillis()).apply();
            Book.get(this).record(debit,key+"|sms|"+(messageAt>0?messageAt:at)+"|"+debit.amount);
        });
    }
    static void add(Set<String> lines,CharSequence s){if(s!=null&&!s.toString().trim().isEmpty())lines.add(s.toString().trim());}
    @Override public void onNotificationPosted(StatusBarNotification n){
        String channel=channel(n.getPackageName());
        if(channel==null&&!getSharedPreferences("local",MODE_PRIVATE).getBoolean("bankAlerts",false))return;
        Notification v=n.getNotification();
        if((v.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return;
        Bundle e=v.extras;if(e==null)return;
        if(channel==null){bankNotification(n,v,e);return;}
        String rawTitle=String.valueOf(e.getCharSequence(Notification.EXTRA_TITLE,"")).trim();
        String expanded=String.valueOf(e.getCharSequence(Notification.EXTRA_TITLE_BIG,"")).trim();
        String conversation=String.valueOf(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE,""));
        Parcelable[] ms=e.getParcelableArray(Notification.EXTRA_MESSAGES);
        Bundle latest=ms!=null&&ms.length>0&&ms[ms.length-1] instanceof Bundle message?message:null;
        String sender=latest==null?"":String.valueOf(latest.getCharSequence("sender",""));
        long messageTime=latest==null?0:latest.getLong("time",0);
        if(latest!=null&&Build.VERSION.SDK_INT>=28&&latest.getParcelable("sender_person") instanceof android.app.Person person&&person.getName()!=null)
            sender=person.getName().toString();
        String title=Trade.noticeTitle(channel,rawTitle,sender,conversation,expanded);
        LinkedHashSet<String> body=new LinkedHashSet<>();
        boolean groupedMessages=ms!=null&&ms.length>1,multipleLines=false;
        if(latest!=null)add(body,latest.getCharSequence("text"));
        if(!groupedMessages){
            add(body,e.getCharSequence(Notification.EXTRA_BIG_TEXT));add(body,e.getCharSequence(Notification.EXTRA_TEXT));
        }
        CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if(lines!=null&&(ms==null||ms.length==0)){
            int payments=0,last=0;
            for(int index=0;index<lines.length;index++){
                if(lines[index]!=null&&Trade.paymentLine(lines[index].toString())){
                    payments++;last=index;
                }
            }
            multipleLines=payments>1;
            if(multipleLines)body.clear();
            for(int index=multipleLines?last:0;index<lines.length;index++)add(body,lines[index]);
        }
        boolean grouped=groupedMessages||multipleLines;
        String subText=String.valueOf(e.getCharSequence(Notification.EXTRA_SUB_TEXT,""));
        String ticker=v.tickerText==null?"":v.tickerText.toString();
        String summary=String.valueOf(e.getCharSequence(Notification.EXTRA_SUMMARY_TEXT,""));
        long when=v.when;
        String text=String.join("\n",body);long time=n.getPostTime();String key=n.getKey();
        if(text.length()>8000)return;
        Book.io.execute(()->{
            if(!Book.get(this).cfg().optBoolean("listen",true))return;
            if(ServiceNotice.remember(channel,title,text,time)){
                new Handler(Looper.getMainLooper()).postDelayed(()->ServiceNotice.expire(System.currentTimeMillis()),ServiceNotice.TTL);
                return;
            }
            Trade t=Trade.parse(channel,title,text,"通知",time);
            if(!grouped&&(t==null||t.amount==0)&&!DebitNotice.blocked(text)&&
                    !Trade.has(text,"退款|转账|红包|已到账|收款成功")){
                // Some Android layouts put the entire charge in the expanded title or ticker.
                for(String extra:new String[]{expanded,subText,summary,ticker}){
                    if(extra.isEmpty()||extra.equals(title)||extra.length()>500||!DebitNotice.actualLine(extra))continue;
                    Trade candidate=Trade.parse(channel,title,extra+"\n"+text,"通知",time);
                    if(candidate!=null&&candidate.backgroundDebit){t=candidate;break;}
                }
            }
            if(t==null||t.amount==0){
                Trade update=Trade.supplement(channel,title,text,time);
                // A name-only refresh may move the label from the body to Android's
                // summary or expanded fields. Keep the original notification identity.
                if(update==null&&!grouped&&text.length()<=500&&!DebitNotice.blocked(text)&&
                        !Trade.has(text,"服务使用通知|退款|转账|红包|验证码|待扣|失败|取消|收款成功|内容已隐藏")){
                    LinkedHashSet<String> details=new LinkedHashSet<>();
                    add(details,text);
                    for(String extra:new String[]{expanded,subText,summary,ticker}){
                        if(extra.length()<=500&&Trade.has(extra,Payee.RECIPIENT))add(details,extra);
                    }
                    if(details.size()>(text.isEmpty()?0:1))update=Trade.supplement(channel,title,String.join("\n",details),time);
                }
                if(update!=null)t=update;
            }
            if(t==null){
                String reason=Trade.unreadable(channel,title,text);
                if(!reason.isEmpty())RecognitionLog.record(this,Book.uuid(),channel,"通知",reason);
                return;
            }
            if(!grouped&&t.kind.equals("out")&&t.amount>0&&!t.pending&&!t.supplementOnly){
                Payee extra=Payee.withExtras(t,title,expanded,ticker,summary,subText);
                if(extra!=t.payee){
                    t.payee=extra;t.name=extra.name.isEmpty()?channel+"支付":extra.name;
                    t.cat=Trade.category(t.name,t.kind);
                }
            }
            t.noticeKeys=Match.noticeKeys(key,when,time,messageTime);
            ServiceNotice.match(t,title,text);
            if(t.payee==Payee.NONE&&"out".equals(t.kind)&&!t.supplementOnly){
                if(grouped)t.noticeReason="合并通知的最后一笔未提供可用商户";
                else if(Trade.has(text,Payee.RECIPIENT))t.noticeReason="通知有商户标签，未读到可靠名称";
                else if(Trade.has(text,Payee.DESCRIPTION))t.noticeReason="通知缺少商户，已排除商品和扣费内容";
                else t.noticeReason="通知正文和展开字段均未读到商户";
            }
            if(!t.supplementOnly)getSharedPreferences("local",0).edit().putLong("lastNotice",System.currentTimeMillis()).apply();
            Book.get(this).record(t,key+":"+(groupedMessages&&messageTime>0?messageTime:time)+":"+t.amount+":"+t.kind+":"+t.ref);
        });
    }
}

