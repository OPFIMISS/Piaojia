package cn.piaojia.book;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.NotificationManager;
import android.content.*;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.view.accessibility.AccessibilityManager;
import org.json.JSONObject;

/** Check system grants independently of the ledger and the AI configuration.
 * The only connection we can request ourselves is a previously granted listener. */
public final class AccessState extends BroadcastReceiver {
    private static long requested,waitingSince;
    private static synchronized boolean connecting(boolean granted){
        if(!granted||PageService.bound){waitingSince=0;return false;}
        long now=SystemClock.elapsedRealtime();
        if(waitingSince==0)waitingSince=now;
        return now-waitingSince<5500;
    }
    static boolean overlay(Context c){
        try{return Settings.canDrawOverlays(c);}catch(RuntimeException unavailable){return false;}
    }
    private static boolean enabled(Context c,String key,ComponentName component){
        try{
            String list=Settings.Secure.getString(c.getContentResolver(),key);
            if(list!=null)for(String id:list.split(":"))
                if(component.equals(ComponentName.unflattenFromString(id)))return true;
        }catch(RuntimeException ignored){}
        return false;
    }
    private static boolean notices(Context c){
        ComponentName name=new ComponentName(c,Capture.class);
        if(Build.VERSION.SDK_INT>=27)try{
            return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(name);
        }catch(RuntimeException ignored){}
        return enabled(c,"enabled_notification_listeners",name);
    }
    private static boolean pages(Context c){
        ComponentName name=new ComponentName(c,PageService.class);
        try{
            for(AccessibilityServiceInfo s:c.getSystemService(AccessibilityManager.class)
                    .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK))
                if(name.equals(ComponentName.unflattenFromString(s.getId())))return true;
        }catch(RuntimeException ignored){}
        return enabled(c,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,name);
    }
    static JSONObject read(Context c){
        SharedPreferences sp=c.getSharedPreferences("local",0);
        boolean pageEnabled=pages(c),post=false;int channel=-1;
        try{post=c.getSystemService(NotificationManager.class).areNotificationsEnabled();}catch(RuntimeException ignored){}
        try{channel=Feedback.channel(c);}catch(RuntimeException ignored){}
        return Book.json("notice",Capture.bound,"page",PageService.bound,"noticeEnabled",notices(c),
            "pageEnabled",pageEnabled,"pageConnecting",connecting(pageEnabled),"pageEventAt",sp.getLong("pageEventAt",0),"pageConnectedAt",sp.getLong("pageConnectedAt",0),"post",post,"overlay",overlay(c),"channelImportance",channel,
            "afterUpdate",sp.getBoolean("afterUpdate",false),"accessAt",sp.getLong("accessAt",0),
            "merchantStatus",sp.getString("merchantStatus",""),"merchantAt",sp.getLong("merchantAt",0),
            "overlayIssue",sp.getString("overlayIssue",""),"feedbackRoute",sp.getString("feedbackRoute",""),
            "feedbackAt",sp.getLong("feedbackAt",0),"api",Build.VERSION.SDK_INT);
    }
    static synchronized JSONObject check(Context c){
        JSONObject state=read(c);
        if(state.optBoolean("pageEnabled"))PageService.restoreFilters(!state.optBoolean("page"));
        long now=SystemClock.elapsedRealtime();
        if(!Capture.bound&&state.optBoolean("noticeEnabled")&&(requested==0||now-requested>6000)
                &&Book.get(c).cfg().optBoolean("listen",true)){
            requested=now;
            try{NotificationListenerService.requestRebind(new ComponentName(c,Capture.class));}
            catch(RuntimeException ignored){}
        }
        long at=System.currentTimeMillis();
        c.getSharedPreferences("local",0).edit().putLong("accessAt",at).apply();
        return Book.put(state,"accessAt",at);
    }
    @Override public void onReceive(Context context,Intent intent){
        if(!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))return;
        Context app=context.getApplicationContext();
        app.getSharedPreferences("local",0).edit().putBoolean("afterUpdate",true)
            .remove("pageConnectedAt").remove("overlayIssue").remove("feedbackAt").remove("feedbackRoute").apply();
        PendingResult result=goAsync();
        Book.io.execute(()->{
            try{check(app);Maintenance.schedule(app);TicketWidget.refresh(app);}
            finally{result.finish();}
        });
    }
}
