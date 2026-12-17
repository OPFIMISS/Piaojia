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
    private static final int[] RETRIES={0,80,215,470,920,1650,2850,4300,6500,9300,11400};
    private static Pending deferred;
    private static final Runnable discardDeferred=()->deferred=null;
    private static long lastRepair;
    private long lastEvent,earlyAt,failedEarlyAt;
    private int earlyWindow=-1,earlyGeneration;
    private String earlyPackage="";
    private boolean earlyRunning;
    private final Runnable settle=()->sample(false);
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable onChange=()->sample(false);
    private final Runnable followUp=()->sample(true);
    private SharedPreferences local;
    private String pkg="",windowClass="",classPackage="",lastKey="",lastName="",lastRef="",lastSession="";
    private long lastAt,classAt;
    private int windowId=-1;
    private boolean leftResult=true;
    private volatile boolean enabled;
    private Pending pending;
    private PaymentPage.Hint hint;
    private final Runnable expireHint=()->hint=null;
    private void clearHint(){
        h.removeCallbacks(expireHint);hint=null;
    }
    private static final class Pending {
        final String id,pkg;
        final long amount,stamp;
        int step;
        boolean triedVision,fromNotice,visionRunning,sawResult,earlyFailed;
        String reason="未找到支付结果窗口";
        Pending(String id,String pkg,long amount,long stamp,boolean fromNotice){
            this.id=id;this.pkg=pkg;this.amount=amount;this.stamp=stamp;this.fromNotice=fromNotice;
        }
        boolean permitsVision(SharedPreferences local){
            return local.getBoolean("windowOcr",false)&&(fromNotice||local.getBoolean("windowPage",false));
        }
        boolean live(){return System.currentTimeMillis()-stamp<(visionRunning?15000:12000);}
    }
    static void note(android.content.Context ctx,String message){
        ctx.getSharedPreferences("local",0).edit().putString("merchantStatus",message)
            .putLong("merchantAt",System.currentTimeMillis()).apply();
        ctx.sendBroadcast(new android.content.Intent(Book.CHANGED).setPackage(ctx.getPackageName()));
    }
    static void observe(Context ctx,String id,String channel,long amount,long stamp,boolean fromNotice){
        if(amount<=0||System.currentTimeMillis()-stamp>=12000)return;
        String pkg="微信".equals(channel)?Capture.WX:Capture.ALI;
        Pending request=new Pending(id,pkg,amount,stamp,fromNotice);
        main.post(()->{
            PageService s=active;
            if(s!=null&&bound){s.accept(request);return;}
            if(!Book.get(ctx).cfg().optBoolean("access",true)){note(ctx,"已记录金额，页面识别已暂停");return;}
            // A notification may arrive just before the OS finishes binding us after an update.
            defer(request);
            note(ctx,"无障碍尚未连接，已暂存这笔的匹配请求");
        });
    }
    private static void defer(Pending request){
        deferred=request;main.removeCallbacks(discardDeferred);
        main.postDelayed(discardDeferred,Math.max(1,request.stamp+12000-System.currentTimeMillis()));
    }
    private void accept(Pending request){
        if(!enabled||!request.live()||active!=this||!bound)return;
        request.earlyFailed=failedEarlyAt>0&&Math.abs(request.stamp-failedEarlyAt)<=4000;
        if(pending!=null&&pending.id.equals(request.id)){
            if(pending.fromNotice||!request.fromNotice)return;
            pending.fromNotice=true;request=pending;
        }
        h.removeCallbacks(followUp);pending=request;
        PaymentPage.Hint early=hint;
        if(early!=null&&(!early.visual||request.permitsVision(local)))clearHint();
        String channel=Capture.channel(request.pkg);
        if(early!=null&&early.matches(request.pkg,request.amount,request.stamp,System.currentTimeMillis())&&
                (!early.visual||request.permitsVision(local)&&local.getBoolean("windowEarly",false))&&
                !getSystemService(KeyguardManager.class).isKeyguardLocked()){
            remember(channel,request.amount,"out","",early.name);complete(request,early.name,early.visual);return;
        }
        note(this,"已记录金额，正在核对支付页");
        h.post(followUp);
    }
    static void setEnabled(boolean value){
        main.post(()->{
            if(!value){deferred=null;main.removeCallbacks(discardDeferred);}
            PageService s=active;
            if(s==null)return;
            boolean changed=s.enabled!=value;s.enabled=value;
            if(!value)s.reset();
            else if(changed)s.configure();
        });
    }
    private void reset(){
        h.removeCallbacksAndMessages(null);queued=false;pending=null;hint=null;
        earlyGeneration++;earlyRunning=false;earlyWindow=-1;earlyAt=0;failedEarlyAt=0;earlyPackage="";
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
            if(s==null)return;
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
        local.edit().putLong("pageConnectedAt",bound?System.currentTimeMillis():0).apply();
        sendBroadcast(new Intent(Book.CHANGED).setPackage(getPackageName()));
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
                pending.visionRunning=false;pending.step=0;defer(pending);
            }
            active=null;bound=false;reportConnection();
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
        if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            String type=String.valueOf(event.getClassName());
            if(!type.startsWith("android.widget.")&&!type.startsWith("android.view.")&&
                    (PaymentPage.resultClass(type)||!PaymentPage.resultClass(windowClass)||!p.equals(classPackage)||
                    event.getWindowId()!=windowId||type.startsWith(p+"."))){
                windowClass=type;classPackage=p;classAt=SystemClock.elapsedRealtime();windowId=event.getWindowId();
            }
        }
        // A brief success accessibility event can vanish before the next tree snapshot.
        // Only a parsed, complete payment hint survives the callback.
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
                    if(known||PaymentPage.successPanel(text)){
                        PaymentPage.Hint early=PaymentPage.beforeNotice(p,text,known,System.currentTimeMillis());
                        if(early!=null){
                            Pending watch=pending;
                            if(watch!=null&&watch.live()&&early.matches(watch.pkg,watch.amount,watch.stamp,System.currentTimeMillis())){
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
        if(!queued){
            queued=true;
            boolean transition=event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
            h.postDelayed(onChange,pending!=null||transition?8:45);
            if(transition&&PaymentPage.resultClass(windowClass)){
                h.removeCallbacks(settle);h.postDelayed(settle,175);
            }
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
        int total;
        boolean input,blocked,resultResource;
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
                if(!resultResource)resultResource=PaymentPage.resultResource(node.getViewIdResourceName());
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
            Set<String> lines=new LinkedHashSet<>();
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
                        Capture.add(lines,PaymentPage.joinFragments(words));words.clear();
                    }
                    words.add(f.text);prev=f;
                }
                Capture.add(lines,PaymentPage.joinFragments(words));i=j;
            }
            return PaymentPage.canonical(String.join("\n",lines));
        }
    }
    private void sample(boolean retry){
        if(!retry)queued=false;
        Pending watch=pending;
        if(watch!=null&&!watch.live()){finish(watch,watch.visionRunning?"窗口识图超时，可从截图补充":watch.reason);watch=null;}
        if(!enabled||!bound||active!=this||retry&&watch==null)return;
        final Pending goal=watch;
        String target=goal==null?pkg:goal.pkg;
        try{
            String channel=Capture.channel(target);
            if(channel==null||getSystemService(KeyguardManager.class).isKeyguardLocked())return;
            AccessibilityNodeInfo root=paymentRoot(target);
            if(root==null){
                if(goal!=null&&!goal.triedVision&&"未找到支付结果窗口".equals(goal.reason))goal.reason="支付窗口已关闭或暂不可读";
                return;
            }
            int id=root.getWindowId();Visible screen=new Visible();
            try{screen.visit(root,0,target);}finally{root.recycle();}
            if(screen.blocked||screen.input){
                leftResult=true;if(goal!=null&&!goal.triedVision&&goal.step==0)goal.reason="已跳过输入或受保护页面";return;
            }
            String s=screen.text();
            boolean known=screen.resultResource||target.equals(classPackage)&&windowId==id&&SystemClock.elapsedRealtime()-classAt<14000&&PaymentPage.resultClass(windowClass);
            boolean success=Trade.has(s,PaymentPage.SUCCESS);
            if(goal!=null){
                if(PaymentPage.unsafe(s)){if(!goal.triedVision&&goal.step==0)goal.reason="已排除非支付结果页";return;}
                Set<Long> amounts=PaymentPage.totals(s);
                if(amounts.size()>1||!amounts.isEmpty()&&!amounts.contains(goal.amount)){
                    goal.reason="页面与原账金额不符，未合并";
                    if(!success)return;
                }else{
                    String n=PaymentPage.counterparty(s,goal.amount,known);
                    if(!n.isEmpty()){
                        remember(channel,goal.amount,"out","",n);
                        complete(goal,n,false);return;
                    }
                    if(!goal.triedVision&&!goal.sawResult)goal.reason=s.isEmpty()?"支付窗口没有可读文字":amounts.isEmpty()?"页面未提供可核对的金额":"支付页未读到商户";
                    boolean candidate=PaymentPage.canReadWindow(s,known,goal.amount);
                    if(candidate&&!goal.triedVision){
                        goal.sawResult=true;
                        if(Build.VERSION.SDK_INT<34)goal.reason="页面缺少商户，可从付款截图补充";
                        else if(!goal.permitsVision(local))goal.reason="未开启对应的支付窗口识图，可从截图补充";
                    }
                    boolean sameScan=earlyWindow==id&&earlyPackage.equals(target)&&Math.abs(earlyAt-goal.stamp)<=4000&&
                        local.getBoolean("windowEarly",false);
                    if(Build.VERSION.SDK_INT>=34&&!goal.triedVision&&(!sameScan||goal.earlyFailed)&&goal.permitsVision(local)&&candidate&&
                            (goal.step>=1||PaymentPage.matches(s,goal.amount)||PaymentPage.successPanel(s))){

                        goal.triedVision=true;goal.visionRunning=true;goal.reason="正在核对支付窗口";
                        WindowReader.read(this,id,goal.amount,false,(result,reason)->{
                            if(pending!=goal||!goal.live())return;
                            goal.visionRunning=false;
                            if(!permitsWindow(false)||!goal.permitsVision(local)){goal.reason="支付窗口识图已暂停";return;}
                            if(result!=null&&result.amount==goal.amount){
                                remember(channel,goal.amount,"out","",result.name);complete(goal,result.name,true);
                            }
                            else{goal.reason=reason;note(this,reason);}
                        });
                    }
                    // A specific row already exists. Never insert another from partial text.
                    return;
                }
            }
            if(goal==null&&(success||known&&Trade.has(s,PaymentPage.FINISH)))readAhead(target,id,s,known);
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
            if(same&&!better){lastAt=at;return;}
            if(!same)remember(channel,t.amount,t.kind,t.ref,t.name);
            else{lastName=t.name;lastAt=at;}
            t.pageSession=lastSession;
            local.edit().putLong("lastPage",at).apply();
            Book.io.execute(()->Book.get(this).record(t,"page"+t.pageSession+"|"+t.name+"|"+t.ref));
        }catch(RuntimeException ignored){if(goal!=null)goal.reason="支付窗口暂不可读";}
        finally{
            if(retry&&pending==goal&&goal!=null){
                if(++goal.step<RETRIES.length&&goal.live()){
                    h.postDelayed(followUp,RETRIES[goal.step]-RETRIES[goal.step-1]);
                }else if(goal.visionRunning&&goal.live()){
                    h.postDelayed(followUp,Math.max(100,15010-(System.currentTimeMillis()-goal.stamp)));
                }else finish(goal,goal.visionRunning?"窗口识图超时，可从截图补充":goal.reason);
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
        earlyAt=now;failedEarlyAt=0;earlyWindow=id;earlyPackage=target;earlyRunning=true;
        int epoch=++earlyGeneration;
        WindowReader.read(this,id,expected,true,(result,reason)->{
            if(epoch!=earlyGeneration)return;
            earlyRunning=false;
            if(!enabled||!bound||active!=this||!local.getBoolean("windowOcr",false)||
                    !local.getBoolean("windowEarly",false)||getSystemService(KeyguardManager.class).isKeyguardLocked())return;
            Pending watch=pending;
            if(result==null){
                // A transition may have supplied a blank frame. Allow the normal
                // post-notification lookup once the amount is independently known.
                boolean incomplete=WindowReader.NO_MATCH.equals(reason);
                if(incomplete)failedEarlyAt=now;
                if(watch!=null&&watch.pkg.equals(target)&&Math.abs(watch.stamp-now)<=4000){
                    watch.earlyFailed=incomplete;watch.reason=reason;note(this,reason);
                }
                return;
            }
            PaymentPage.Hint value=new PaymentPage.Hint(target,result.name,result.amount,now,true);
            if(watch!=null){
                if(watch.permitsVision(local)&&watch.live()&&value.matches(target,watch.amount,watch.stamp,System.currentTimeMillis())&&watch.pkg.equals(target)){
                    remember(Capture.channel(target),result.amount,"out","",result.name);
                    complete(watch,result.name,true);
                    return;
                }
                if(!watch.pkg.equals(target)||!watch.live()||Math.abs(watch.stamp-now)>4000)return;
                if(watch.amount!=value.amount){
                    watch.triedVision=true;watch.reason="支付窗口与原账不匹配，未覆盖";return;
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
        lastRef=ref;lastName=name;lastSession=Book.uuid();
    }
    private void finish(Pending watch,String reason){
        if(pending!=watch)return;
        pending=null;h.removeCallbacks(followUp);note(this,reason);
    }
    private void complete(Pending watch,String name,boolean vision){
        if(pending!=watch||!watch.live())return;
        pending=null;h.removeCallbacks(followUp);
        String session=lastSession;
        local.edit().putLong("lastPage",System.currentTimeMillis()).apply();
        Book.io.execute(()->{
            boolean saved=Book.get(this).fillMerchant(watch.id,Capture.channel(watch.pkg),watch.amount,name,session);
            note(this,saved?(vision?"已从支付窗口识图补全商户":"已从支付页补全商户"):"账单已变更或同额交易有冲突，未覆盖");
        });
    }
}

