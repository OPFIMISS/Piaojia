package cn.piaojia.book;

import org.json.JSONObject;
import java.util.*;

/** A result without a readable amount is only a suggestion. No disk, backup or log. */
final class MerchantDraft {
    static final long LIFETIME=10*60*1000L;
    private static final Map<String,MerchantDraft> drafts=new LinkedHashMap<>();
    private final String channel,name;
    private final long cents,stamp,created;
    private MerchantDraft(String channel,long cents,long stamp,String name,long now){
        this.channel=channel;this.cents=cents;this.stamp=stamp;this.name=name;created=now;
    }
    private static void expire(long now){
        drafts.values().removeIf(d->now<d.created||now-d.created>=LIFETIME);
    }
    static synchronized void offer(String id,String channel,long cents,long stamp,String name,long now){
        expire(now);
        if(id.isEmpty()||!PaymentPage.validName(name)||now-stamp>4000||now<stamp-1500||cents<=0)return;
        if(drafts.size()>=6&&!drafts.containsKey(id))drafts.remove(drafts.keySet().iterator().next());
        drafts.put(id,new MerchantDraft(channel,cents,stamp,name,now));
    }
    static synchronized String forRow(JSONObject row,long now){
        expire(now);
        MerchantDraft d=drafts.get(row.optString("id"));
        if(d==null||row.optLong("t")!=d.stamp||d.cents!=row.optLong("amt")||!d.channel.equals(row.optString("channel"))||
                !row.optString("src").matches("通知|页面")||!"out".equals(row.optString("kind"))||
                !"posted".equals(row.optString("state"))||row.optBoolean("manual")||row.optBoolean("deleted")||
                !Book.generic(row.optString("n")))return "";
        return d.name;
    }
    static synchronized void forget(String id){drafts.remove(id);}
    static synchronized void clear(){drafts.clear();}
}
