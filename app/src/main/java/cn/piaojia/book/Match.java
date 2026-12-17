package cn.piaojia.book;

/** A notification and a screen may describe a single transfer. Independent purchases remain distinct. */
final class Match {
    static boolean canFill(org.json.JSONObject row,String channel,long cents,String name,long now){
        long age=now-row.optLong("t");
        return age>=-2000&&age<=15000&&cents>0&&row.optLong("amt")==cents&&
               channel.equals(row.optString("channel"))&&"out".equals(row.optString("kind"))&&
               "posted".equals(row.optString("state"))&&row.optString("src").matches("通知|页面")&&
               !row.optBoolean("manual")&&!row.optBoolean("deleted")&&Book.generic(row.optString("n"))&&
               name!=null&&!name.trim().isEmpty()&&!Book.generic(name);
    }
    enum Decision { DISTINCT, MERGE, REVIEW }
    static Decision compare(String oldRef,String ref,boolean otherSource,boolean paired,
                            boolean sameName,boolean unknownName,boolean equalAmount,long delay){
        if(!oldRef.isEmpty()&&!ref.isEmpty())return oldRef.equals(ref)?Decision.MERGE:Decision.DISTINCT;
        if(!equalAmount||delay>90000)return Decision.DISTINCT;
        if(!otherSource||paired)return sameName&&delay<=10000?Decision.REVIEW:Decision.DISTINCT;
        if(sameName&&!unknownName&&delay<=45000||unknownName&&delay<=12000)return Decision.MERGE;
        return Decision.REVIEW;
    }
}

