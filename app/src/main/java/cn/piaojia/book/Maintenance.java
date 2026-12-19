package cn.piaojia.book;

import android.app.*;
import android.app.job.*;
import android.content.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class Maintenance extends JobService {
    private static final int CHECK_ACCESS=772;
    // One deferred check survives the short package-replacement broadcast and a cold process.
    static void checkLater(Context c){
        try{
            JobScheduler scheduler=c.getSystemService(JobScheduler.class);
            if(scheduler.getPendingJob(CHECK_ACCESS)==null)
                scheduler.schedule(new JobInfo.Builder(CHECK_ACCESS,new ComponentName(c,Maintenance.class))
                    .setMinimumLatency(8500).setOverrideDeadline(20000).build());
        }catch(RuntimeException ignored){} // Foreground checks still run if background jobs are restricted.
    }
    static void schedule(Context c){
        JobScheduler j=c.getSystemService(JobScheduler.class);
        if(j.getPendingJob(771)==null)j.schedule(new JobInfo.Builder(771,new ComponentName(c,Maintenance.class)).setPersisted(true).setPeriodic(3*3600000L).build());
    }
    static LocalDate next(JSONObject s,LocalDate now){
        try{
            LocalDate d=LocalDate.parse(s.getString("start"));String cycle=s.optString("cycle");if(!d.isBefore(now))return d;
            if(cycle.equals("month")||cycle.equals("year")){
                long diff=java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(d),YearMonth.from(now));int step=cycle.equals("year")?12:1;
                LocalDate test=d.plusMonths(diff/step*step);return test.isBefore(now)?d.plusMonths((diff/step+1)*step):test;
            }
            long step=cycle.equals("week")?7:cycle.equals("day")?1:Math.max(1,s.optInt("every",30));
            return d.plusDays(((now.toEpochDay()-d.toEpochDay()+step-1)/step)*step);
        }catch(Exception e){return null;}
    }
    // Explicit links also cover early and variable payments. One unlinked row can
    // cover only one due item, even if two household plans have the same price.
    static final class Payments {
        private final Set<String> linked=new HashSet<>();
        private final Map<String,Integer> ordinary=new HashMap<>();
        Payments(JSONArray rows){
            if(rows==null)return;
            ZoneId zone=ZoneId.systemDefault();
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.optJSONObject(i);
                if(r==null||r.optBoolean("deleted")||!"out".equals(r.optString("kind"))||"review".equals(r.optString("state")))continue;
                LocalDate paid=Instant.ofEpochMilli(r.optLong("t")).atZone(zone).toLocalDate();
                String id=r.optString("planId",r.optString("sub"));
                if(!id.isEmpty())linked.add(id+"|"+r.optString("planDue",paid.toString()));
                else ordinary.merge(paid+"|"+r.optLong("amt")+"|"+r.optString("n").trim().toLowerCase(Locale.ROOT),1,Integer::sum);
            }
        }
        LocalDate nextDue(JSONObject s,LocalDate today){
            LocalDate d=next(s,today);
            while(d!=null){
                String key=d+"|"+s.optLong("amt")+"|"+s.optString("n").trim().toLowerCase(Locale.ROOT);
                if(!linked.contains(s.optString("id")+"|"+d)){
                    int amount=ordinary.getOrDefault(key,0);
                    if(amount<1||s.optLong("amt")<=0)return d;
                    ordinary.put(key,amount-1);
                }
                d=next(s,d.plusDays(1));
            }
            return null;
        }
    }
    static void remind(Context c,JSONObject cfg){
        JSONArray a=cfg.optJSONArray("subs");if(a==null||a.length()==0)return;LocalDate today=LocalDate.now();
        SharedPreferences sp=c.getSharedPreferences("local",0);NotificationManager nm=c.getSystemService(NotificationManager.class);if(!nm.areNotificationsEnabled())return;
        Payments payments=new Payments(Book.get(c).snapshot(false).optJSONArray("rows"));
        nm.createNotificationChannel(new NotificationChannel(Feedback.NOTICE,"周期账单提醒",NotificationManager.IMPORTANCE_DEFAULT));
        for(int i=0;i<a.length();i++){
            JSONObject s=a.optJSONObject(i);if(s==null||s.optBoolean("paused"))continue;
            LocalDate d=payments.nextDue(s,today);
            if(d==null||s.optInt("lead",-1)<0)continue;
            boolean trial=false,life="life".equals(s.optString("type"));
            if(!life)try{LocalDate x=LocalDate.parse(s.optString("trial"));if(!x.isBefore(today)&&!x.isAfter(d)){trial=true;d=x;}}catch(Exception ignored){}
            long left=d.toEpochDay()-today.toEpochDay();String key="rem"+s.optString("id");
            if(left>s.optInt("lead")||sp.getString(key,"").equals(d.toString()))continue;
            String message=(left==0?"今天":left+" 天后")+(trial?"试用结束":life?"需要缴费":s.optBoolean("renew",true)?"预计扣款":"订阅到期");
            try{nm.notify(key.hashCode(),new Notification.Builder(c,Feedback.NOTICE).setSmallIcon(R.drawable.ticket).setContentTitle(cfg.optBoolean("hide")||Vault.has(c,"pin")?"周期账单提醒":s.optString("n")).setContentText(message).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(Feedback.open(c,"subs")).build());sp.edit().putString(key,d.toString()).apply();}catch(Exception ignored){}
        }
    }
    static void maintain(Context c,boolean force)throws Exception{
        JSONObject cfg=Book.get(c).cfg();SharedPreferences sp=c.getSharedPreferences("local",0);
        if(!force&&!cfg.optBoolean("autoBackup"))return;
        int days=Math.min(14,Math.max(1,cfg.optInt("keep",14)));long today=LocalDate.now().toEpochDay(),last=sp.getLong("lastBackup",0);
        boolean due=force||last==0||today-last>=cfg.optInt("freq",1);
        byte[] file=due?Vault.seal(Vault.read(c,"auto"),Backup.archive(c)):null;
        if(Backup.dir(c)!=null)Backup.local(c,file,days);
        else if(!cfg.optBoolean("davEnabled"))throw new java.io.IOException();
        if(cfg.optBoolean("davEnabled"))Network.backup(c,file,days);
        if(due)sp.edit().putLong("lastBackup",today).putBoolean("backupFailed",false).apply();
    }
    public boolean onStartJob(JobParameters p){
        if(p.getJobId()==CHECK_ACCESS){
            Book.io.execute(()->{
                try{AccessState.check(getApplicationContext(),true);}
                finally{new android.os.Handler(getMainLooper()).post(()->jobFinished(p,false));}
            });
            return true;
        }
        new Thread(()->{try{remind(this,Book.get(this).cfg());maintain(this,false);}catch(Exception e){getSharedPreferences("local",0).edit().putBoolean("backupFailed",true).apply();}finally{jobFinished(p,false);}},"pj-maintenance").start();return true;
    }
    public boolean onStopJob(JobParameters p){return p.getJobId()!=CHECK_ACCESS;}
}

