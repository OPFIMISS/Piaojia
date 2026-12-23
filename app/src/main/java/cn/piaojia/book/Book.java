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
        JSONObject renamed=null;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            JSONArray rows=changes.optJSONArray("rows");
            if(replace){
                if(rows==null||changes.optJSONObject("cfg")==null||changes.optInt("version")!=1)throw new JSONException("无法识别备份");
                db.delete("bills",null,null);db.delete("seen",null,null);
            }
            if(rows!=null)for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                if(!replace&&rows.length()==1&&row.optBoolean("manual")&&!row.optBoolean("deleted")&&
                        row.optString("src").matches("通知|页面")){
                    JSONObject old=getRow(row.optString("id"));
                    if(old.length()>0&&!old.optString("n").equals(row.optString("n"))){
                        row.remove("merchantInferred");row.put("merchantSource","手动编辑");renamed=row;
                    }
                }
                writeRow(row,!replace);
            }
            if(changes.optJSONObject("cfg")!=null)saveCfg(changes.getJSONObject("cfg"));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(replace||changes.has("cfg")&&!cfg().optBoolean("listen",true)){
            MerchantDraft.clear();ServiceNotice.clear();
        }
        if(renamed!=null){
            String id=renamed.optString("id");
            PageService.corrected(app,Collections.singleton(id));
            RecognitionLog.record(app,id,renamed.optString("channel"),"手动编辑","已修改原账商户");
        }
        if(changes.has("cfg"))PageService.setEnabled(cfg().optBoolean("access",true));
        changed();
    }
    void changed(){
        app.sendBroadcast(new Intent(CHANGED).setPackage(app.getPackageName()));
        TicketWidget.refresh(app);
    }
    static boolean generic(String s){return s.isEmpty()||s.matches("(微信|支付宝)(支付|收款|转账|退款|红包|互转)?|银行卡支付|未识别|未知商户|未识别商户|待补商户|商户待补充");}
    static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\s（）()·-]","");}
    static boolean eqName(String a,String b){return norm(a).equals(norm(b));}
    private static String merchantSource(Trade t){
        if(t==null||generic(t.name))return "";
        if(t.bankNotice)return "银行扣款通知";
        if(t.serviceMatched)return "服务通知订单匹配";
        if(t.payee!=null&&t.payee.explicit)return "明确商户字段";
        if(t.source.equals("页面"))return t.backgroundDebit?"支付页扣费字段":"支付结果页文本";
        if(t.source.equals("通知"))return t.backgroundDebit?"后台扣费通知":"支付通知文本";
        return t.source;
    }
    private JSONObject rule(JSONObject cfg,Trade t){
        JSONObject r=cfg.optJSONObject("rules");
        if(r==null)return null;
        JSONObject item=r.optJSONObject(t.name);if(item!=null&&!generic(t.name)&&item.optString("kind","out").equals(t.kind))return item;
        if(generic(t.name))return null;
        String target=norm(t.name);if(target.length()<3)return null;
        JSONObject best=null;int length=0;
        Iterator<String> keys=r.keys();
        while(keys.hasNext()){
            String key=keys.next();JSONObject candidate=r.optJSONObject(key);
            if(candidate==null||!candidate.optString("kind","out").equals(t.kind))continue;
            String needle=norm(key);if(needle.length()<3||!target.contains(needle)||needle.length()<=length)continue;
            best=candidate;length=needle.length();
        }
        return best;
    }
    private JSONObject merchantChange(JSONObject request,boolean selected){
        JSONObject row=getRow(request.optString("id"));
        String n=request.optString("n").trim();
        boolean correction=selected&&request.has("previousName")&&request.has("updated")&&!request.has("scanAt")&&
                !generic(row.optString("n"))&&row.optString("n").equals(request.optString("previousName"))&&
                "out".equals(row.optString("kind"))&&!row.optBoolean("future");
        if(n.isEmpty()||generic(n)||n.length()>80||row.optBoolean("deleted")||
                (!correction&&(row.optBoolean("manual")||!generic(row.optString("n"))))||!row.optString("src").matches("通知|页面")||
                !"posted".equals(row.optString("state"))||row.optLong("t")!=request.optLong("t")||
                row.optLong("amt")!=request.optLong("amt")||!row.optString("channel").equals(request.optString("channel"))||
                !row.optString("kind").equals(request.optString("kind"))||
                request.has("updated")&&request.optLong("updated")!=row.optLong("updated"))return null;
        if(request.has("scanAt")&&!uniqueScan(row,request))return null;
        String category=row.optString("cat");
        if(!correction&&!row.optBoolean("categoryChosen")&&(category.isEmpty()||"未分类".equals(category)))category=request.optString("cat","未分类");
        return put(row,"n",n,"cat",category,"manual",true,"merchantInferred",false,"merchantSource","手动编辑");
    }
    private static boolean scanChannelMatches(JSONObject row,JSONObject request){
        String channel=request.optString("scanChannel"),old=row.optString("channel");
        return channel.isEmpty()||old.isEmpty()||channel.equals(old)||
                row.optBoolean("bankNotice")&&"银行卡".equals(old)&&channel.matches("微信|支付宝")||
                request.optBoolean("scanBank")&&"银行卡".equals(channel)&&old.matches("微信|支付宝");
    }
    // Recheck under the same write transaction in case a second receipt arrived during OCR.
    private boolean uniqueScan(JSONObject row,JSONObject request){
        long start=request.optLong("scanAt")/60000*60000;
        if(start<=0||row.optLong("t")/60000!=start/60000||row.optBoolean("timeUnknown"))return false;
        if(!scanChannelMatches(row,request))return false;
        try(Cursor rows=getReadableDatabase().rawQuery("SELECT data FROM bills WHERE t>=? AND t<? AND id<>?",
                new String[]{Long.toString(start),Long.toString(start+60000),row.optString("id")})){
            while(rows.moveToNext()){
                JSONObject other=obj(rows.getString(0));
                if(other.optBoolean("deleted")||other.optBoolean("timeUnknown")||other.optBoolean("future"))continue;
                if(other.optLong("amt")==row.optLong("amt")&&other.optString("kind").equals(row.optString("kind"))&&
                        scanChannelMatches(other,request))return false;
            }
        }
        return true;
    }
    synchronized boolean saveMerchant(JSONObject request)throws JSONException{
        return saveMerchants(new JSONArray().put(request),true);
    }
    synchronized boolean saveMerchants(JSONArray requests)throws JSONException{
        return saveMerchants(requests,false);
    }
    /** Re-read every target under one transaction. A stale selection rolls the batch back. */
    private boolean saveMerchants(JSONArray requests,boolean selected)throws JSONException{
        if(requests.length()==0)return false;
        Set<String> ids=new HashSet<>();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            for(int i=0;i<requests.length();i++){
                JSONObject change=merchantChange(requests.getJSONObject(i),selected);
                if(change==null||!ids.add(change.getString("id")))return false;
                writeRow(change,true);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        PageService.corrected(app,ids);
        for(int i=Math.max(0,requests.length()-10);i<requests.length();i++){
            JSONObject r=requests.getJSONObject(i);
            RecognitionLog.record(app,r.optString("id"),r.optString("channel"),selected?"手动确认":"导入匹配",
                    selected&&r.has("previousName")?"已纠正原账商户":"已补充原账商户");
        }
        changed();return true;
    }
    // Only change the selected field. Keep the merchant eligible for a later match.
    synchronized boolean assignAccount(JSONObject request)throws JSONException{
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            String name=request.optString("account");
            JSONObject r=getRow(request.optString("id"));
            if(!Funding.exists(cfg(),name)||r.optBoolean("deleted")||r.optBoolean("future")||
                    !"posted".equals(r.optString("state"))||"move".equals(r.optString("kind"))||
                    !request.optString("previous").equals(r.optString("account"))||
                    r.optLong("updated")!=request.optLong("updated")||r.optLong("t")!=request.optLong("t")||
                    r.optLong("amt")!=request.optLong("amt")||!r.optString("kind").equals(request.optString("kind")))return false;
            writeRow(put(r,"account",name,"accountSource","chosen","accountChosen",true),true);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        changed();return true;
    }
    synchronized void fillSessionFunding(String session,Trade t){
        if(session.isEmpty()||t.pending||!"out".equals(t.kind)||t.account.isEmpty())return;
        String id="";
        try(Cursor rows=getReadableDatabase().rawQuery("SELECT data FROM bills WHERE t>=?",
                new String[]{Long.toString(System.currentTimeMillis()-15000)})){
            while(rows.moveToNext()){
                JSONObject r=obj(rows.getString(0));
                if(!session.equals(r.optString("pageSession")))continue;
                if(!id.isEmpty())return;
                id=r.optString("id");
            }
        }
        if(!id.isEmpty())fillFunding(id,t.channel,t.amount,t.account);
    }
    synchronized void fillFunding(String id,String channel,long cents,String method){
        JSONObject prefs=cfg(),r=getRow(id);
        if(!prefs.optBoolean("access",true)||("通知".equals(r.optString("src"))&&!prefs.optBoolean("listen",true)))return;
        long at=r.optLong("t"),age=System.currentTimeMillis()-at;
        if(age< -2000||age>15000||cents<=0||cents!=r.optLong("amt")||!channel.equals(r.optString("channel"))||
                !"out".equals(r.optString("kind"))||!"posted".equals(r.optString("state"))||
                !r.optString("src").matches("通知|页面"))return;
        Trade t=new Trade();t.channel=channel;t.account=method;
        if(!Funding.enrich(r,Funding.resolve(prefs,t)))return;
        try(Cursor rows=getReadableDatabase().rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ? AND id<>?",
                new String[]{""+(at-12000),""+(at+12000),id})){
            while(rows.moveToNext()){
                JSONObject other=obj(rows.getString(0));
                if(!other.optBoolean("deleted")&&channel.equals(other.optString("channel"))&&
                        "out".equals(other.optString("kind"))&&other.optLong("amt")==cents)return;
            }
            writeRow(r,true);changed();
        }catch(JSONException|SQLiteException ignored){}
    }
    // Enrich only a specific existing debit, never insert here.
    synchronized String fillMerchant(String id,String channel,long cents,String name,String session,boolean inferred){
        JSONObject prefs=cfg(),a=getRow(id);
        if(!prefs.optBoolean("access",true)||("通知".equals(a.optString("src"))&&!prefs.optBoolean("listen",true)))
            return "识别通道已暂停";
        long now=System.currentTimeMillis();
        if(a.length()==0||a.optBoolean("manual")||a.optBoolean("deleted"))return "原账已修改或删除";
        if(!generic(a.optString("n")))return "原账已有商户";
        if(now-a.optLong("t")>15000)return "商户识别结果已超时";
        if(!Match.canFill(a,channel,cents,name,now))return "交易信息不匹配";
        long at=a.optLong("t");
        try(Cursor rows=getReadableDatabase().rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ? AND id<>?",
                 new String[]{""+(at-12000),""+(at+12000),id})){
            while(rows.moveToNext()){
                JSONObject other=obj(rows.getString(0));
                if(!other.optBoolean("deleted")&&other.optString("channel").equals(channel)&&
                   other.optString("kind").equals("out")&&other.optLong("amt")==cents&&
                    other.optString("src").matches("页面|通知"))return "同时存在多笔同额支出";
            }
        }
        Trade t=new Trade();t.name=name;t.kind="out";t.cat=Trade.category(name,"out");
        JSONObject saved=rule(prefs,t);
        put(a,"n",name,"cat",a.optBoolean("categoryChosen")?a.optString("cat"):saved==null?t.cat:saved.optString("cat",t.cat),
            "paired",a.optBoolean("paired")||"通知".equals(a.optString("src")),"pageSession",session,"merchantInferred",inferred,
            "merchantSource",inferred?"窗口 OCR":"支付结果页文本");
        try{writeRow(a,true);}catch(JSONException|SQLiteException error){return "商户保存失败";}
        changed();Feedback.enriched(app,a,prefs);return "";
    }
    private void followMerchant(Trade t,JSONObject row){
        if(!"out".equals(t.kind)||row.optBoolean("deleted")||row.optBoolean("manual"))return;
        String id=row.optString("id");
        RecognitionLog.record(app,id,t.channel,t.source,t.serviceMatched?"服务使用通知与扣费订单号一致":
                t.noticeReason.isEmpty()?t.payee.reason:t.noticeReason);
        if(!"posted".equals(row.optString("state"))||row.optLong("amt")<=0){
            RecognitionLog.record(app,id,t.channel,"入账",row.optString("reason").equals("可能重复")?"同额交易待确认":"交易信息待确认");
            return;
        }
        boolean notice="通知".equals(t.source)||"通知".equals(row.optString("src"))||row.optBoolean("paired");
        if(t.backgroundDebit){
            boolean missing=generic(row.optString("n"));
            String reason=missing?"已记录扣款，等待同笔通知补充商户":"已从通知记录扣款和商户";
            RecognitionLog.record(app,id,t.channel,t.bankNotice?"银行短信通知":"后台扣费",reason);
            if(missing&&!t.bankNotice){
                if(!t.serviceCandidate.isEmpty()){
                    long now=System.currentTimeMillis();
                    MerchantDraft.offer(id,t.channel,row.optLong("amt"),row.optLong("t"),t.serviceCandidate,now);
                    android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
                    handler.postDelayed(()->MerchantDraft.forget(id),MerchantDraft.LIFETIME);
                    RecognitionLog.record(app,id,t.channel,"待核对","近期服务通知有商户，缺少共同订单号，需手动确认");
                }
                PageService.note(app,reason);
                PageService.awaitDebit(id,t.channel,row.optLong("amt"),row.optLong("t"));
            }else PageService.resolved(app,id,reason);
            return;
        }
        if(generic(row.optString("n")))PageService.observe(app,id,t.channel,row.optLong("amt"),row.optLong("t"),notice);
        else{
            String reason=generic(t.name)?"已匹配已有商户":t.source+"已识别商户";
            RecognitionLog.record(app,id,t.channel,"入账",reason);
            PageService.resolved(app,id,reason);
        }
    }
    private String noticeRow(SQLiteDatabase db,Trade trade,long now){
        String found="";
        for(String digest:trade.noticeKeys){
            String prefix="notice/"+digest+"/";
            try(Cursor cursor=db.rawQuery("SELECT k FROM seen WHERE k GLOB ? AND t>=?",
                    new String[]{prefix+"*",Long.toString(now-15000)})){
                while(cursor.moveToNext()){
                    String id=cursor.getString(0).substring(prefix.length());
                    if(found.equals(id)||!Match.noticeUpdate(getRow(id),trade))continue;
                    if(!found.isEmpty())return null;
                    found=id;
                }
            }
        }
        return found;
    }
    private void linkNotice(SQLiteDatabase db,Trade trade,String id,long now){
        if(trade.amount<=0||trade.supplementOnly)return;
        for(String digest:trade.noticeKeys)db.execSQL("INSERT OR REPLACE INTO seen VALUES(?,?)",
                new Object[]{"notice/"+digest+"/"+id,now});
    }
    private Match.Decision pairBank(SQLiteDatabase db,Trade t,long now)throws JSONException{
        if(!"out".equals(t.kind)||t.pending||t.supplementOnly||t.amount<=0)return Match.Decision.DISTINCT;
        JSONObject only=null;
        try(Cursor cursor=db.rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ?",
                new String[]{Long.toString(t.time-90000),Long.toString(t.time+90000)})){
            while(cursor.moveToNext()){
                JSONObject row=obj(cursor.getString(0));
                Match.Decision result=Match.bankPair(row,t);
                if(result==Match.Decision.DISTINCT)continue;
                if(only!=null||result==Match.Decision.REVIEW)return Match.Decision.REVIEW;
                only=row;
            }
        }
        if(only==null)return Match.Decision.DISTINCT;
        String id=only.getString("id");
        linkNotice(db,t,id,now);
        boolean enrich=!only.optBoolean("manual")&&generic(only.optString("n"))&&!generic(t.name);
        if(!only.optBoolean("manual")){
            if(enrich){
                JSONObject saved=rule(cfg(),t);
                put(only,"n",t.name);
                if(!only.optBoolean("categoryChosen")&&"未分类".equals(only.optString("cat")))
                    put(only,"cat",saved==null?t.cat:saved.optString("cat",t.cat));
            }
            if(!t.bankNotice&&only.optString("ref").isEmpty()&&!t.ref.isEmpty())put(only,"ref",t.ref);
            // When the SMS came first, compare the next wallet event against the wallet
            // evidence we just received. Otherwise a page followed by a notice looks like two notices.
            if(!t.bankNotice&&only.optBoolean("bankNotice")){
                put(only,"src",t.source);
                if(!t.pageSession.isEmpty())put(only,"pageSession",t.pageSession);
            }
            Funding.pairBank(cfg(),only,t);
            put(only,"bankPaired",true);
            if(enrich)put(only,"merchantSource","银行扣款通知");
            writeRow(only,true);
        }
        RecognitionLog.record(app,id,only.optString("channel"),"银行短信通知",enrich?"扣款与原账一致，已补全商户":"扣款已匹配原账，未重复入账");
        if(enrich){PageService.resolved(app,id,"扣款通知已补全商户");Feedback.enriched(app,only,cfg());}
        else if(!t.bankNotice&&generic(only.optString("n")))followMerchant(t,only);
        changed();
        return Match.Decision.MERGE;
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
            String linked=noticeRow(db,t,now);
            if(linked==null){
                RecognitionLog.record(app,id,t.channel,"通知更新","匹配到多笔原账，未合并");
                return;
            }
            if(t.supplementOnly){
                if(linked.isEmpty()){
                    RecognitionLog.record(app,id,t.channel,"通知更新","仅收到商户信息，找不到匹配的原账");
                    return;
                }
                t.amount=getRow(linked).optLong("amt");
            }
            if(linked.isEmpty()&&DatabaseUtils.longForQuery(db,"SELECT count(*) FROM seen WHERE k=?",new String[]{event})>0)return;
            db.execSQL("DELETE FROM seen WHERE t<?",new Object[]{now-86400000L*7});
            db.execSQL("INSERT OR REPLACE INTO seen VALUES(?,?)",new Object[]{event,now});
            Match.Decision bank=linked.isEmpty()?pairBank(db,t,now):Match.Decision.DISTINCT;
            if(bank==Match.Decision.MERGE){db.setTransactionSuccessful();return;}
            boolean conflict=bank==Match.Decision.REVIEW;
            JSONObject upgrade=null;
            try(Cursor c=linked.isEmpty()?
                    db.rawQuery("SELECT data FROM bills WHERE t BETWEEN ? AND ? ORDER BY t DESC",new String[]{""+(t.time-180000),""+(t.time+180000)}):
                    db.rawQuery("SELECT data FROM bills WHERE id=?",new String[]{linked})){
                while(c.moveToNext()){
                    JSONObject a=obj(c.getString(0));if(!a.optString("channel").equals(t.channel)||!a.optString("kind").equals(t.kind))continue;
                    if(linked.isEmpty()&&a.optBoolean("bankNotice")!=t.bankNotice&&!a.optBoolean("bankPaired"))continue;
                    boolean ref=!t.ref.isEmpty()&&t.ref.equals(a.optString("ref"));
                    if(!ref&&!t.ref.isEmpty()&&!a.optString("ref").isEmpty())continue;
                    boolean samePage=!t.pageSession.isEmpty()&&t.pageSession.equals(a.optString("pageSession"));
                    boolean sameNotice=!linked.isEmpty()&&linked.equals(a.optString("id"));
                    if(sameNotice&&(a.optBoolean("manual")||a.optBoolean("deleted"))){
                        RecognitionLog.record(app,linked,t.channel,"通知更新","原账已修改或删除，未覆盖");
                        db.setTransactionSuccessful();return;
                    }
                    if(!ref&&!a.optString("src").matches("通知|页面"))continue;
                    boolean cross=!a.optString("src").equals(t.source);
                    boolean same=eqName(t.name,a.optString("n"));
                    long diff=Math.abs(a.optLong("t")-t.time);
                    if(!ref&&(a.optLong("amt")!=t.amount||diff>90000)) continue;
                    Match.Decision decision=samePage||sameNotice?Match.Decision.MERGE:Match.compare(a.optString("ref"),t.ref,cross,a.optBoolean("paired"),same,generic(t.name)||generic(a.optString("n")),a.optLong("amt")==t.amount,diff);
                    if(decision==Match.Decision.DISTINCT)continue;
                    if(decision==Match.Decision.MERGE){
                        if(!a.optBoolean("deleted")&&!a.optBoolean("manual")&&a.optString("state").equals("review")&&!t.pending&&
                                !"可能重复".equals(a.optString("reason"))){upgrade=a;break;}
                        boolean refine=sameNotice&&Match.canRefine(a,t);
                        boolean enriched=!t.pending&&!a.optBoolean("manual")&&!a.optBoolean("deleted")&&(generic(a.optString("n"))||refine)&&!generic(t.name);
                        linkNotice(db,t,a.optString("id"),now);
                        Funding.Choice next=Funding.resolve(cfg,t);
                        boolean fundingChanged=!t.pending&&a.optLong("amt")==t.amount&&
                                (!t.supplementOnly||!next.method.isEmpty()||"method".equals(next.source))&&Funding.enrich(a,next);
                        if(sameNotice&&!enriched&&!fundingChanged){
                            if(!generic(t.name)&&!same)RecognitionLog.record(app,linked,t.channel,"通知更新","原账已有商户，未覆盖");
                            db.setTransactionSuccessful();return;
                        }
                        if(enriched){
                            JSONObject remembered=rule(cfg,t);
                            put(a,"n",t.name,"merchantInferred",!t.payee.explicit,"merchantSource",merchantSource(t),"cat",a.optBoolean("categoryChosen")?a.optString("cat"):remembered==null?t.cat:remembered.optString("cat",t.cat));
                        }
                        if((cross||enriched||fundingChanged)&&!a.optBoolean("manual")&&!a.optBoolean("deleted")){
                            if(cross)a.put("paired",true);
                            if(!t.pageSession.isEmpty())a.put("pageSession",t.pageSession);
                            if(a.optString("ref").isEmpty()&&!t.ref.isEmpty())a.put("ref",t.ref);
                            writeRow(a,true);changed();
                            if(enriched){
                                RecognitionLog.record(app,a.optString("id"),t.channel,sameNotice?"通知更新":t.source,
                                        refine?"已用同一通知的明确商户字段核准原账":"已补全原账");
                                Feedback.enriched(app,a,cfg);
                            }
                        }
                        db.setTransactionSuccessful();
                        if(!t.supplementOnly||enriched)followMerchant(t,a);
                        return;
                    }
                    conflict=true;
                }
            }
            if(t.supplementOnly)return;
            if(!t.ref.isEmpty()){
                String txnKey=key(t.channel+"|"+t.kind+"|"+t.ref);
                if(upgrade==null&&DatabaseUtils.longForQuery(db,"SELECT count(*) FROM seen WHERE k=?",new String[]{txnKey})>0){db.setTransactionSuccessful();return;}
                db.execSQL("INSERT OR REPLACE INTO seen VALUES(?,?)",new Object[]{txnKey,now});
            }
            JSONObject rule=rule(cfg,t);if(rule!=null)t.cat=rule.optString("cat",t.cat);
            Funding.Choice funding=Funding.resolve(cfg,t);
            if(upgrade!=null){
                id=upgrade.getString("id");
                if(upgrade.optBoolean("accountChosen")||"channel".equals(upgrade.optString("accountSource"))||
                        !Funding.UNKNOWN.equals(upgrade.optString("account",Funding.UNKNOWN))&&
                        !"default".equals(upgrade.optString("accountSource"))&&
                        "unknown".equals(funding.source))
                    funding=new Funding.Choice(upgrade.optString("account"),upgrade.optString("accountSource","method"),funding.method);
                if(generic(t.name)&&!generic(upgrade.optString("n"))){t.name=upgrade.optString("n");t.cat=upgrade.optString("cat",t.cat);}
                if(t.pageSession.isEmpty())t.pageSession=upgrade.optString("pageSession");
                if(t.ref.isEmpty())t.ref=upgrade.optString("ref");
            }
            row=json("id",id,"pageSession",t.pageSession,"paired",upgrade!=null,"t",t.time,"amt",t.amount,"currency","CNY","n",t.name,"kind",t.kind,"cat",t.cat,"channel",t.channel,"ref",t.ref,"account",funding.account,"accountSource",funding.source,"note","","src",t.source,"merchantSource",merchantSource(t),"state",t.pending||conflict?"review":"posted","reason",conflict?"可能重复":t.pending?"核对交易信息":"");
            String method=funding.method.isEmpty()&&upgrade!=null?upgrade.optString("payMethod"):funding.method;
            if(!method.isEmpty())row.put("payMethod",method);
            if(upgrade!=null&&upgrade.optBoolean("accountChosen"))row.put("accountChosen",true);
            if(t.bankNotice)row.put("bankNotice",true);
            if(t.backgroundDebit)row.put("backgroundDebit",true);
            if(!generic(t.name)&&!t.payee.explicit&&!t.bankNotice)row.put("merchantInferred",true);
            writeRow(row,true);linkNotice(db,t,id,now);db.setTransactionSuccessful();
        }catch(Exception e){
            row=null;RecognitionLog.record(app,id,t.channel,"入账","保存失败，未写入本次变更");
        }finally{db.endTransaction();}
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


