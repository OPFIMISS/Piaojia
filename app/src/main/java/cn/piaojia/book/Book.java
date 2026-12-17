package cn.piaojia.book;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

final class Book extends SQLiteOpenHelper {
    static final ExecutorService io=Executors.newSingleThreadExecutor();
    static volatile Book instance;
    static final String CHANGED="cn.piaojia.book.CHANGED";
    final Context app;
    static Book get(Context c){
        if(instance==null)synchronized(Book.class){if(instance==null)instance=new Book(c.getApplicationContext());}
        return instance;
    }
    private Book(Context c){super(c,"book.db",null,1);app=c;}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE bills (id TEXT PRIMARY KEY, t INTEGER NOT NULL, data TEXT NOT NULL)");
        db.execSQL("CREATE INDEX bytime ON bills(t)");
        db.execSQL("CREATE TABLE settings (k TEXT PRIMARY KEY, data TEXT NOT NULL)");
        db.execSQL("CREATE TABLE seen (k TEXT PRIMARY KEY,t INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to){}
    static String uuid(){return UUID.randomUUID().toString();}
    static String key(String k){return UUID.nameUUIDFromBytes(k.getBytes(StandardCharsets.UTF_8)).toString();}
    static JSONObject obj(String data){try{return new JSONObject(data);}catch(Exception e){return new JSONObject();}}
    static JSONObject put(JSONObject o,Object... args){
        try{for(int i=0;i<args.length;i+=2)o.put((String)args[i],args[i+1]);}catch(Exception e){throw new IllegalArgumentException(e);}
        return o;
    }
    static JSONObject json(Object... args){return put(new JSONObject(),args);}
    JSONObject cfg(){return queryOne("SELECT data FROM settings WHERE k=?", "prefs");}
    JSONObject getRow(String id){return queryOne("SELECT data FROM bills WHERE id=?",id);}
    private JSONObject queryOne(String sql,String key){
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{key})){if(c.moveToFirst())return obj(c.getString(0));}
        return new JSONObject();
    }
    synchronized JSONObject snapshot(boolean all){
        JSONArray list=new JSONArray();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT data FROM bills ORDER BY t DESC",null)){
            while(c.moveToNext()){JSONObject o=obj(c.getString(0));if(all||!o.optBoolean("deleted"))list.put(o);}
        }
        return json("version",1,"rows",list,"cfg",cfg());
    }
    void writeRow(JSONObject row,boolean touch) throws JSONException{
        if(row.optString("id").isEmpty()||row.optLong("t")<=0||row.optLong("amt")<0||row.optLong("amt")>99999999999999L)throw new JSONException("账单内容无效");
        if(touch)row.put("updated",System.currentTimeMillis());
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO bills VALUES(?,?,?)",new Object[]{row.getString("id"),row.getLong("t"),row.toString()});
    }
    void saveCfg(JSONObject cfg){
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO settings VALUES('prefs',?)",new Object[]{cfg.toString()});
    }
    synchronized void update(JSONObject changes,boolean replace) throws JSONException {
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            JSONArray rows=changes.optJSONArray("rows");
            if(replace){
                if(rows==null||changes.optJSONObject("cfg")==null||changes.optInt("version")!=1)throw new JSONException("无法识别备份");
                db.delete("bills",null,null);db.delete("seen",null,null);
            }
            if(rows!=null)for(int i=0;i<rows.length();i++)writeRow(rows.getJSONObject(i),!replace);
            if(changes.optJSONObject("cfg")!=null)saveCfg(changes.getJSONObject("cfg"));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(changes.has("cfg"))PageService.setEnabled(cfg().optBoolean("access",true));
        changed();
    }
    void changed(){
        app.sendBroadcast(new Intent(CHANGED).setPackage(app.getPackageName()));
        TicketWidget.refresh(app);
    }
    static boolean generic(String s){return s.matches("(微信|支付宝)(支付|收款|转账|退款|红包|互转)?|未识别|未知商户|未识别商户|待补商户");}
    static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\s（）()·-]","");}
    static boolean eqName(String a,String b){return norm(a).equals(norm(b));}
    private JSONObject rule(JSONObject cfg,Trade t){
        JSONObject r=cfg.optJSONObject("rules");
        if(r==null)return null;
        JSONObject item=r.optJSONObject(t.name);if(item!=null&&!generic(t.name)&&item.optString("kind","out").equals(t.kind))return item;
        return null;
    }
    /** Re-read and compare under the same lock as auto-enrichment and sync. */
    synchronized boolean saveMerchant(JSONObject request)throws JSONException{
        JSONObject row=getRow(request.optString("id"));
        String n=request.optString("n").trim();
        if(n.isEmpty()||generic(n)||n.length()>80||row.optBoolean("manual")||row.optBoolean("deleted")||
                !generic(row.optString("n"))||!row.optString("src").matches("通知|页面")||
                !"posted".equals(row.optString("state"))||row.optLong("t")!=request.optLong("t")||
                row.optLong("amt")!=request.optLong("amt")||!row.optString("channel").equals(request.optString("channel"))||
                !row.optString("kind").equals(request.optString("kind")))return false;
        String category=row.optString("cat");
        if(category.isEmpty()||"未分类".equals(category))category=request.optString("cat","未分类");
        writeRow(put(row,"n",n,"cat",category,"manual",true),true);
        changed();return true;
    }
    // Enrich only a specific existing debit, never insert here.
    synchronized boolean fillMerchant(String id,String channel,long cents,String name,String session){
        JSONObject prefs=cfg(),a=getRow(id);
        if(!prefs.optBoolean("access",true)||("通知".equals(a.optString("src"))&&!prefs.optBoolean("listen",true))||
           !Match.canFill(a,channel,cents,name,System.currentTimeMillis()))return false;
        long at=a.optLong("t");
        try(Cursor rows=getReadableDatabase().rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ? AND id<>?",
                 new String[]{""+(at-12000),""+(at+12000),id})){
            while(rows.moveToNext()){
                JSONObject other=obj(rows.getString(0));
                if(!other.optBoolean("deleted")&&other.optString("channel").equals(channel)&&
                   other.optString("kind").equals("out")&&other.optLong("amt")==cents&&
                   other.optString("src").matches("页面|通知")&&generic(other.optString("n")))return false;
            }
        }
        Trade t=new Trade();t.name=name;t.kind="out";t.cat=Trade.category(name,"out");
        JSONObject saved=rule(prefs,t);
        put(a,"n",name,"cat",a.optBoolean("categoryChosen")?a.optString("cat"):saved==null?t.cat:saved.optString("cat",t.cat),
            "paired",a.optBoolean("paired")||"通知".equals(a.optString("src")),"pageSession",session);
        try{writeRow(a,true);}catch(JSONException e){return false;}
        changed();Feedback.enriched(app,a,prefs);return true;
    }
    private void followMerchant(Trade t,JSONObject row){
        if(!"out".equals(t.kind)||!"posted".equals(row.optString("state"))||
           row.optBoolean("deleted")||row.optBoolean("manual")||row.optLong("amt")<=0)return;
        boolean notice="通知".equals(t.source)||"通知".equals(row.optString("src"))||row.optBoolean("paired");
        if(generic(row.optString("n")))PageService.observe(app,row.optString("id"),t.channel,row.optLong("amt"),row.optLong("t"),notice);
        else if("通知".equals(t.source))PageService.note(app,generic(t.name)?"已与支付页商户匹配":"通知已识别商户");
        else PageService.note(app,"支付页已识别商户");
    }
    synchronized void record(Trade t,String fingerprint){
        if(t==null)return;
        String id=uuid();
        JSONObject cfg=cfg();
        if(!cfg.optBoolean(t.source.equals("通知")?"listen":"access",true))return;
        long now=System.currentTimeMillis();
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        JSONObject row=null;
        try{
            String event=key(fingerprint);
            if(DatabaseUtils.longForQuery(db,"SELECT count(*) FROM seen WHERE k=?",new String[]{event})>0)return;
            db.execSQL("DELETE FROM seen WHERE t<?",new Object[]{now-86400000L*7});
            db.execSQL("INSERT INTO seen VALUES(?,?)",new Object[]{event,now});
            boolean conflict=false;
            JSONObject upgrade=null;
            try(Cursor c=db.rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ? ORDER BY t DESC",new String[]{""+(t.time-180000),""+(t.time+180000)})){
                while(c.moveToNext()){
                    JSONObject a=obj(c.getString(0));if(!a.optString("channel").equals(t.channel)||!a.optString("kind").equals(t.kind))continue;
                    boolean ref=!t.ref.isEmpty()&&t.ref.equals(a.optString("ref"));
                    if(!ref&&!t.ref.isEmpty()&&!a.optString("ref").isEmpty())continue;
                    boolean samePage=!t.pageSession.isEmpty()&&t.pageSession.equals(a.optString("pageSession"));
                    if(!ref&&!a.optString("src").matches("通知|页面"))continue;
                    boolean cross=!a.optString("src").equals(t.source);
                    boolean same=eqName(t.name,a.optString("n"));
                    long diff=Math.abs(a.optLong("t")-t.time);
                    if(!ref&&(a.optLong("amt")!=t.amount||diff>90000)) continue;
                    Match.Decision decision=samePage?Match.Decision.MERGE:Match.compare(a.optString("ref"),t.ref,cross,a.optBoolean("paired"),same,generic(t.name)||generic(a.optString("n")),a.optLong("amt")==t.amount,diff);
                    if(decision==Match.Decision.DISTINCT)continue;
                    if(decision==Match.Decision.MERGE){
                        if(!a.optBoolean("deleted")&&!a.optBoolean("manual")&&a.optString("state").equals("review")&&!t.pending){upgrade=a;break;}
                        boolean enriched=!a.optBoolean("manual")&&!a.optBoolean("deleted")&&generic(a.optString("n"))&&!generic(t.name);
                        if(enriched){
                            JSONObject remembered=rule(cfg,t);
                            put(a,"n",t.name,"cat",a.optBoolean("categoryChosen")?a.optString("cat"):remembered==null?t.cat:remembered.optString("cat",t.cat));
                        }
                        if((cross||enriched)&&!a.optBoolean("manual")&&!a.optBoolean("deleted")){
                            if(cross)a.put("paired",true);
                            if(!t.pageSession.isEmpty())a.put("pageSession",t.pageSession);
                            if(a.optString("ref").isEmpty()&&!t.ref.isEmpty())a.put("ref",t.ref);
                            if(a.optString("account").equals("未知账户")&&!t.account.isEmpty()){
                                if(t.account.contains("零钱"))a.put("account","微信");
                                else if(t.account.contains("余额"))a.put("account","支付宝");
                                else if(cfg.optJSONArray("accounts")!=null){
                                    JSONArray ac=cfg.optJSONArray("accounts");
                                    for(int k=0;k<ac.length();k++){String acc=ac.getJSONObject(k).optString("n");if(!acc.isEmpty()&&t.account.contains(acc))a.put("account",acc);}
                                }
                            }
                            writeRow(a,true);changed();
                            if(enriched){
                                PageService.note(app,"已从"+t.source+"补全商户");
                                Feedback.enriched(app,a,cfg);
                            }
                        }
                        db.setTransactionSuccessful();followMerchant(t,a);return;
                    }
                    conflict=true;
                }
            }
            if(!t.ref.isEmpty()){
                String txnKey=key(t.channel+"|"+t.kind+"|"+t.ref);
                if(upgrade==null&&DatabaseUtils.longForQuery(db,"SELECT count(*) FROM seen WHERE k=?",new String[]{txnKey})>0){db.setTransactionSuccessful();return;}
                db.execSQL("INSERT OR REPLACE INTO seen VALUES(?,?)",new Object[]{txnKey,now});
            }
            JSONObject rule=rule(cfg,t);if(rule!=null)t.cat=rule.optString("cat",t.cat);
            String account=cfg.optString(t.channel.equals("微信")?"wxAccount":"aliAccount","未知账户");
            if(t.account.contains("零钱"))account="微信";else if(t.account.contains("余额")&&!t.account.contains("余额宝"))account="支付宝";
            else if(!t.account.isEmpty()){
                account="未知账户";JSONArray ac=cfg.optJSONArray("accounts");if(ac!=null)for(int i=0;i<ac.length();i++){
                    String n=ac.getJSONObject(i).optString("n");if(!n.isEmpty()&&t.account.contains(n))account=n;
                }
            }
            if(upgrade!=null){
                id=upgrade.getString("id");
                if(generic(t.name)&&!generic(upgrade.optString("n"))){t.name=upgrade.optString("n");t.cat=upgrade.optString("cat",t.cat);}
                if(t.pageSession.isEmpty())t.pageSession=upgrade.optString("pageSession");
                if(t.ref.isEmpty())t.ref=upgrade.optString("ref");
            }
            row=json("id",id,"pageSession",t.pageSession,"paired",upgrade!=null,"t",t.time,"amt",t.amount,"currency","CNY","n",t.name,"kind",t.kind,"cat",t.cat,"channel",t.channel,"ref",t.ref,"account",account,"note",t.account.isEmpty()?"":"支付方式 · "+t.account,"src",t.source,"state",t.pending||conflict?"review":"posted","reason",conflict?"可能重复":t.pending?"核对交易信息":"");
            writeRow(row,true);db.setTransactionSuccessful();
        }catch(Exception e){row=null;}finally{db.endTransaction();}
        if(row!=null){
            followMerchant(t,row);
            changed();
            if(cfg.optBoolean("alerts",true)&&row.optString("state").equals("posted")&&t.kind.equals("out")){
                long cap=cfg.optLong("budget");JSONObject limits=cfg.optJSONObject("limits");long categoryLimit=limits==null?0:limits.optLong(t.cat);
                if(cap>0||categoryLimit>0){
                    java.time.LocalDate date=java.time.Instant.ofEpochMilli(t.time).atZone(java.time.ZoneId.systemDefault()).toLocalDate().withDayOfMonth(1);
                    long start=date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                    long end=date.plusMonths(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                    long used=0,group=0;
                    try(Cursor c=db.rawQuery("SELECT data FROM bills WHERE t>=? AND t<?",new String[]{""+start,""+end})){
                        while(c.moveToNext()){
                            JSONObject o=obj(c.getString(0));if(o.optBoolean("deleted")||"review".equals(o.optString("state")))continue;
                            long delta=switch(o.optString("kind")){case "refund"->-o.optLong("amt");case "out"->o.optLong("amt");default->0;};
                            used+=delta;if(t.cat.equals(o.optString("cat")))group+=delta;
                        }
                    }
                    if(cap>0&&used>cap||categoryLimit>0&&group>categoryLimit)put(row,"overBudget",true);
                }
            }
            Feedback.show(app,row,cfg);
        }
    }
    synchronized void undo(String id){
        JSONObject row=getRow(id);if(row.length()==0||row.optBoolean("manual"))return;
        try{writeRow(put(row,"deleted",true),true);changed();}catch(Exception ignored){}
    }
}


