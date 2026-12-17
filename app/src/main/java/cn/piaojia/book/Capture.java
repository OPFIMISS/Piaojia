package cn.piaojia.book;

import android.service.notification.*;
import android.app.Notification;
import android.os.*;
import android.content.*;
import java.util.*;

public class Capture extends NotificationListenerService {
    static final String WX="com.tencent.mm", ALI="com.eg.android.AlipayGphone";
    static volatile boolean bound;
    public void onListenerConnected(){bound=true;}
    public void onListenerDisconnected(){bound=false;try{requestRebind(new ComponentName(this,Capture.class));}catch(Exception ignored){}}
    public void onDestroy(){bound=false;super.onDestroy();}
    static String channel(String pkg){return WX.equals(pkg)?"微信":ALI.equals(pkg)?"支付宝":null;}
    static void add(Set<String> lines,CharSequence s){if(s!=null&&!s.toString().trim().isEmpty())lines.add(s.toString().trim());}
    @Override public void onNotificationPosted(StatusBarNotification n){
        String channel=channel(n.getPackageName());if(channel==null)return;
        Notification v=n.getNotification();
        if((v.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT))!=0)return;
        Bundle e=v.extras;if(e==null)return;
        String title=String.valueOf(e.getCharSequence(Notification.EXTRA_TITLE,"")).trim();
        LinkedHashSet<String> body=new LinkedHashSet<>();
        add(body,e.getCharSequence(Notification.EXTRA_BIG_TEXT));add(body,e.getCharSequence(Notification.EXTRA_TEXT));
        CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if(lines!=null)for(CharSequence line:lines)add(body,line);
        Parcelable[] ms=e.getParcelableArray(Notification.EXTRA_MESSAGES);
        if(ms!=null&&ms.length>0&&ms[ms.length-1] instanceof Bundle msg)add(body,msg.getCharSequence("text"));
        add(body,e.getCharSequence(Notification.EXTRA_SUB_TEXT));
        CharSequence bigTitle=e.getCharSequence(Notification.EXTRA_TITLE_BIG);
        if(bigTitle!=null&&!title.contentEquals(bigTitle)&&
           (bigTitle.toString().matches(".*(?:商户|商家|收款方|交易对方|扣费服务).*")))add(body,bigTitle);
        if(v.tickerText!=null&&v.tickerText.toString().matches(".*(?:商户|商家|收款方|交易对方|扣费服务|向.+付款|向.+支付).*"))add(body,v.tickerText);
        String text=String.join("\n",body);long time=n.getPostTime();String key=n.getKey();
        if(text.length()>8000)return;
        Book.io.execute(()->{
            Trade t=Trade.parse(channel,title,text,"通知",time);
            if(t!=null&&Book.get(this).cfg().optBoolean("listen",true)){getSharedPreferences("local",0).edit().putLong("lastNotice",System.currentTimeMillis()).apply();Book.get(this).record(t,key+":"+time+":"+t.amount+":"+t.kind);}
        });
    }
}

