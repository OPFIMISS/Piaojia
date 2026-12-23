package cn.piaojia.book;

/** A notification and a screen may describe a single transfer. Independent purchases remain distinct. */
final class Match {
    // An update may retain either timestamp. Never compare one clock to the other.
    static String[] noticeKeys(String key,long when,long posted){
        return noticeKeys(key,when,posted,0);
    }
    static String[] noticeKeys(String key,long when,long posted,long messageTime){
        if(key==null||key.isEmpty()||posted<=0)return new String[0];
        java.util.List<String> keys=new java.util.ArrayList<>(3);
        keys.add(Book.key(key+"|posted|"+posted));
        if(when>0&&Math.abs(when-posted)<=15000)keys.add(Book.key(key+"|when|"+when));
        if(messageTime>0&&Math.abs(messageTime-posted)<=15000)keys.add(Book.key(key+"|message|"+messageTime));
        return keys.toArray(new String[0]);
    }
    static boolean noticeUpdate(org.json.JSONObject row,Trade trade){
        return trade.noticeKeys.length>0&&trade.source.equals("通知")&&
            trade.channel.equals(row.optString("channel"))&&trade.kind.equals(row.optString("kind"))&&
            (trade.supplementOnly?row.optLong("amt")>0&&(trade.amount==0||trade.amount==row.optLong("amt"))&&"posted".equals(row.optString("state")):
                trade.amount>0&&trade.amount==row.optLong("amt"))&&Math.abs(trade.time-row.optLong("t"))<=15000&&
            (trade.ref.isEmpty()||row.optString("ref").isEmpty()||trade.ref.equals(row.optString("ref")));
    }
    static boolean canRefine(org.json.JSONObject row,Trade update){
        return row.optBoolean("merchantInferred")&&!row.optBoolean("manual")&&!row.optBoolean("deleted")&&
                "posted".equals(row.optString("state"))&&"out".equals(update.kind)&&update.payee.explicit&&
                !update.pending&&noticeUpdate(row,update);
    }
    static boolean canFill(org.json.JSONObject row,String channel,long cents,String name,long now){
        long age=now-row.optLong("t");
        return age>=-2000&&age<=15000&&cents>0&&row.optLong("amt")==cents&&
               channel.equals(row.optString("channel"))&&"out".equals(row.optString("kind"))&&
               "posted".equals(row.optString("state"))&&row.optString("src").matches("通知|页面")&&
               !row.optBoolean("manual")&&!row.optBoolean("deleted")&&Book.generic(row.optString("n"))&&
               name!=null&&!name.trim().isEmpty()&&!Book.generic(name);
    }
    enum Decision { DISTINCT, MERGE, REVIEW }
    // SMS delivery and wallet notifications have independent ids and can arrive in either order.
    // Each debit can consume at most one bank alert and one wallet notification.
    static Decision bankPair(org.json.JSONObject row,Trade t){
        if(!"out".equals(t.kind)||t.pending||t.supplementOnly||t.amount<=0||
                !"out".equals(row.optString("kind"))||row.optLong("amt")!=t.amount||
                !row.optString("src").matches("通知|页面")||!"posted".equals(row.optString("state"))||
                row.optBoolean("deleted")||row.optBoolean("bankPaired")||row.optBoolean("bankNotice")==t.bankNotice)
            return Decision.DISTINCT;
        String channel=row.optString("channel"),shop=row.optString("n");
        long gap=Math.abs(t.time-row.optLong("t"));
        boolean sameChannel=channel.equals(t.channel);
        if(gap>90000||!sameChannel&&!"银行卡".equals(channel)&&!"银行卡".equals(t.channel))return Decision.DISTINCT;
        if(!row.optString("ref").isEmpty()&&!t.ref.isEmpty()&&!t.ref.equals(row.optString("ref")))return Decision.DISTINCT;
        boolean sameMerchant=!Book.generic(shop)&&!Book.generic(t.name)&&Book.eqName(shop,t.name);
        if(sameMerchant||sameChannel&&(Book.generic(shop)||Book.generic(t.name))&&gap<=30000)return Decision.MERGE;
        return Decision.REVIEW;
    }
    static Decision compare(String oldRef,String ref,boolean otherSource,boolean paired,
                            boolean sameName,boolean unknownName,boolean equalAmount,long delay){
        if(!oldRef.isEmpty()&&!ref.isEmpty())return oldRef.equals(ref)?Decision.MERGE:Decision.DISTINCT;
        if(!equalAmount||delay>90000)return Decision.DISTINCT;
        if(!otherSource||paired)return sameName&&delay<=10000?Decision.REVIEW:Decision.DISTINCT;
        if(sameName&&!unknownName&&delay<=45000||unknownName&&delay<=12000)return Decision.MERGE;
        return Decision.REVIEW;
    }
}

