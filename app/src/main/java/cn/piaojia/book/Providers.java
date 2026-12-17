package cn.piaojia.book;

import android.content.Context;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import okhttp3.*;
import org.json.*;

/** Profiles and cached model names stay in the Keystore-backed vault, outside book backups. */
final class Providers {
    static final class ServiceError extends IOException {
        ServiceError(String message){super(message);}
    }
    static JSONObject parse(String serialized)throws JSONException{
        JSONObject root=serialized.isEmpty()?new JSONObject():new JSONObject(serialized);
        if(root.has("profiles"))return root;
        JSONObject profiles=new JSONObject();
        if(root.has("key")&&!root.optString("url").isEmpty()){
            Book.put(root,"id","legacy","name","原有配置","protocol","openai","brand","custom");
            profiles.put("legacy",root);
        }
        return Book.json("active",profiles.has("legacy")?"legacy":"","profiles",profiles);
    }
    static JSONObject read(Context c)throws Exception{return parse(Vault.read(c,"ai"));}
    static JSONObject active(JSONObject root)throws JSONException{
        JSONObject p=root.getJSONObject("profiles").optJSONObject(root.optString("active"));
        return p==null?new JSONObject():p;
    }
    static JSONObject describe(JSONObject p){
        return Book.json("id",p.optString("id"),"name",p.optString("name"),"brand",p.optString("brand"),
          "url",p.optString("url"),"model",p.optString("model"),"protocol",p.optString("protocol","openai"),"saved",!p.optString("key").isEmpty());
    }
    static JSONObject list(Context c)throws Exception{
        JSONObject root=read(c),profiles=root.getJSONObject("profiles");JSONArray items=new JSONArray();
        for(Iterator<String> it=profiles.keys();it.hasNext();)items.put(describe(profiles.getJSONObject(it.next())));
        return Book.json("active",root.optString("active"),"profiles",items);
    }
    static JSONObject one(Context c,String id)throws Exception{
        JSONObject p=read(c).getJSONObject("profiles").getJSONObject(id);
        return Book.put(describe(p),"models",p.optJSONArray("models")==null?new JSONArray():p.optJSONArray("models"));
    }
    static String base(String value){
        String address=value.trim().replaceAll("/+$","").replaceFirst("/(?:chat/completions|messages|models)$","");
        Network.endpoint(address);return address;
    }
    static String protocol(JSONObject in){
        String p=in.optString("protocol","openai");
        if(!p.matches("openai|anthropic|gemini"))throw new IllegalArgumentException();
        return p;
    }
    static boolean bound(JSONObject old,JSONObject in){
        return old!=null&&old.optString("id").equals(in.optString("id"))
            &&old.optString("url").equals(in.optString("url").trim())
            &&old.optString("protocol","openai").equals(protocol(in));
    }
    static JSONObject resolve(JSONObject root,JSONObject in)throws Exception{
        String id=in.optString("id"),url=in.optString("url").trim(),key=in.optString("key").trim();
        if(!id.matches("[a-zA-Z0-9_-]{1,80}"))throw new IllegalArgumentException();
        base(url);JSONObject old=root.getJSONObject("profiles").optJSONObject(id);
        if(key.isEmpty()&&bound(old,in))key=old.optString("key");
        if(key.isEmpty()||key.length()>8192||key.contains("\n")||key.contains("\r"))throw new IllegalArgumentException();
        return Book.json("id",id,"url",url,"protocol",protocol(in),"key",key);
    }
    static synchronized void change(Context c,JSONObject in)throws Exception{
        JSONObject root=read(c),ps=root.getJSONObject("profiles");String id=in.optString("id");
        switch(in.optString("action","save")){
            case "remove":
                ps.remove(id);
                if(root.optString("active").equals(id))root.put("active","");
                break;
            case "activate":
                if(!id.isEmpty()&&!ps.has(id))throw new IllegalArgumentException();
                root.put("active",id);break;
            case "save":
                JSONObject p=resolve(root,in);String name=in.optString("name").trim(),model=in.optString("model").trim();
                if(name.isEmpty()||name.length()>48||model.isEmpty()||model.length()>256||!ps.has(id)&&ps.length()>=64)throw new IllegalArgumentException();
                JSONArray raw=in.optJSONArray("models"),saved=new JSONArray();
                if(raw!=null)for(int j=0;j<raw.length()&&saved.length()<1000;j++){
                    String s=raw.optString(j,"").trim();if(!s.isEmpty()&&s.length()<=256)saved.put(s);
                }
                Book.put(p,"name",name,"brand",in.optString("brand","custom"),"model",model,"models",saved);
                ps.put(id,p);root.put("active",id);break;
            default:throw new IllegalArgumentException();
        }
        Vault.save(c,"ai",ps.length()==0?"":root.toString());
    }
    static Request.Builder request(JSONObject p,HttpUrl url)throws JSONException{
        Request.Builder req=new Request.Builder().url(url).header("Accept","application/json");
        String key=p.getString("key");
        return switch(protocol(p)){
            case "anthropic"->req.header("x-api-key",key).header("anthropic-version","2023-06-01");
            case "gemini"->req.header("x-goog-api-key",key);
            default->req.header("Authorization","Bearer "+key);
        };
    }
    static JSONObject perform(Request req)throws Exception{
        try(Response r=Network.client.newCall(req).execute()){
            if(!r.isSuccessful())throw new ServiceError(switch(r.code()){
                case 401,403->"服务拒绝了请求，请核对密钥或模型权限";
                case 404,405->"地址或接口不支持此操作，可手动填写模型 ID";
                case 429->"请求受限，请稍后重试或检查服务额度";
                default->"服务返回 HTTP "+r.code()+"，请检查地址和接口类型";
            });
            if(r.body()==null)throw new ServiceError("上游没有返回内容");
            return new JSONObject(new String(Vault.readAll(r.body().byteStream(),4*1024*1024),StandardCharsets.UTF_8));
        }
    }
    static void collect(JSONObject response,Set<String> out)throws JSONException{
        JSONArray ar=response.optJSONArray("data");
        if(ar==null)ar=response.optJSONArray("models");
        if(ar==null)ar=response.optJSONArray("list");
        if(ar==null)return;
        for(int i=0;i<ar.length()&&out.size()<2000;i++){
            Object item=ar.get(i);String id="";
            if(item instanceof JSONObject m){
                JSONArray methods=m.optJSONArray("supportedGenerationMethods");
                if(methods!=null&&!methods.toString().contains("\"generateContent\""))continue;
                id=m.optString("id",m.optString("name",m.optString("model","")));
                if(!m.has("id"))id=id.replaceFirst("^models/","");
            }else if(item instanceof String s)id=s;
            id=id.trim();
            if(!id.isEmpty()&&id.length()<=256&&!id.matches(".*[\\r\\n].*"))out.add(id);
        }
    }
    static JSONArray models(Context c,JSONObject in)throws Exception{
        JSONObject p=resolve(read(c),in);
        String root=base(p.getString("url")),protocol=protocol(p),cursor="";
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(int page=0;page<12&&out.size()<2000;page++){
            HttpUrl.Builder url=Network.endpoint(root+"/models").newBuilder();
            if(protocol.equals("gemini")){
                url.setQueryParameter("pageSize","100");
                if(!cursor.isEmpty())url.setQueryParameter("pageToken",cursor);
            }else if(protocol.equals("anthropic")){
                url.setQueryParameter("limit","100");
                if(!cursor.isEmpty())url.setQueryParameter("after_id",cursor);
            }
            JSONObject response=perform(request(p,url.build()).get().build());
            collect(response,out);
            String next=protocol.equals("gemini")?response.optString("nextPageToken"):
                    protocol.equals("anthropic")&&response.optBoolean("has_more")?response.optString("last_id"):"";
            if(next.isEmpty()||next.equals(cursor))break;
            cursor=next;
        }
        if(out.isEmpty())throw new ServiceError("没有可选模型，可手动填写模型 ID");
        return new JSONArray(out);
    }
    static String answer(JSONObject result,String protocol)throws Exception{
        if(protocol.equals("openai"))return result.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
        JSONArray parts=protocol.equals("gemini")?result.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts"):result.getJSONArray("content");
        StringBuilder out=new StringBuilder();
        for(int i=0;i<parts.length();i++){
            JSONObject block=parts.getJSONObject(i);
            if(!block.optBoolean("thought")&&block.has("text"))out.append(block.optString("text")).append('\n');
        }
        if(out.length()==0)throw new ServiceError("服务未返回可显示的文本");
        return out.toString().trim();
    }
    static JSONObject ask(Context c,JSONObject in)throws Exception{
        JSONObject p=active(read(c));String id=p.optString("id");
        if(id.isEmpty()||!id.equals(in.optString("id"))||!p.optString("url").equals(in.optString("url"))||!p.optString("model").equals(in.optString("model")))throw new ServiceError("配置已经变更，请重新核对发送内容");
        String protocol=protocol(p),base=base(p.getString("url")),model=p.getString("model"),type=in.optString("type"),text=in.getString("text");
        String instruction=switch(type){
            case "entry"->"提取一笔人民币账单。只返回 JSON 对象，无 Markdown。字段 n 为商户，amount 为元数值，kind 为 out 或 in，cat 为短分类名。缺少金额填 0，不得编造。";
            case "classify"->"依据提供的消费名称，从给定分类选一项，只返回名称，不确定返回未分类。";
            case "test"->"回答连接成功。";
            default->"请用简体中文简要总结收支和分类占比，只陈述已提供的数据。纯文本，限 200 字。";
        };
        JSONObject payload;HttpUrl url;
        if(protocol.equals("gemini")){
            url=Network.endpoint(base+"/models").newBuilder().addPathSegment(model.replaceFirst("^models/","")+":generateContent").build();
            payload=Book.json("system_instruction",Book.json("parts",new JSONArray().put(Book.json("text",instruction))),
                "contents",new JSONArray().put(Book.json("role","user","parts",new JSONArray().put(Book.json("text",text)))));
        }else{
            boolean claude=protocol.equals("anthropic");
            url=Network.endpoint(base+(claude?"/messages":"/chat/completions"));
            JSONArray messages=new JSONArray();
            if(!claude)messages.put(Book.json("role","system","content",instruction));
            messages.put(Book.json("role","user","content",text));
            payload=Book.json("model",model,"messages",messages,"stream",false);
            if(claude)Book.put(payload,"system",instruction,"max_tokens",1024);
        }
        Request req=request(p,url).post(RequestBody.create(MediaType.get("application/json; charset=utf-8"),payload.toString())).build();
        return Book.json("type",type,"text",answer(perform(req),protocol));
    }
}
