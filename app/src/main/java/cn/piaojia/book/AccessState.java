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

/** An enabled system switch and a live binder are separate observations. */
public final class AccessState extends BroadcastReceiver {
    private static final ServiceHealth notices=new ServiceHealth(),pages=new ServiceHealth();
    private static long settlingUntil;
    private static final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());

    static synchronized void settling(){
        // Package replacement can leave both services between the old and new
        // binder for several seconds. Keep the UI in a checking state during
        // that window instead of asking the user to toggle an already enabled
        // system switch.
        settlingUntil=SystemClock.elapsedRealtime()+18000;
    }
    static void signal(Context c){
        c.sendBroadcast(new Intent(Book.CHANGED).setPackage(c.getPackageName()).putExtra("connection",true));
    }
    static boolean overlay(Context c){
        try{return Settings.canDrawOverlays(c);}catch(RuntimeException unavailable){return false;}
    }
    private static int setting(Context c,String key,ComponentName component){
        try{
            String list=Settings.Secure.getString(c.getContentResolver(),key);
            if(list==null)return ServiceHealth.UNAVAILABLE;
            for(String id:list.split(":")){
                if(component.equals(ComponentName.unflattenFromString(id.trim())))return ServiceHealth.ON;
            }
            return ServiceHealth.OFF;
        }catch(RuntimeException ignored){return ServiceHealth.UNAVAILABLE;}
    }
    private static int listenerGrant(Context c,ComponentName name){
        if(Build.VERSION.SDK_INT>=27)try{
            return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(name)?1:0;
        }catch(RuntimeException ignored){}
        return ServiceHealth.UNAVAILABLE;
    }
    private static int pageList(Context c,ComponentName name){
        try{
            for(AccessibilityServiceInfo s:c.getSystemService(AccessibilityManager.class)
                    .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
                if(s==null)continue;
                if(s.getId()!=null&&name.equals(ComponentName.unflattenFromString(s.getId())))return ServiceHealth.ON;
                android.content.pm.ResolveInfo info=s.getResolveInfo();
                if(info!=null&&info.serviceInfo!=null&&name.getPackageName().equals(info.serviceInfo.packageName)&&
                        name.getClassName().equals(info.serviceInfo.name))return ServiceHealth.ON;
            }
            return ServiceHealth.OFF;
        }catch(RuntimeException ignored){return ServiceHealth.UNAVAILABLE;}
    }
    static synchronized JSONObject read(Context c){
        SharedPreferences sp=c.getSharedPreferences("local",0);
        ComponentName listener=new ComponentName(c,Capture.class),page=new ComponentName(c,PageService.class);
        int notificationApi=listenerGrant(c,listener),accessApi=pageList(c,page);
        int notificationSetting=setting(c,"enabled_notification_listeners",listener);
        int accessSetting=setting(c,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,page);
        boolean noticeBound=Capture.bound,pageBound=PageService.bound,pageAttached=PageService.attached();
        boolean noticeEnabled=ServiceHealth.granted(notificationApi,notificationSetting,noticeBound);
        boolean pageEnabled=ServiceHealth.granted(accessApi,accessSetting,pageAttached||pageBound);
        long now=SystemClock.elapsedRealtime();
        boolean settling=now<settlingUntil;
        // History can make an unavailable check inconclusive. It never proves a current grant.
        boolean noticeOff=notificationSetting==ServiceHealth.OFF&&notificationApi==ServiceHealth.OFF;
        String noticeState=notices.observe(now,noticeBound,noticeEnabled,noticeOff,settling);
        // The accessibility manager may list only bound services while a package is being replaced.
        boolean pageOff=accessSetting==ServiceHealth.OFF&&accessApi==ServiceHealth.OFF;
        String pageState=pages.observe(now,pageBound,pageEnabled,pageOff,settling);
        boolean post=false;int channel=-1;
        try{post=c.getSystemService(NotificationManager.class).areNotificationsEnabled();}catch(RuntimeException ignored){}
        try{channel=Feedback.channel(c);}catch(RuntimeException ignored){}
        return Book.json("notice",noticeBound,"page",pageBound,"noticeEnabled",noticeEnabled,"pageEnabled",pageEnabled,
            "noticeState",noticeState,"pageState",pageState,"pageAttached",pageAttached,
            "noticeApi",notificationApi,"noticeSetting",notificationSetting,"pageApi",accessApi,"pageSetting",accessSetting,
            "noticeConnectedAt",sp.getLong("noticeConnectedAt",0),"pageConnectedAt",sp.getLong("pageConnectedAt",0),
            "pageEventAt",sp.getLong("pageEventAt",0),
            "lastNotice",sp.getLong("lastNotice",0),"lastPage",sp.getLong("lastPage",0),
            "retryAt",sp.getLong("retryAt",0),"retryResult",sp.getString("retryResult",""),
            "post",post,"overlay",overlay(c),"channelImportance",channel,
            "afterUpdate",sp.getBoolean("afterUpdate",false),"accessAt",sp.getLong("accessAt",0),
            "merchantStatus",sp.getString("merchantStatus",""),"merchantAt",sp.getLong("merchantAt",0),
            "overlayIssue",sp.getString("overlayIssue",""),"feedbackRoute",sp.getString("feedbackRoute",""),
            "feedbackAt",sp.getLong("feedbackAt",0),"api",Build.VERSION.SDK_INT);
    }
    private static String result(int value){return value<0?"不可读":value==1?"有":"无";}
    static String report(Context c){
        JSONObject state=read(c),prefs=Book.get(c).cfg();
        StringBuilder text=new StringBuilder("服务连接诊断");
        for(String key:new String[]{"notice","page"}){
            boolean page="page".equals(key);
            text.append(page?"\n无障碍":"\n通知").append(prefs.optBoolean(page?"access":"listen",true)?" · 启用":" · 暂停")
                .append(page?" · 运行列表":" · 授权接口").append(result(state.optInt(key+"Api")))
                .append(" · 开关列表").append(result(state.optInt(key+"Setting")))
                .append(page?state.optBoolean("pageAttached")?" · 已绑定":" · 未绑定":"")
                .append(state.optBoolean(key)?" · 已连接":" · 未连接");
        }
        if(!state.optString("retryResult").isEmpty())text.append("\n上次通知重连 · ").append(state.optString("retryResult"));
        return text.toString();
    }
    static JSONObject check(Context c){return check(c,false);}
    static synchronized JSONObject check(Context c,boolean repair){
        JSONObject state=read(c),prefs=Book.get(c).cfg();
        if(prefs.optBoolean("access",true)&&state.optBoolean("pageAttached"))
            PageService.restoreFilters(repair||!state.optBoolean("page"));
        ServiceHealth.Request request=notices.request(SystemClock.elapsedRealtime(),prefs.optBoolean("listen",true),
                state.optBoolean("noticeEnabled"),Capture.bound,Build.VERSION.SDK_INT>=34&&state.optInt("noticeApi")==1,repair);
        if(request!=ServiceHealth.Request.NONE){
            Context app=c.getApplicationContext();
            main.post(()->rebind(app,request));
        }
        long at=System.currentTimeMillis();
        c.getSharedPreferences("local",0).edit().putLong("accessAt",at).apply();
        return Book.put(state,"accessAt",at,"recheck",needsCheck(prefs,state));
    }
    private static void rebind(Context app,ServiceHealth.Request request){
        if(Capture.bound||!Book.get(app).cfg().optBoolean("listen",true))return;
        ComponentName name=new ComponentName(app,Capture.class);
        int grant=listenerGrant(app,name);
        if(grant!=1&&setting(app,"enabled_notification_listeners",name)!=1)return;
        if(Capture.bound)return;
        boolean reset=Build.VERSION.SDK_INT>=34&&grant==1&&request==ServiceHealth.Request.RESET;
        // Only renew our own unconnected listener. A failed reset must never skip requestRebind.
        if(reset)try{NotificationListenerService.requestUnbind(name);}catch(RuntimeException ignored){reset=false;}
        String result=reset?"已请求重新绑定":"已请求连接";
        try{NotificationListenerService.requestRebind(name);}
        catch(RuntimeException unavailable){result="系统未接受连接请求";}
        app.getSharedPreferences("local",0).edit().putLong("retryAt",System.currentTimeMillis()).putString("retryResult",result).apply();
    }
    static void disconnected(Context c){
        Context app=c.getApplicationContext();
        Book.io.execute(()->{
            JSONObject state=check(app);
            if(state.optBoolean("recheck"))Maintenance.checkLater(app);
        });
    }
    private static boolean needsCheck(JSONObject prefs,JSONObject state){
        return prefs.optBoolean("listen",true)&&!state.optBoolean("notice")&&!"off".equals(state.optString("noticeState"))||
               prefs.optBoolean("access",true)&&!state.optBoolean("page")&&!"off".equals(state.optString("pageState"));
    }
    @Override public void onReceive(Context context,Intent intent){
        boolean updated=Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction());
        if(!updated&&!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))return;
        Context app=context.getApplicationContext();
        settling();
        if(updated)app.getSharedPreferences("local",0).edit().putBoolean("afterUpdate",true)
            .remove("overlayIssue").remove("feedbackAt").remove("feedbackRoute").apply();
        PendingResult result=goAsync();
        Book.io.execute(()->{
            try{
                if(check(app).optBoolean("recheck"))Maintenance.checkLater(app);
                Maintenance.schedule(app);
                if(updated)TicketWidget.refresh(app);
            }finally{main.post(result::finish);}
        });
    }
}
