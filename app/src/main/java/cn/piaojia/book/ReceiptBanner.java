package cn.piaojia.book;

import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** A single, touch-pausable receipt. Enrichment never restarts the entrance animation. */
final class ReceiptBanner extends LinearLayout {
    private final WindowManager wm;
    private final String id;
    private final boolean demo,expanded,dark,animate;
    private final int ink,muted,accent,paper,tint,edge;
    private final TextView merchant,details,price;
    private final View timer;
    private final float speed;
    private final Runnable timeout=()->leave(false);
    private final BroadcastReceiver screenOff=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){removeNow();}
    };
    private boolean registered,leaving,dragging,touched,over;
    private float x,y;
    private long remaining,deadline;
    private final int slop;

    ReceiptBanner(Context context,JSONObject row,JSONObject prefs){
        super(context);
        wm=context.getSystemService(WindowManager.class);
        id=row.optString("id");demo=Feedback.DEMO.equals(id);
        expanded="full".equals(prefs.optString("feedback"));
        speed=(float)Math.min(1.4,Math.max(0,prefs.optDouble("motion",1)));
        animate=speed>0&&ValueAnimator.areAnimatorsEnabled();
        String mode=prefs.optString("theme","auto");
        dark="dark".equals(mode)||"auto".equals(mode)&&
            (getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        String skin=prefs.optString("skin");
        boolean blue=skin.equals("express"),warm=skin.equals("letter")||skin.equals("silk");
        ink=dark?0xfff5f4ee:0xff202b33;
        muted=dark?0xffbcc6cc:0xff5d6b71;
        accent=blue?(dark?0xff95cdff:0xff1467ac):warm?(dark?0xffffbe92:0xff9e442b):(dark?0xff91e0c2:0xff176653);
        paper=dark?(warm?0xff302b29:0xff202931):warm?0xfffff8e9:blue?0xfff8fbff:0xfffffefa;
        tint=(accent&0xffffff)|(dark?0x26000000:0x16000000);
        edge=dark?0x2fffffff:0x1c253638;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);
        setBackground(surface(paper,22,edge));setClipToOutline(true);setElevation(d(8));
        setPadding(d(13),d(10),d(12),d(4));
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);

        LinearLayout title=horizontal();
        ImageView mark=new ImageView(context);
        mark.setImageResource(R.drawable.ticket);mark.setColorFilter(accent);
        mark.setPadding(d(5),d(5),d(5),d(5));mark.setBackground(surface(tint,9,0));
        mark.setRotation(-7);title.addView(mark,new LayoutParams(d(29),d(29)));
        merchant=label("",16,ink,true);
        LayoutParams nameSpace=new LayoutParams(0,-2,1);
        nameSpace.setMarginStart(d(9));nameSpace.setMarginEnd(d(6));
        title.addView(merchant,nameSpace);
        price=label("",20,ink,true);price.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        price.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,TypedValue.COMPLEX_UNIT_SP);
        int width=displayWidth();
        price.setMaxWidth(Math.max(d(106),Math.round(width*.43f)));
        title.addView(price,new LayoutParams(-2,d(31)));
        title.setOnClickListener(v->edit());
        addView(title,new LayoutParams(-1,-2));

        LinearLayout meta=horizontal();
        details=label("",12,muted,false);details.setPadding(d(2),0,d(3),0);
        details.setOnClickListener(v->edit());
        meta.addView(details,new LayoutParams(0,d(40),1));
        if(demo)meta.addView(action("知道了",true,()->leave(false)));
        else{
            meta.addView(action("修改",true,this::edit));
            meta.addView(action("撤销",false,()->{
                cancelNotification();leave(true);
                Book.io.execute(()->Book.get(context).undo(id));
            }));
        }
        addView(meta,new LayoutParams(-1,-2));
        if(expanded)addCategories(row,prefs);
        timer=new View(context);timer.setBackground(surface(accent,2,0));
        timer.setAlpha(.58f);timer.setPivotX(0);
        LayoutParams line=new LayoutParams(-1,d(2));line.setMargins(d(8),d(2),d(8),0);
        addView(timer,line);
        remaining=Math.max(expanded?6:2,Math.min(30,prefs.optInt("seconds",4)))*1000L;
        bind(row,false);
    }
    private int displayWidth(){
        if(Build.VERSION.SDK_INT>=30)try{return wm.getCurrentWindowMetrics().getBounds().width();}catch(RuntimeException ignored){}
        return getResources().getDisplayMetrics().widthPixels;
    }
    private int d(int value){return Feedback.dp(getContext(),value);}
    private long duration(int value){return Math.round(value*speed);}
    private GradientDrawable surface(int color,int radius,int stroke){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(d(radius));
        if(stroke!=0)bg.setStroke(Math.max(1,d(1)),stroke);
        return bg;
    }
    private LinearLayout horizontal(){
        LinearLayout line=new LinearLayout(getContext());
        line.setOrientation(HORIZONTAL);line.setGravity(Gravity.CENTER_VERTICAL);return line;
    }
    private TextView label(String value,int sp,int color,boolean bold){
        TextView v=new TextView(getContext());v.setSingleLine();v.setText(value);
        v.setTextSize(sp);v.setTextColor(color);v.setIncludeFontPadding(false);
        v.setEllipsize(TextUtils.TruncateAt.END);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return v;
    }
    private View action(String title,boolean primary,Runnable run){
        FrameLayout hit=new FrameLayout(getContext());
        TextView caption=label(title,13,primary?accent:muted,true);
        caption.setGravity(Gravity.CENTER);caption.setPadding(d(14),0,d(14),0);
        caption.setBackground(surface(primary?tint:Color.TRANSPARENT,16,primary?0:edge));
        hit.addView(caption,new FrameLayout.LayoutParams(-2,d(31),Gravity.CENTER));
        hit.setPadding(d(3),0,d(3),0);hit.setMinimumHeight(d(42));
        hit.setContentDescription(title);hit.setOnClickListener(v->{if(!leaving)run.run();});
        return hit;
    }
    private void addCategories(JSONObject row,JSONObject prefs){
        boolean income="in".equals(row.optString("kind"));
        if("move".equals(row.optString("kind"))||"review".equals(row.optString("state")))return;
        HorizontalScrollView scroller=new HorizontalScrollView(getContext());
        scroller.setHorizontalScrollBarEnabled(false);scroller.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout choices=horizontal();scroller.addView(choices);
        LinkedHashSet<String> categories=new LinkedHashSet<>(Arrays.asList(income?
            new String[]{"工资","奖金","副业","经营","投资","红包","闲置","其他收入"}:
            new String[]{"餐饮","饮品","购物","出行","生鲜","居家","通讯","AI","API","魔法","Steam","软件","娱乐","爱车","美护","快递","数码","医疗","人情","学习","旅行","其他"}));
        JSONObject custom=prefs.optJSONObject("custom");
        if(custom!=null)for(Iterator<String> it=custom.keys();it.hasNext();){
            String name=it.next();JSONArray config=custom.optJSONArray(name);
            if(config!=null&&income=="in".equals(config.optString(3)))categories.add(name);
        }
        JSONArray hidden=prefs.optJSONArray("hidden");
        if(hidden!=null)for(int i=0;i<hidden.length();i++)categories.remove(hidden.optString(i));
        for(String category:categories)choices.addView(action(category,category.equals(row.optString("cat")),()->{
            leave(true);if(demo)return;
            cancelNotification();
            Book.io.execute(()->{
                Book book=Book.get(getContext());
                synchronized(book){
                    JSONObject latest=book.getRow(id);
                    if(latest.length()==0||latest.optBoolean("deleted")||latest.optBoolean("manual"))return;
                    try{
                        // A quick category choice must not prevent a delayed merchant match.
                        Book.put(latest,"cat",category,"categoryChosen",true);
                        book.update(Book.json("rows",new JSONArray().put(latest)),false);
                    }catch(JSONException ignored){}
                }
            });
        }));
        if(!categories.isEmpty())addView(scroller,new LayoutParams(-1,-2));
    }
    private void edit(){
        if(leaving)return;
        if(!demo)try{
            getContext().startActivity(new Intent(getContext(),Main.class).putExtra("route","edit:"+id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));
            cancelNotification();
        }catch(RuntimeException ignored){}
        leave(false);
    }
    private void cancelNotification(){
        getContext().getSystemService(NotificationManager.class).cancel(id.hashCode());
    }
    boolean matches(String key){return !leaving&&id.equals(key)&&isAttachedToWindow();}
    void bind(JSONObject row,boolean update){
        boolean review="review".equals(row.optString("state"));
        String name=row.optString("n"),kind=row.optString("kind");
        boolean missing=Book.generic(name)&&"out".equals(kind);
        over|=row.optBoolean("overBudget");
        merchant.setText(review?"交易待确认":missing?"商户待补充":name);
        price.setText(review&&row.optLong("amt")==0?"待确认":("out".equals(kind)?"−":"move".equals(kind)?"":"+")+Feedback.cash(row.optLong("amt")));
        price.setTextColor("in".equals(kind)||"refund".equals(kind)?accent:ink);
        String channel=row.optString("channel"),category=row.optString("cat");
        details.setText(demo?"测试小票  ·  不入账":channel+(category.isEmpty()?"":"  ·  "+category)+(over?"  ·  超预算":""));
        if(update&&animate){
            merchant.animate().cancel();merchant.setTranslationY(d(4));merchant.setAlpha(.25f);
            merchant.animate().alpha(1).translationY(0).setDuration(duration(170)).setInterpolator(new DecelerateInterpolator()).start();
        }
        if(update&&!touched&&deadline-SystemClock.uptimeMillis()<1600){pause();remaining=1600;resume();}
    }
    void show(){
        int width=Math.min(displayWidth()-d(24),d(472));
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,-2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_SECURE,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;lp.y=d(9);
        wm.addView(this,lp);
        post(()->{
            if(leaving||!isAttachedToWindow())return;
            if(animate){
                setPivotY(0);setPivotX(getWidth()/2f);setAlpha(.15f);
                setTranslationY(-d(30));setScaleX(.92f);setScaleY(.82f);
                animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setDuration(duration(290))
                    .setInterpolator(new OvershootInterpolator(.74f)).start();
            }
            resume();
        });
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if(Build.VERSION.SDK_INT>=33)getContext().registerReceiver(screenOff,filter,Context.RECEIVER_NOT_EXPORTED);
        else getContext().registerReceiver(screenOff,filter);
        registered=true;
    }
    private void pause(){
        removeCallbacks(timeout);timer.animate().cancel();
        if(deadline!=0)remaining=Math.max(0,deadline-SystemClock.uptimeMillis());
    }
    private void resume(){
        if(leaving||touched)return;
        deadline=SystemClock.uptimeMillis()+remaining;
        if(animate)timer.animate().scaleX(0).setDuration(remaining).setInterpolator(new LinearInterpolator()).start();
        else timer.setVisibility(INVISIBLE);
        postDelayed(timeout,remaining);
    }
    private void leave(boolean fast){
        if(leaving)return;
        leaving=true;pause();animate().cancel();
        if(!animate||!isAttachedToWindow()){removeNow();return;}
        animate().alpha(0).translationY(-d(fast?48:25)).scaleX(.95f).scaleY(.90f)
            .setDuration(duration(fast?125:175)).setInterpolator(new AccelerateInterpolator())
            .withEndAction(this::removeNow).start();
    }
    void removeNow(){
        leaving=true;removeCallbacks(timeout);animate().cancel();timer.animate().cancel();
        try{if(getParent()!=null)wm.removeViewImmediate(this);}catch(RuntimeException ignored){}
        if(Feedback.current==this)Feedback.current=null;
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(timeout);timer.animate().cancel();
        if(registered){getContext().unregisterReceiver(screenOff);registered=false;}
        if(Feedback.current==this)Feedback.current=null;
        super.onDetachedFromWindow();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(leaving)return true;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            x=e.getRawX();y=e.getRawY();dragging=false;touched=true;pause();
        }
        float dy=e.getRawY()-y;
        if(action==MotionEvent.ACTION_MOVE&&dy < -slop&&-dy>Math.abs(e.getRawX()-x)&&!dragging){
            dragging=true;animate().cancel();
            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);cancel.recycle();
        }
        if(dragging&&action==MotionEvent.ACTION_MOVE&&animate){
            setTranslationY(Math.min(0,dy*.75f));setAlpha(Math.max(.35f,1+dy/d(150)));
        }
        boolean consumed=dragging||super.dispatchTouchEvent(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            touched=false;
            if(dragging&&action==MotionEvent.ACTION_UP&&dy < -d(26))leave(true);
            else if(!leaving){
                if(dragging&&animate)animate().translationY(0).alpha(1).scaleX(1).scaleY(1).setDuration(duration(185)).start();
                remaining=Math.max(remaining,1600);resume();
            }
            dragging=false;
        }
        return consumed||action==MotionEvent.ACTION_DOWN;
    }
}
