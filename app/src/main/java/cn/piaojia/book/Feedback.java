package cn.piaojia.book;

import android.app.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.display.DisplayManager;
import org.json.*;
import java.util.*;
final class Feedback {
    static final String CH="entries2",NOTICE="plans";
    static final Handler main=new Handler(Looper.getMainLooper());
    static ReceiptBanner current;
    static int dp(Context c,int x){return Math.round(c.getResources().getDisplayMetrics().density*x);}
    static PendingIntent open(Context c,String id){
        return PendingIntent.getActivity(c,id.hashCode(),new Intent(c,Main.class).putExtra("route",id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static String cash(long cents){return String.format(Locale.CHINA,"¥%,.2f",cents/100d);}
    static final String DEMO="preview-feedback-2";
    static final Map<String,Runnable> waiting=new HashMap<>();
    private static int ticket;
    static int channel(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CH);
        if(channel==null){
            channel=new NotificationChannel(CH,"自动记账小票",NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("交易入账和待确认提醒，支持修改、撤销");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            nm.createNotificationChannel(channel);
        }
        return channel.getImportance();
    }
    static void state(Context c,String route){
        c.getSharedPreferences("local",0).edit().putString("feedbackRoute",route)
                .putLong("feedbackAt",System.currentTimeMillis()).apply();
    }
    static void show(Context c,JSONObject row,JSONObject prefs){
        if("silent".equals(prefs.optString("feedback","mini"))){state(c,"静默入账");return;}
        main.post(()->{
            String id=row.optString("id");
            Runnable old=waiting.remove(id);if(old!=null)main.removeCallbacks(old);
            Runnable task=()->{
                waiting.remove(id);
                JSONObject latest=Book.get(c).getRow(id);
                if(latest.optBoolean("deleted")||latest.optBoolean("manual"))return;
                if(latest.length()>0&&row.optBoolean("overBudget"))Book.put(latest,"overBudget",true);
                JSONObject options=Book.get(c).cfg();
                if(!"silent".equals(options.optString("feedback")))deliver(c,latest.length()>0?latest:row,options,false);
            };
            waiting.put(id,task);
            boolean looking=Book.generic(row.optString("n"))&&"out".equals(row.optString("kind"))&&PageService.bound;
            main.postDelayed(task,looking?(c.getSharedPreferences("local",0).getBoolean("windowOcr",false)?1480:780):150);
        });
    }
    static void enriched(Context c,JSONObject row,JSONObject prefs){
        main.post(()->{
            String id=row.optString("id");
            if("silent".equals(prefs.optString("feedback")))return;
            Runnable next=waiting.get(id);
            if(next!=null){main.removeCallbacks(next);main.postDelayed(next,60);return;}
            if(current!=null&&current.matches(id))deliver(c,row,prefs,false);
            else{
                for(android.service.notification.StatusBarNotification n:c.getSystemService(NotificationManager.class).getActiveNotifications())
                    if(n.getId()==id.hashCode()){deliver(c,row,prefs,true);break;}
            }
        });
    }
    static void preview(Context c,String mode,int seconds,boolean system){
        JSONObject sample=Book.json("id",DEMO,"n","青禾咖啡","kind","out","amt",1680L,"channel","不会入账","cat","预览");
        JSONObject options=Book.put(Book.get(c).cfg(),"feedback",mode,"seconds",seconds);
        main.post(()->deliver(c,sample,options,system));
    }
    static void deliver(Context c,JSONObject row,JSONObject prefs,boolean system){
        deliver(c,row,prefs,system,++ticket,false);
    }
    private static void deliver(Context c,JSONObject row,JSONObject prefs,boolean system,int sequence,boolean retry){
        String id=row.optString("id");boolean demo=DEMO.equals(id);
        boolean review=row.optString("state").equals("review");
        String name=row.optString("n");
        String title=review?"有一笔交易待确认":(Book.generic(name)?"商户待补充":name)+"   "+(row.optString("kind").equals("out")?"−":"＋")+cash(row.optLong("amt"));
        String sub=row.optString("cat")+"  ·  "+row.optString("channel")+(row.optBoolean("overBudget")?"  ·  超出预算":"");
        boolean hide=c.getSystemService(KeyguardManager.class).isKeyguardLocked()||!demo&&(prefs.optBoolean("hide")||Vault.has(c,"pin"));
        if(hide){title=review?"有一笔交易待确认":"已记入票夹";sub="点击查看详情";}
        if(hide&&current!=null)dismissCurrent();
        if(!system&&!hide&&AccessState.overlay(c)){
            try{
                overlay(windowContext(c,retry),row,prefs);
                c.getSharedPreferences("local",0).edit().remove("overlayIssue").apply();
                state(c,"已提交悬浮小票");
                if(!demo)notify(c,title,sub,id,false,true);
                return;
            }catch(RuntimeException failure){
                dismissCurrent();
                if(!retry){
                    main.postDelayed(()->{
                        if(sequence!=ticket)return;
                        JSONObject latest=demo?row:Book.get(c).getRow(id);
                        if(!demo&&(latest.length()==0||latest.optBoolean("deleted")||latest.optBoolean("manual")))return;
                        JSONObject options=demo?prefs:Book.get(c).cfg();
                        if(!"silent".equals(options.optString("feedback")))deliver(c,latest,options,false,sequence,true);
                    },480);
                    return;
                }
                c.getSharedPreferences("local",0).edit()
                    .putString("overlayIssue","系统未能显示悬浮小票，请检查手机管家的弹窗限制").apply();
            }
        }
        notify(c,title,sub,id,hide,false);
    }
    private static Context windowContext(Context c,boolean fallback){
        Context app=c.getApplicationContext();
        if(Build.VERSION.SDK_INT>=30&&!fallback){
            Display display=app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            if(display!=null)return app.createDisplayContext(display)
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
        }
        return app;
    }
    private static void dismissCurrent(){
        if(current!=null)current.removeNow();
    }
    static void notify(Context c,String title,String sub,String id,boolean hide,boolean quiet){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()){if(!quiet)state(c,"未允许发送通知");return;}
        try{
            int importance=channel(c);
            if(importance==NotificationManager.IMPORTANCE_NONE){if(!quiet)state(c,"小票通知通道已关闭");return;}
            boolean demo=DEMO.equals(id);
            PendingIntent edit=open(c,demo?"capture":"edit:"+id);
            PendingIntent undo=PendingIntent.getBroadcast(c,id.hashCode(),new Intent(c,Undo.class).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b=new Notification.Builder(c,CH).setSmallIcon(R.drawable.ticket)
                    .setContentTitle(title).setContentText(sub).setAutoCancel(true).setShowWhen(true)
                    .setCategory(Notification.CATEGORY_EVENT).setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setContentIntent(edit).setTimeoutAfter(demo?12000:120000).setOnlyAlertOnce(!demo)
                    .setColor(0xff248473).setStyle(new Notification.BigTextStyle().bigText(sub));
            if(quiet)b.setGroup("pj-receipts").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
            if(!hide&&!demo)b.addAction(new Notification.Action.Builder(null,"修改",edit).build()).addAction(new Notification.Action.Builder(null,"撤销",undo).build());
            if(demo)nm.cancel(id.hashCode());
            nm.notify(id.hashCode(),b.build());
            if(!quiet)state(c,importance<NotificationManager.IMPORTANCE_HIGH?"已发通知，横幅未开启":"已提交系统通知");
        }catch(RuntimeException ignored){if(!quiet)state(c,"系统未能显示通知");}
    }
    static TextView text(Context c,String label,int size,int color){
        TextView view=new TextView(c);view.setText(label);view.setTextSize(size);view.setTextColor(color);
        view.setMaxLines(1);view.setEllipsize(android.text.TextUtils.TruncateAt.END);return view;
    }
    private static void overlay(Context c,JSONObject row,JSONObject prefs){
        ReceiptBanner previous=current;
        if(previous!=null&&previous.matches(row.optString("id"))&&!DEMO.equals(row.optString("id"))){
            previous.bind(row,true);return;
        }
        dismissCurrent();
        current=new ReceiptBanner(c,row,prefs);
        current.show();
    }
}
