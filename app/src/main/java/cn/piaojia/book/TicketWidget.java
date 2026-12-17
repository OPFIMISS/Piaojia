package cn.piaojia.book;

import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.time.*;
import org.json.*;

public class TicketWidget extends AppWidgetProvider {
 static void refresh(Context context){
    Context c=context.getApplicationContext();
    AppWidgetManager mgr=AppWidgetManager.getInstance(c);
    int[] ids=mgr.getAppWidgetIds(new ComponentName(c,TicketWidget.class));if(ids.length==0)return;
    Book.io.execute(()->new TicketWidget().onUpdate(c,mgr,ids));
 }
 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
    JSONObject doc=Book.get(c).snapshot(false),cfg=doc.optJSONObject("cfg");JSONArray arr=doc.optJSONArray("rows");LocalDate date=LocalDate.now();
    String mode=cfg.optString("widget","today"),label="今日支出",value="",last="暂无账单";long out=0,total=0;
    for(int j=0;j<arr.length();j++){
        JSONObject b=arr.optJSONObject(j);if(b==null||b.optString("state").equals("review"))continue;
        if(last.equals("暂无账单"))last=b.optString("n")+"  "+Feedback.cash(b.optLong("amt"));
        LocalDate when=Instant.ofEpochMilli(b.optLong("t")).atZone(ZoneId.systemDefault()).toLocalDate();
        long delta=b.optLong("amt")*("out".equals(b.optString("kind"))?1:"refund".equals(b.optString("kind"))?-1:0);
        if(when.equals(date))out+=delta;
        if(YearMonth.from(date).equals(YearMonth.from(when)))total+=delta;
    }
    value=Feedback.cash(out);
    if(mode.equals("budget")){label="剩余预算";value=cfg.optLong("budget")>0?Feedback.cash(cfg.optLong("budget")-total):"未设置";}
    if(mode.equals("recent")){label="最近一笔";value=last;}
    if(mode.equals("pet")){label="薄荷 · 今天";value="◕ ᴗ ◕   "+Feedback.cash(out);}
    if(mode.equals("quick")){label="随手记录";value="记一笔";}
    if(mode.equals("sub")){label="下期账单";String n="暂无周期账单";Maintenance.Payments payments=new Maintenance.Payments(arr);LocalDate soon=null;JSONArray plans=cfg.optJSONArray("subs");if(plans!=null)for(int i=0;i<plans.length();i++){
      JSONObject sub=plans.optJSONObject(i);if(sub==null||sub.optBoolean("paused"))continue;
      LocalDate next=payments.nextDue(sub,date);if(next!=null&&(soon==null||next.isBefore(soon))){soon=next;n=sub.optString("n")+" · "+(date.equals(next)?"今天":(next.toEpochDay()-date.toEpochDay())+" 天后");}
    }value=n;}
    if(cfg.optBoolean("hide")||Vault.has(c,"pin"))value="••••••";
    for(int id:ids){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);v.setTextViewText(R.id.label,"票夹  ·  "+label);v.setTextViewText(R.id.value,value);v.setOnClickPendingIntent(R.id.root,Feedback.open(c,mode.equals("quick")?"add":mode.equals("sub")?"subs":"home"));v.setOnClickPendingIntent(R.id.add,Feedback.open(c,"add"));manager.updateAppWidget(id,v);}
 }
}

