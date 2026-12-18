package cn.piaojia.book;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class RecognitionLog {
    private static final int LIMIT=100;
    private static SharedPreferences prefs(Context context){
        return context.getSharedPreferences("recognition",Context.MODE_PRIVATE);
    }
    private static JSONArray events(SharedPreferences prefs){
        try{return new JSONArray(prefs.getString("events","[]"));}
        catch(JSONException invalid){return new JSONArray();}
    }
    static JSONArray append(JSONArray events,String id,String channel,String stage,String reason,long now){
        JSONObject last=events.optJSONObject(events.length()-1);
        if(last!=null&&last.optString("id").equals(id)&&last.optString("stage").equals(stage)&&
                last.optString("reason").equals(reason)&&now-last.optLong("at")<15000)return events;
        while(events.length()>=LIMIT)events.remove(0);
        return events.put(Book.json("id",id,"channel",channel,"stage",stage,"reason",reason,"at",now));
    }
    static synchronized void record(Context context,String id,String channel,String stage,String reason){
        SharedPreferences prefs=prefs(context);
        if(!prefs.getBoolean("enabled",true))return;
        JSONArray history=append(events(prefs),id,channel,stage,reason,System.currentTimeMillis());
        prefs.edit().putString("events",history.toString()).apply();
    }
    static synchronized JSONObject read(Context context,JSONObject request){
        SharedPreferences prefs=prefs(context);
        if(request.has("enabled"))prefs.edit().putBoolean("enabled",request.optBoolean("enabled")).apply();
        if(request.optBoolean("clear"))prefs.edit().remove("events").apply();
        return Book.json("enabled",prefs.getBoolean("enabled",true),"events",events(prefs));
    }
    static String report(JSONArray events,String id){
        StringBuilder text=new StringBuilder();
        Map<String,Integer> groups=new LinkedHashMap<>();
        for(int index=0;index<events.length();index++){
            JSONObject event=events.optJSONObject(index);
            if(event==null)continue;
            String row=event.optString("id");
            if(!id.isEmpty()&&!row.equals(id))continue;
            if(!groups.containsKey(row))groups.put(row,groups.size()+1);
            text.append('#').append(groups.get(row)).append(' ').append(event.optString("channel"))
                    .append(" · ").append(event.optString("stage")).append(" · ").append(event.optString("reason")).append('\n');
        }
        return text.toString().trim();
    }
    private RecognitionLog(){}
}
