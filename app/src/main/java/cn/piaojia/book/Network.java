package cn.piaojia.book;

import android.content.*;
import android.util.Xml;
import okhttp3.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.xmlpull.v1.XmlPullParser;

final class Network {
    static final OkHttpClient client=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(12,TimeUnit.SECONDS).readTimeout(45,TimeUnit.SECONDS).callTimeout(70,TimeUnit.SECONDS).build();
    static HttpUrl endpoint(String address){
        HttpUrl url=HttpUrl.parse(address);
        if(url==null||!url.isHttps()||!url.username().isEmpty()||!url.password().isEmpty()||url.query()!=null||url.fragment()!=null)throw new IllegalArgumentException("请填写不含密码和查询参数的 HTTPS 地址");
        return url;
    }
    static Request.Builder dav(Context c,String name)throws Exception{
        JSONObject d=Book.obj(Vault.read(c,"dav"));String root=d.getString("url").replaceAll("/+$","")+"/";
        return new Request.Builder().url(endpoint(root+name)).header("Authorization",Credentials.basic(d.getString("user"),d.getString("password"),java.nio.charset.StandardCharsets.UTF_8));
    }
    static List<String> files(Context c)throws Exception{
        Request r=dav(c,"").header("Depth","1").method("PROPFIND",RequestBody.create(MediaType.get("application/xml"),"<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:displayname/></d:prop></d:propfind>")).build();
        List<String> list=new ArrayList<>();
        try(Response res=client.newCall(r).execute()){
            if(!res.isSuccessful())throw new IOException();
            XmlPullParser xml=Xml.newPullParser();xml.setInput(new ByteArrayInputStream(Vault.readAll(res.body().byteStream(),4*1024*1024)),"UTF-8");
            for(int ev=xml.next();ev!=XmlPullParser.END_DOCUMENT;ev=xml.next())if(ev==XmlPullParser.START_TAG&&xml.getName().equalsIgnoreCase("href")){
                String href=xml.nextText();String name=href.substring(href.lastIndexOf('/')+1);
                if(name.matches("Piaojia-auto-\\d{4}-\\d{2}-\\d{2}\\.pjb"))list.add(name);
            }
        }
        list.sort(Collections.reverseOrder());return list;
    }
    static void backup(Context c,byte[] file,int days)throws Exception{
        if(file!=null)try(Response res=client.newCall(dav(c,Backup.autoName()).put(RequestBody.create(MediaType.get("application/octet-stream"),file)).build()).execute()){if(!res.isSuccessful())throw new IOException();}
        for(String f:files(c))if(Backup.old(f,days))try(Response res=client.newCall(dav(c,f).delete().build()).execute()){if(!res.isSuccessful())throw new IOException();}
    }
    static byte[] download(Context c,String file)throws Exception{
        if(!file.matches("Piaojia-auto-\\d{4}-\\d{2}-\\d{2}\\.pjb"))throw new IOException();
        try(Response r=client.newCall(dav(c,file).build()).execute()){if(!r.isSuccessful())throw new IOException();return Vault.readAll(r.body().byteStream(),40*1024*1024);}
    }
}

