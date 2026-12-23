package cn.piaojia.book;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.Context;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.*;
import android.view.accessibility.*;
import java.util.*;

/** Only the two payment packages are subscribed. A notification can request a short, bounded
 * second look even if a heads-up banner currently owns the active accessibility window. */
public class PageService extends AccessibilityService {
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static volatile PageService active;
    static volatile boolean bound;
    static boolean attached(){return active!=null;}
    private static final int[] RETRIES={0,80,215,470,920,1650,2850,4300,6500,9300,11400};
    private static Pending deferred;
    private static final Runnable discardDeferred=()->deferred=null;
    private static long lastRepair;
    private long lastEvent,earlyAt,failedEarlyAt;
    private String earlyIssue="";
    private int earlyWindow=-1,earlyGeneration;
    private String earlyPackage="";
    private boolean earlyRunning;
    private final Runnable settle=()->sample(false);
    private final Runnable settled=()->sample(false);
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable onChange=()->sample(false);
    private final Runnable followUp=()->sample(true);
    private SharedPreferences local;
    private String pkg="",windowClass="",classPackage="",lastKey="",lastName="",lastRef="",lastSession="",lastMethod="";
    private long lastAt,classAt;
    private int windowId=-1;
    private boolean leftResult=true;
    private volatile boolean enabled;
    private Pending pending,background;
    private PaymentPage.Hint hint;
    private Payee unpriced=Payee.NONE;
    private String unpricedPackage="";
    private int unpricedWindow=-1;
    private long unpricedAt;
    private final Runnable expireUnpriced=()->{
        unpriced=Payee.NONE;unpricedPackage="";unpricedWindow=-1;unpricedAt=0;
    };
    private final PaymentPage.Fragments fragments=new PaymentPage.Fragments();
    private final Runnable expireFragments=fragments::reset;
    private PaymentPage.Hint readFragments(String target,int id,String text,boolean known){
        PaymentPage.Hint result=fragments.read(target,id,text,known,System.currentTimeMillis());
        h.removeCallbacks(expireFragments);
        if(fragments.active())h.postDelayed(expireFragments,1800);
        return result;
    }
    private final Runnable expireHint=()->hint=null;
    private void clearHint(){
        h.removeCallbacks(expireHint);hint=null;
    }
    private void observeUnpriced(String target,int id,String text){
        if(!Capture.bound||id<0)return;
        if(unpricedWindow==id&&target.equals(unpricedPackage)&&
                (!PaymentPage.totals(text).isEmpty()||PaymentPage.unsafe(text))){
            expireUnpriced.run();return;
        }
        Payee offer=PaymentPage.suggestion(text);
        if(offer==Payee.NONE)return;
        if(unpricedWindow==id&&target.equals(unpricedPackage)){
            unpriced=unpriced.combine(offer);return;
        }
        unpricedPackage=target;unpricedWindow=id;unpricedAt=System.currentTimeMillis();unpriced=offer;
        h.removeCallbacks(expireUnpriced);h.postDelayed(expireUnpriced,4000);
    }
    private void suggest(Pending goal,int id,Payee offer){
        long now=System.currentTimeMillis();
        if(offer==Payee.NONE||goal.draft.conflict||!goal.acceptsWindow(id)||now-goal.stamp>4000||
                getSystemService(KeyguardManager.class).isKeyguardLocked())return;
        if(goal.draftWindow>=0&&goal.draftWindow!=id){goal.discardDraft();return;}
        Payee next=goal.draft.combine(offer);
        if(next.conflict){goal.discardDraft();return;}
        if(goal.draft!=Payee.NONE)return;
        // An unpriced suggestion must not bind the debit to an intermediate window.
        goal.draft=next;goal.draftWindow=id;
        MerchantDraft.offer(goal.id,Capture.channel(goal.pkg),goal.amount,goal.stamp,next.name,now);
        String draftId=goal.id;
        main.postDelayed(()->MerchantDraft.forget(draftId),MerchantDraft.LIFETIME);
        RecognitionLog.record(this,goal.id,Capture.channel(goal.pkg),"待核对","支付页有商户但缺少金额，需确认后保存");
    }
    private static final class Pending {
        final String id,pkg;
        final long amount,stamp;
        int step,visionAttempts,visionWindow=-1,resultWindow=-1,draftWindow=-1;
        long retryAfter;
        boolean sentFunding,triedVision,fromNotice,visionRunning,earlyInFlight,sawResult,earlyFailed,sawWindow;
        String reason="未找到支付结果窗口";
        Payee draft=Payee.NONE;
        void discardDraft(){
            draft=Payee.CONFLICT;draftWindow=-1;
            MerchantDraft.forget(id);
        }
        Pending(String id,String pkg,long amount,long stamp,boolean fromNotice){
            this.id=id;this.pkg=pkg;this.amount=amount;this.stamp=stamp;this.fromNotice=fromNotice;
        }
        boolean permitsVision(SharedPreferences local){
            return local.getBoolean("windowOcr",false)&&(fromNotice||local.getBoolean("windowPage",false));
        }
        boolean waitingForImage(){return visionRunning||earlyInFlight;}
        boolean live(){return System.currentTimeMillis()-stamp<(waitingForImage()?15000:12000);}
        boolean acceptsWindow(int id){return id>=0&&(resultWindow<0||resultWindow==id);}
    }
    static void note(android.content.Context ctx,String message){
        ctx.getSharedPreferences("local",0).edit().putString("merchantStatus",message)
            .putLong("merchantAt",System.currentTimeMillis()).apply();
        ctx.sendBroadcast(new android.content.Intent(Book.CHANGED).setPackage(ctx.getPackageName()));
    }
    private static Pending cancelMatching(Set<String> ids){
        Pending stopped=null;
        if(deferred!=null&&ids.contains(deferred.id)){
            stopped=deferred;deferred=null;main.removeCallbacks(discardDeferred);
        }
        PageService service=active;
        if(service!=null&&service.background!=null&&ids.contains(service.background.id)){
            stopped=service.background;service.background=null;
        }
        if(service!=null&&service.pending!=null&&ids.contains(service.pending.id)){
            stopped=service.pending;service.pending=null;service.h.removeCallbacks(service.followUp);
            if(stopped.earlyInFlight){service.earlyGeneration++;service.earlyRunning=false;}
        }
        return stopped;
    }
    static void corrected(Context context,Set<String> ids){
        for(String id:ids)MerchantDraft.forget(id);
        main.post(()->{
            Pending stopped=cancelMatching(ids);
            if(stopped==null)return;
            String reason="商户已确认，停止自动补全";
            RecognitionLog.record(context,stopped.id,Capture.channel(stopped.pkg),"手动确认",reason);
            note(context,reason);
        });
    }
    static void resolved(Context context,String id,String message){
        MerchantDraft.forget(id);
        main.post(()->{cancelMatching(Collections.singleton(id));note(context,message);});
    }
    static void awaitDebit(String id,String channel,long amount,long stamp){
        main.post(()->{
            PageService s=active;
            if(s==null||!s.enabled||!bound||amount<=0||System.currentTimeMillis()-stamp>=12000)return;
            String pkg="微信".equals(channel)?Capture.WX:Capture.ALI;
            Pending watch=new Pending(id,pkg,amount,stamp,true);
            s.background=watch;
            s.h.postDelayed(()->{
                if(s.background!=watch)return;
                s.background=null;
                RecognitionLog.record(s,id,channel,"后台扣费","未收到可核对的扣费凭证，保留原账");
            },Math.max(1,stamp+12000-System.currentTimeMillis()));
        });
    }
    private boolean readDebit(String target,String text,boolean known){
        Pending watch=background;
        if(watch==null||!watch.live()||!watch.pkg.equals(target))return false;
        String name=PaymentPage.debitRecipient(text,watch.amount,known);
        if(name.isEmpty())return false;
        background=null;
        String channel=Capture.channel(target);
        remember(channel,watch.amount,"out","",name);
        String session=lastSession;
        Book.io.execute(()->{
            String issue=Book.get(this).fillMerchant(watch.id,channel,watch.amount,name,session,false);
            RecognitionLog.record(this,watch.id,channel,issue.isEmpty()?"已补全":"未覆盖",
                    issue.isEmpty()?"已从同额扣费凭证补全商户":issue);
        });
        return true;
    }
    static void observe(Context ctx,String id,String channel,long amount,long stamp,boolean fromNotice){
        if(amount<=0||System.currentTimeMillis()-stamp>=12000){
            RecognitionLog.record(ctx,id,channel,"页面","已超过本次支付的匹配时限");return;
        }
        String pkg="微信".equals(channel)?Capture.WX:Capture.ALI;
        Pending request=new Pending(id,pkg,amount,stamp,fromNotice);
        main.post(()->{
            PageService s=active;
            if(s!=null&&bound&&s.enabled){s.accept(request);return;}
            if(!Book.get(ctx).cfg().optBoolean("access",true)){
                RecognitionLog.record(ctx,id,channel,"页面","无障碍记账已暂停");note(ctx,"已记录金额，页面识别已暂停");return;
            }
            // A notification may arrive just before the OS finishes binding us after an update.
            defer(request);
            RecognitionLog.record(ctx,id,channel,"页面","无障碍服务未连接，等待系统连接");
            note(ctx,"无障碍尚未连接，已暂存这笔的匹配请求");
        });
    }
    private static void defer(Pending request){
        deferred=request;main.removeCallbacks(discardDeferred);
        main.postDelayed(discardDeferred,Math.max(1,request.stamp+12000-System.currentTimeMillis()));
    }
    private void accept(Pending request){
        if(!enabled||!request.live()||active!=this||!bound)return;
        if(pending!=null&&pending.id.equals(request.id)){
            if(pending.fromNotice||!request.fromNotice)return;
            pending.fromNotice=true;request=pending;
        }
        if(pending!=null&&pending!=request)finish(pending,"已有新的支付，停止核对上一笔");
        h.removeCallbacks(followUp);pending=request;
        PaymentPage.Hint early=hint;
        if(early!=null&&early.pkg.equals(request.pkg)&&early.amount==request.amount&&(!early.visual||request.permitsVision(local)))clearHint();
        String channel=Capture.channel(request.pkg);
        boolean pairedEarly=earlyPackage.equals(request.pkg)&&request.stamp>=earlyAt-1500&&request.stamp<=earlyAt+4000&&
                request.permitsVision(local)&&local.getBoolean("windowEarly",false);
        if(pairedEarly){
            request.earlyInFlight=earlyRunning;
            request.earlyFailed=failedEarlyAt==earlyAt;
            if(VisualReceipt.conflicting(earlyIssue))request.discardDraft();
            if(!earlyIssue.isEmpty())request.reason=earlyIssue;
            if(earlyRunning||!earlyIssue.isEmpty())RecognitionLog.record(this,request.id,channel,"提前识图",
                    earlyRunning?"已取得支付窗口，等待本机识别":earlyIssue);
        }
        if(early!=null&&early.matches(request.pkg,request.amount,request.stamp,System.currentTimeMillis())&&
                (!early.visual||request.permitsVision(local)&&local.getBoolean("windowEarly",false))&&
                !getSystemService(KeyguardManager.class).isKeyguardLocked()){
            RecognitionLog.record(this,request.id,channel,early.visual?"提前识图":"支付页","通知到达前已读到同额商户");
            remember(channel,request.amount,"out","",early.name);complete(request,early.name,early.visual);return;
        }
        if(unpricedPackage.equals(request.pkg)){
            if(request.fromNotice&&request.stamp>=unpricedAt-1500&&request.stamp<=unpricedAt+4000&&
                    System.currentTimeMillis()-unpricedAt<=4000)suggest(request,unpricedWindow,unpriced);
            expireUnpriced.run();
        }
        RecognitionLog.record(this,request.id,channel,"页面","无障碍已连接，正在核对支付结果");
        String scope=Build.VERSION.SDK_INT<34?"系统版本仅支持读取文字":
                !local.getBoolean("windowOcr",false)?"窗口识图未开启，仅使用文字":
                !request.permitsVision(local)?"当前设置仅允许补全通知账单":
                local.getBoolean("windowEarly",false)?"已允许提前识别支付成功页":"可在入账后识别支付窗口";
        RecognitionLog.record(this,request.id,channel,"识别范围",scope);
        note(this,"已记录金额，正在核对支付页");
        h.post(followUp);
    }
    static void setEnabled(boolean value){
        main.post(()->{
            if(!value){deferred=null;main.removeCallbacks(discardDeferred);MerchantDraft.clear();}
            PageService s=active;
            if(s==null)return;
            boolean changed=s.enabled!=value;s.enabled=value;
            if(!value)s.reset();
            else if(changed)restoreFilters(true);
        });
    }
    private void reset(){
        h.removeCallbacksAndMessages(null);queued=false;pending=background=null;hint=null;fragments.reset();expireUnpriced.run();
        earlyGeneration++;earlyRunning=false;earlyWindow=-1;earlyAt=0;failedEarlyAt=0;earlyPackage="";earlyIssue="";
        lastKey="";lastSession="";classPackage="";windowClass="";windowId=-1;leftResult=true;
    }
    private boolean configure(){
        try{
            AccessibilityServiceInfo info=getServiceInfo();
            if(info==null)return false;
            info.eventTypes=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
            info.packageNames=new String[]{Capture.WX,Capture.ALI};
            info.feedbackType=AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.notificationTimeout=32;
            info.flags|=AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS|
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS|AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
            setServiceInfo(info);return true;
        }catch(RuntimeException unavailable){return false;}
    }
    // Android owns the binding. Refresh filters only on a live service, never change a system grant.
    static void restoreFilters(boolean force){
        main.post(()->{
            PageService s=active;
            if(s==null||!s.enabled)return;
            long now=SystemClock.elapsedRealtime();
            if(!force&&lastRepair>0&&now-lastRepair<6000)return;
            lastRepair=now;
            boolean was=bound;
            bound=s.configure();
            if(bound)s.resumePending();
            if(was!=bound)s.reportConnection();
        });
    }
    private void reportConnection(){
        if(bound)local.edit().putLong("pageConnectedAt",System.currentTimeMillis()).apply();
        AccessState.signal(this);
    }
    private void resumePending(){
        Pending request=deferred;deferred=null;main.removeCallbacks(discardDeferred);
        if(request!=null&&enabled)accept(request);
    }
    @Override protected void onServiceConnected(){
        super.onServiceConnected();local=getSharedPreferences("local",0);
        enabled=Book.get(this).cfg().optBoolean("access",true);active=this;
        bound=configure();reportConnection();
        if(bound)resumePending();else h.postDelayed(()->restoreFilters(true),360);
    }
    private void disconnect(){
        if(active==this){
            if(enabled&&pending!=null&&pending.live()){
                pending.visionRunning=pending.earlyInFlight=false;pending.step=0;defer(pending);
            }
            active=null;bound=false;reportConnection();
            AccessState.disconnected(this);
        }
        reset();
    }
    @Override public boolean onUnbind(Intent intent){disconnect();return super.onUnbind(intent);}
    @Override public void onDestroy(){disconnect();super.onDestroy();}
    @Override public void onInterrupt(){reset();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(!enabled||active!=this)return;
        String p=String.valueOf(event.getPackageName());if(Capture.channel(p)==null)return;
        if(!bound){bound=true;reportConnection();resumePending();}
        long now=SystemClock.elapsedRealtime();
        if(lastEvent==0||now-lastEvent>30000){
            local.edit().putLong("pageEventAt",System.currentTimeMillis()).apply();lastEvent=now;
        }
        pkg=p;
        if(event.isPassword()||getSystemService(KeyguardManager.class).isKeyguardLocked()){
            fragments.reset();clearHint();expireUnpriced.run();return;
        }
        if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            String type=String.valueOf(event.getClassName());
            if(!type.startsWith("android.widget.")&&!type.startsWith("android.view.")&&
                    (PaymentPage.resultClass(type)||!PaymentPage.resultClass(windowClass)||!p.equals(classPackage)||
                    event.getWindowId()!=windowId||type.startsWith(p+"."))){
                windowClass=type;classPackage=p;classAt=SystemClock.elapsedRealtime();windowId=event.getWindowId();
            }
        }
        // The heading, merchant, amount and Done button may arrive in separate events.
        if(!event.isPassword()&&(pending!=null||Capture.bound)&&
                !getSystemService(KeyguardManager.class).isKeyguardLocked()){
            List<CharSequence> descriptions=new ArrayList<>(event.getText());
            CharSequence description=event.getContentDescription();
            if(description!=null&&!descriptions.contains(description))descriptions.add(description);
            if(descriptions!=null&&!descriptions.isEmpty()&&descriptions.size()<36){
                StringBuilder words=new StringBuilder();
                for(CharSequence text:descriptions)if(text!=null&&text.length()<300)words.append(text).append('\n');
                if(words.length()<=550){
                    String text=PaymentPage.canonical(words.toString());
                    boolean known=classPackage.equals(p)&&event.getWindowId()==windowId&&
                        SystemClock.elapsedRealtime()-classAt<14000&&PaymentPage.resultClass(windowClass);
                    if(known||fragments.active()||PaymentPage.heading(text)||Trade.has(text,PaymentPage.FINISH)){
                        PaymentPage.Hint early=readFragments(p,event.getWindowId(),text,known);
                        if(early==null)early=PaymentPage.beforeNotice(p,text,known,System.currentTimeMillis());
                        if(early==null&&PaymentPage.successPanel(text)){
                            if(pending==null)observeUnpriced(p,event.getWindowId(),text);
                            else if(pending.pkg.equals(p)&&pending.live())suggest(pending,event.getWindowId(),PaymentPage.suggestion(text));
                        }
                        if(early!=null){
                            Pending watch=pending;
                            if(watch!=null&&watch.live()&&watch.pkg.equals(early.pkg)&&watch.amount==early.amount&&watch.acceptsWindow(event.getWindowId())){
                                RecognitionLog.record(this,watch.id,Capture.channel(p),"支付页","已核对同一窗口的付款信息");
                                remember(Capture.channel(p),watch.amount,"out","",early.name);
                                complete(watch,early.name,false);
                            }else if(watch==null){
                                clearHint();hint=early;h.postDelayed(expireHint,4000);
                            }
                        }
                    }
                }
            }
        }
        boolean transition=event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if(transition){
            h.removeCallbacks(settle);h.removeCallbacks(settled);
            if(PaymentPage.resultClass(windowClass)){
                h.postDelayed(settle,135);h.postDelayed(settled,460);
            }
        }
        if(!queued){
            queued=true;
            h.postDelayed(onChange,pending!=null||transition?8:45);
        }
    }
    private boolean queued;
    private AccessibilityNodeInfo paymentRoot(String target){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root!=null){
            String foreground=String.valueOf(root.getPackageName());
            if(target.equals(foreground))return root;
            root.recycle();
            // Do not inspect a background payment window when a different application is open.
            if(!foreground.equals("com.android.systemui")&&!foreground.equals(getPackageName())&&
               !foreground.equals("android")&&!foreground.toLowerCase(Locale.ROOT).contains("systemui"))return null;
        }
        List<AccessibilityWindowInfo> windows=getWindows();
        if(windows==null)return null;
        try{
            for(AccessibilityWindowInfo win:windows){
                if(win.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;
                AccessibilityNodeInfo candidate=win.getRoot();
                if(candidate==null)continue;
                if(target.equals(String.valueOf(candidate.getPackageName())))return candidate;
                candidate.recycle();return null;
            }
        }finally{for(AccessibilityWindowInfo win:windows)win.recycle();}
        return null;
    }
    private static final class Field {
        final int x,y,right,height;final String text;
        Field(Rect r,String text){x=r.left;y=r.centerY();right=r.right;height=r.height();this.text=text;}
    }
    private static final class Visible {
        final ArrayList<Field> fields=new ArrayList<>();
        final Set<String> merchantFields=new LinkedHashSet<>();
        int total;
        boolean input,blocked,resultResource;
        boolean resultLayout(String text,int width,int height){
            if(fields.size()>8||input||blocked||!PaymentPage.successPanel(text))return false;
            Field title=null,done=null;
            for(Field f:fields){
                if(f.text.matches("(?:微信支付|支付宝)?(?:支付成功|付款成功|扣款成功|交易成功)[!！。]?"))title=f;
                if(f.text.matches("(?:"+PaymentPage.FINISH+")(?:按钮)?"))done=f;
            }
            return title!=null&&done!=null&&PaymentPage.bareResult(text,width,height,
                    (title.x+title.right)/2,title.y,(done.x+done.right)/2,done.y);
        }
        void add(Rect r,CharSequence value){
            if(value==null||value.length()>600||value.length()==0)return;
            String text=value.toString().trim();
            if(!text.isEmpty())fields.add(new Field(r,text));
        }
        void visit(AccessibilityNodeInfo node,int depth,String target){
            if(node==null||depth>26||++total>480||blocked)return;
            if(node.getPackageName()!=null&&!target.contentEquals(node.getPackageName()))return;
            if(node.isPassword()){blocked=true;return;}
            if(node.isEditable()){if(node.isVisibleToUser())input=true;return;}
            // Some OEM frameworks mark an unlabelled parent invisible while a child is visible.
            if(node.isVisibleToUser()){
                String resource=node.getViewIdResourceName();
                if(!resultResource)resultResource=PaymentPage.resultResource(resource);
                if(PaymentPage.merchantResource(resource)){
                    CharSequence value=node.getText();
                    if(value==null||value.length()==0)value=node.getContentDescription();
                    if(value!=null&&value.length()<=60&&!value.toString().contains("\n"))
                        Capture.add(merchantFields,value);
                }
                Rect rect=new Rect();node.getBoundsInScreen(rect);
                add(rect,node.getText());add(rect,node.getContentDescription());
                if(Build.VERSION.SDK_INT>=28)add(rect,node.getPaneTitle());
                if(Build.VERSION.SDK_INT>=30)add(rect,node.getStateDescription());
            }
            for(int i=0;i<node.getChildCount()&&total<480&&!blocked;i++){
                AccessibilityNodeInfo child=node.getChild(i);
                if(child!=null)try{visit(child,depth+1,target);}finally{child.recycle();}
            }
        }
        String text(){
            fields.sort(Comparator.comparingInt((Field f)->f.y).thenComparingInt(f->f.x));
            // Preserve repeated values at distinct positions, especially a title repeated after a payee label.
            List<String> lines=new ArrayList<>();
            // WeChat can expose a merchant, its masked suffix, currency symbol and
            // decimal digits as separate siblings. Coalesce only adjacent fragments.
            for(int i=0;i<fields.size();){
                Field first=fields.get(i);
                ArrayList<Field> row=new ArrayList<>();row.add(first);
                int j=i+1;
                while(j<fields.size()){
                    Field f=fields.get(j);
                    if(first.height<1||f.height<1||Math.abs(f.y-first.y)>Math.min(f.height,first.height)*.38)break;
                    row.add(f);j++;
                }
                row.sort(Comparator.comparingInt(f->f.x));
                List<String> words=new ArrayList<>();Field prev=null;
                for(Field f:row){
                    if(prev!=null&&prev.x==f.x&&prev.text.equals(f.text))continue;
                    if(prev!=null&&(prev.right>f.x+2||f.x-prev.right>Math.min(prev.height,f.height)*.88||
                            f.text.contains("\n")||prev.text.contains("\n"))){
                        lines.add(PaymentPage.joinFragments(words));words.clear();
                    }
                    words.add(f.text);prev=f;
                }
                lines.add(PaymentPage.joinFragments(words));i=j;
            }
            return PaymentPage.canonical(String.join("\n",lines));
        }
    }
    private void sample(boolean retry){
        if(!retry)queued=false;
        Pending watch=pending;
        if(watch!=null&&!watch.live()){finish(watch,watch.waitingForImage()?"窗口识图超时":watch.reason);watch=null;}
        if(!enabled||!bound||active!=this||retry&&watch==null)return;
        final Pending goal=watch;
        String target=goal==null?pkg:goal.pkg;
        try{
            String channel=Capture.channel(target);
            if(channel==null)return;
            if(getSystemService(KeyguardManager.class).isKeyguardLocked()){
                fragments.reset();clearHint();expireUnpriced.run();if(goal!=null&&!goal.sawResult)goal.reason="设备锁定，已跳过读取";return;
            }
            AccessibilityNodeInfo root=paymentRoot(target);
            if(root==null){
                if(goal!=null&&!goal.triedVision&&"未找到支付结果窗口".equals(goal.reason))goal.reason="支付窗口已关闭或暂不可读";
                return;
            }
            int id=root.getWindowId();Visible screen=new Visible();
            try{screen.visit(root,0,target);}finally{root.recycle();}
            if(screen.blocked||screen.input){
                fragments.reset();clearHint();expireUnpriced.run();
                leftResult=true;if(goal!=null&&!goal.triedVision&&goal.step==0)goal.reason="已跳过输入或受保护页面";return;
            }
            String s=screen.text();
            boolean known=screen.resultResource||target.equals(classPackage)&&windowId==id&&SystemClock.elapsedRealtime()-classAt<14000&&PaymentPage.resultClass(windowClass);
            if(goal==null&&readDebit(target,s,known))return;
            boolean success=Trade.has(s,PaymentPage.SUCCESS);
            if(!screen.merchantFields.isEmpty()&&(known||PaymentPage.successPanel(s))&&!PaymentPage.unsafe(s)){
                for(String value:screen.merchantFields)
                    s+="\n商户简称:"+PaymentPage.canonical(value).replaceFirst("^(?:"+Payee.LABELS+")[: ]*","");
            }
            PaymentPage.Hint combined=null;
            if(known||success||Trade.has(s,PaymentPage.FINISH)||fragments.active())
                combined=readFragments(target,id,s,known);
            if(goal==null&&(success||unpriced!=Payee.NONE))observeUnpriced(target,id,s);
            if(goal!=null&&goal.draftWindow>=0&&goal.draftWindow!=id&&(known||success))goal.discardDraft();
            if(combined!=null&&goal==null&&Capture.bound&&(leftResult||!lastKey.equals(channel+"|out|"+combined.amount))){
                clearHint();hint=combined;h.postDelayed(expireHint,4000);
            }
            if(goal!=null&&!goal.acceptsWindow(id)){
                goal.discardDraft();
                goal.reason="已切换支付窗口，停止匹配上一笔";
                if(!success)return;
            }else if(goal!=null){
                if(PaymentPage.unsafe(s)){if(!goal.triedVision&&goal.step==0)goal.reason="已排除非支付结果页";return;}
                if(!goal.sawWindow){
                    goal.sawWindow=true;
                    RecognitionLog.record(this,goal.id,channel,"窗口",s.isEmpty()?"首个窗口无可读文字":
                            known||PaymentPage.successPanel(s)?"已定位支付结果页":"窗口可读，正在等待支付结果");
                }
                Set<Long> amounts=PaymentPage.totals(s);
                if(amounts.size()>1||!amounts.isEmpty()&&!amounts.contains(goal.amount)){
                    goal.discardDraft();
                    goal.reason="页面与原账金额不符，未合并";
                    if(!success)return;
                }else{
                    if(!goal.sentFunding&&amounts.size()==1&&amounts.contains(goal.amount)&&
                            (success||known)&&PaymentPage.canReadWindow(s,known,goal.amount)){
                        String method=Funding.method(s);
                        if(!method.isEmpty()){
                            goal.sentFunding=true;
                            Book.io.execute(()->Book.get(this).fillFunding(goal.id,channel,goal.amount,method));
                        }
                    }
                    String n=PaymentPage.counterparty(s,goal.amount,known);
                    if(n.isEmpty()&&combined!=null&&combined.amount==goal.amount){
                        n=combined.name;
                        RecognitionLog.record(this,goal.id,channel,"支付页","同一窗口分次显示，已核对金额");
                    }
                    if(!n.isEmpty()){
                        remember(channel,goal.amount,"out","",n);
                        complete(goal,n,false);return;
                    }
                    if(!goal.triedVision&&!goal.sawResult)goal.reason=s.isEmpty()?"支付窗口没有可读文字":amounts.isEmpty()?"页面未提供可核对的金额":"支付页未读到商户";
                    boolean candidate=PaymentPage.canReadWindow(s,known,goal.amount);
                    if(candidate&&amounts.isEmpty())suggest(goal,id,PaymentPage.suggestion(s));
                    if(candidate&&amounts.contains(goal.amount))goal.resultWindow=id;
                    if(candidate&&!goal.triedVision){
                        if(!goal.sawResult){
                            Payee pagePayee=Payee.page(s);
                            String reason=amounts.isEmpty()?"结果页未提供可核对的金额":pagePayee.conflict?pagePayee.reason:"金额一致，页面未提供可靠商户";
                            RecognitionLog.record(this,goal.id,channel,"页面",reason);
                        }
                        goal.sawResult=true;
                        if(Build.VERSION.SDK_INT<34)goal.reason="当前系统不支持支付窗口识图";
                        else if(!goal.permitsVision(local))goal.reason=local.getBoolean("windowOcr",false)?
                                "本笔仅由页面记下，未授权页面账单识图":"本次支付未授权窗口识图";
                    }
                    boolean sameScan=earlyWindow==id&&earlyPackage.equals(target)&&goal.stamp>=earlyAt-1500&&goal.stamp<=earlyAt+4000&&
                        local.getBoolean("windowEarly",false)&&(goal.earlyInFlight||!earlyIssue.isEmpty());
                    if(Build.VERSION.SDK_INT>=34&&!goal.triedVision&&(!sameScan||goal.earlyFailed)&&goal.permitsVision(local)&&candidate&&
                            (goal.visionWindow<0||goal.visionWindow==id)&&SystemClock.elapsedRealtime()>=goal.retryAfter&&
                            (goal.step>=1||s.trim().isEmpty()||PaymentPage.matches(s,goal.amount)||PaymentPage.successPanel(s))){
                        goal.visionAttempts++;goal.visionWindow=id;
                        RecognitionLog.record(this,goal.id,channel,"窗口识图",goal.visionAttempts==1?"开始本机识别":"同一支付窗口重试");
                        goal.triedVision=true;goal.visionRunning=true;goal.reason="正在核对支付窗口";
                        WindowReader.read(this,id,goal.amount,false,(result,reason)->{
                            if(pending!=goal||!goal.live())return;
                            goal.visionRunning=false;
                            if(!goal.acceptsWindow(id)){goal.reason="已切换支付窗口，跳过先前图像";return;}
                            if(!permitsWindow(false)||!goal.permitsVision(local)){goal.reason="支付窗口识图已暂停";return;}
                            if(result!=null&&result.amount==goal.amount){
                                RecognitionLog.record(this,goal.id,channel,"窗口识图",result.evidence);
                                remember(channel,goal.amount,"out","",result.name);complete(goal,result.name,true);
                            }
                            else{
                                if(VisualReceipt.conflicting(reason))goal.discardDraft();
                                goal.reason=reason;
                                RecognitionLog.record(this,goal.id,channel,"窗口识图",reason);
                                if(WindowReader.transientFailure(reason)&&goal.visionAttempts<2&&!sameScan&&
                                        System.currentTimeMillis()-goal.stamp<7000){
                                    // A transition can expose a blank first frame. Recheck the
                                    // same live result window and all gates on the next sample.
                                    goal.retryAfter=SystemClock.elapsedRealtime()+480;
                                    goal.triedVision=false;
                                    h.postDelayed(()->{if(pending==goal)sample(false);},510);
                                }else note(this,reason);
                            }
                        });
                    }
                    // A specific row already exists. Never insert another from partial text.
                    return;
                }
            }
            if(goal==null&&(success||known&&Trade.has(s,PaymentPage.FINISH))){
                android.util.DisplayMetrics size=getResources().getDisplayMetrics();
                readAhead(target,id,s,known||screen.resultLayout(s,size.widthPixels,size.heightPixels));
            }
            if(goal==null&&Capture.bound&&known&&success&&!Trade.has(s,PaymentPage.FINISH)){
                PaymentPage.Hint early=PaymentPage.beforeNotice(target,s,true,System.currentTimeMillis());
                if(early!=null&&(leftResult||!lastKey.equals(channel+"|out|"+early.amount))){
                    clearHint();hint=early;h.postDelayed(expireHint,4000);
                }
            }
            if(!success){
                if(screen.fields.size()>2&&!known&&!Trade.has(s,PaymentPage.FINISH))leftResult=true;
                // A brief result can disappear before Android delivers its notification.
                // Retain just the parsed fields, never a node tree, screenshot or page text.
                if(goal==null&&Capture.bound&&Trade.has(s,PaymentPage.FINISH)){
                    PaymentPage.Hint early=PaymentPage.beforeNotice(target,s,known,System.currentTimeMillis());
                    if(early!=null&&(leftResult||!lastKey.equals(channel+"|out|"+early.amount)||
                            !Book.eqName(early.name,lastName))){
                        if(hint==null||!hint.pkg.equals(early.pkg)||hint.amount!=early.amount||!hint.name.equals(early.name)){
                            clearHint();hint=early;h.postDelayed(expireHint,4000);
                        }
                    }
                }
                return;
            }
            long at=System.currentTimeMillis();
            Trade t=Trade.parse(channel,"",s,"页面",at);if(t==null)return;
            if(!Book.generic(t.name))clearHint();
            String key=channel+"|"+t.kind+"|"+t.amount;
            boolean same=key.equals(lastKey)&&!leftResult&&at-lastAt<90000&&
                (t.ref.isEmpty()||lastRef.isEmpty()||lastRef.equals(t.ref));
            if(same&&!Book.generic(lastName)&&!Book.generic(t.name)&&!Book.eqName(lastName,t.name))same=false;
            boolean better=same&&Book.generic(lastName)&&!Book.generic(t.name);
            if(same&&!better){
                if(!t.pending&&!t.account.isEmpty()&&!t.account.equals(lastMethod)){
                    String session=lastSession;lastMethod=t.account;
                    Book.io.execute(()->Book.get(this).fillSessionFunding(session,t));
                }
                lastAt=at;return;
            }
            if(!same)remember(channel,t.amount,t.kind,t.ref,t.name);
            else{lastName=t.name;lastAt=at;}
            t.pageSession=lastSession;lastMethod=t.account;
            local.edit().putLong("lastPage",at).apply();
            Book.io.execute(()->Book.get(this).record(t,"page"+t.pageSession+"|"+t.name+"|"+t.ref));
        }catch(RuntimeException ignored){if(goal!=null)goal.reason="支付窗口暂不可读";}
        finally{
            if(retry&&pending==goal&&goal!=null){
                if(++goal.step<RETRIES.length&&goal.live()){
                    h.postDelayed(followUp,RETRIES[goal.step]-RETRIES[goal.step-1]);
                }else if(goal.waitingForImage()&&goal.live()){
                    h.postDelayed(followUp,Math.max(100,15010-(System.currentTimeMillis()-goal.stamp)));
                }else finish(goal,goal.waitingForImage()?"窗口识图超时":goal.reason);
            }
        }
    }
    boolean permitsWindow(boolean early){
        return active==this&&bound&&enabled&&local!=null&&local.getBoolean("windowOcr",false)&&
            (!early||local.getBoolean("windowEarly",false))&&!getSystemService(KeyguardManager.class).isKeyguardLocked();
    }
    private void readAhead(String target,int id,String text,boolean known){
        if(Build.VERSION.SDK_INT<34||!local.getBoolean("windowOcr",false)||!local.getBoolean("windowEarly",false)||
                !local.getBoolean("windowPage",false)&&!Capture.bound||
                id<0||earlyRunning||!PaymentPage.canReadAhead(text,known))return;
        long now=System.currentTimeMillis();
        if(id==earlyWindow&&target.equals(earlyPackage)&&now-earlyAt<12000)return;
        Set<Long> amounts=PaymentPage.totals(text);
        long expected=amounts.isEmpty()?0:amounts.iterator().next();
        if(expected>0&&!PaymentPage.counterparty(text,expected,known).isEmpty())return;
        earlyAt=now;failedEarlyAt=0;earlyWindow=id;earlyPackage=target;earlyRunning=true;earlyIssue="";
        int epoch=++earlyGeneration;
        WindowReader.read(this,id,expected,true,(result,reason)->{
            if(epoch!=earlyGeneration)return;
            earlyRunning=false;
            Pending watch=pending;
            boolean paired=watch!=null&&watch.pkg.equals(target)&&watch.stamp>=now-1500&&watch.stamp<=now+4000&&
                    watch.acceptsWindow(id)&&watch.live();
            if(watch!=null)watch.earlyInFlight=false;
            if(!enabled||!bound||active!=this||!local.getBoolean("windowOcr",false)||
                    !local.getBoolean("windowEarly",false)||getSystemService(KeyguardManager.class).isKeyguardLocked())return;
            if(result==null){
                // A transition may have supplied a blank frame. Allow the normal
                // post-notification lookup once the amount is independently known.
                boolean incomplete=WindowReader.transientFailure(reason);
                earlyIssue=reason;
                if(incomplete)failedEarlyAt=now;
                if(paired&&watch.permitsVision(local)){
                    if(VisualReceipt.conflicting(reason))watch.discardDraft();
                    watch.earlyFailed=incomplete;watch.reason=reason;note(this,reason);
                    RecognitionLog.record(this,watch.id,Capture.channel(target),"提前识图",reason);
                    if(incomplete)h.postDelayed(()->{if(pending==watch)sample(false);},440);
                }
                return;
            }
            PaymentPage.Hint value=new PaymentPage.Hint(target,result.name,result.amount,now,true);
            if(watch!=null){
                if(paired&&watch.permitsVision(local)&&value.finishesFor(watch.pkg,watch.amount,watch.stamp,System.currentTimeMillis())){
                    RecognitionLog.record(this,watch.id,Capture.channel(target),"提前识图",result.evidence);
                    remember(Capture.channel(target),result.amount,"out","",result.name);
                    complete(watch,result.name,true);
                    return;
                }
                if(!paired)return;
                if(watch.amount!=value.amount){
                    watch.discardDraft();watch.triedVision=true;watch.reason="支付窗口与原账不匹配，未覆盖";return;
                }
                // With page-only enrichment disabled, keep waiting for the paired notice.
            }
            if(System.currentTimeMillis()-now<5000){
                clearHint();hint=value;h.postDelayed(expireHint,Math.max(1,5000-(System.currentTimeMillis()-now)));
            }
        });
    }
    private void remember(String channel,long amount,String kind,String ref,String name){
        leftResult=false;lastKey=channel+"|"+kind+"|"+amount;lastAt=System.currentTimeMillis();
        lastRef=ref;lastName=name;lastMethod="";lastSession=Book.uuid();
    }
    private void finish(Pending watch,String reason){
        if(pending!=watch)return;
        pending=null;h.removeCallbacks(followUp);
        RecognitionLog.record(this,watch.id,Capture.channel(watch.pkg),"未补全",reason);note(this,reason);
    }
    private void complete(Pending watch,String name,boolean vision){
        if(pending!=watch||(vision?System.currentTimeMillis()-watch.stamp>=15000:!watch.live()))return;
        MerchantDraft.forget(watch.id);
        if(watch.earlyInFlight){earlyGeneration++;earlyRunning=false;}
        pending=null;h.removeCallbacks(followUp);
        String session=lastSession;
        local.edit().putLong("lastPage",System.currentTimeMillis()).apply();
        Book.io.execute(()->{
            String issue=Book.get(this).fillMerchant(watch.id,Capture.channel(watch.pkg),watch.amount,name,session,vision);
            String reason=issue.isEmpty()?(vision?"已从支付窗口识图补全商户":"已从支付页补全商户"):issue;
            RecognitionLog.record(this,watch.id,Capture.channel(watch.pkg),issue.isEmpty()?"已补全":"未覆盖",reason);
            note(this,reason);
        });
    }
}

