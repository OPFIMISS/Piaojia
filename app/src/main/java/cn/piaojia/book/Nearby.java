package cn.piaojia.book;

import android.content.*;
import android.net.nsd.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class Nearby {
    private static final String TYPE="_piaojia._tcp.";
    private final Main main;
    private final NsdManager nsd;
    private final Map<String,InetSocketAddress> peers=new ConcurrentHashMap<>();
    private final String id=Book.uuid().substring(0,6);
    private ServerSocket server;
    private volatile Socket active;
    private volatile boolean open;
    private String code;
    private NsdManager.RegistrationListener register;
    private NsdManager.DiscoveryListener discover;
    private JSONObject received;
    Nearby(Main m){main=m;nsd=m.getSystemService(NsdManager.class);}
    private void event(String type,Object... args){if(open)main.send("sync",Book.put(Book.json("type",type),args));}
    void close(){
        open=false;received=null;
        try{if(server!=null)server.close();}catch(Exception ignored){}
        try{if(active!=null)active.close();}catch(Exception ignored){}
        try{if(register!=null)nsd.unregisterService(register);}catch(Exception ignored){}
        try{if(discover!=null)nsd.stopServiceDiscovery(discover);}catch(Exception ignored){}
    }
    void start()throws Exception{
        server=new ServerSocket(0);open=true;
        code=String.format(Locale.ROOT,"%04d%04d%04d",Vault.random.nextInt(10000),Vault.random.nextInt(10000),Vault.random.nextInt(10000));
        NsdServiceInfo info=new NsdServiceInfo();info.setServiceName("PJ-"+id);info.setServiceType(TYPE);info.setPort(server.getLocalPort());
        register=new NsdManager.RegistrationListener(){
            public void onServiceRegistered(NsdServiceInfo x){}public void onRegistrationFailed(NsdServiceInfo x,int err){}
            public void onServiceUnregistered(NsdServiceInfo x){}public void onUnregistrationFailed(NsdServiceInfo x,int err){}
        };
        discover=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String s){}public void onDiscoveryStopped(String s){}public void onStartDiscoveryFailed(String s,int e){}public void onStopDiscoveryFailed(String s,int e){}
            public void onServiceLost(NsdServiceInfo x){peers.remove(x.getServiceName());event("peers","list",new JSONArray(peers.keySet()));}
            public void onServiceFound(NsdServiceInfo x){
                if(!x.getServiceName().matches("PJ-[0-9a-f]{6}")||x.getServiceName().equals("PJ-"+id))return;
                nsd.resolveService(x,new NsdManager.ResolveListener(){
                    public void onResolveFailed(NsdServiceInfo y,int e){}
                    public void onServiceResolved(NsdServiceInfo y){if(!open||y.getHost()==null||!y.getHost().isSiteLocalAddress()||y.getPort()<=0)return;peers.put(x.getServiceName(),new InetSocketAddress(y.getHost(),y.getPort()));event("peers","list",new JSONArray(peers.keySet()));}
                });
            }
        };
        nsd.registerService(info,NsdManager.PROTOCOL_DNS_SD,register);nsd.discoverServices(TYPE,NsdManager.PROTOCOL_DNS_SD,discover);
        event("ready","id","PJ-"+id,"code",code);
        new Thread(()->{
            while(open)try(Socket s=server.accept()){
                if(!open||!s.getInetAddress().isSiteLocalAddress())continue;
                transfer(s,code,false);
            }catch(Exception e){if(open)event("fail");}
        },"pj-nearby").start();
    }
    void connect(String peer,String pass)throws Exception{
        InetSocketAddress addr=peers.get(peer);if(!open||addr==null||!pass.matches("[0-9]{12}"))throw new IOException();
        try(Socket s=new Socket()){s.connect(addr,6000);transfer(s,pass,true);}
    }
    private byte[] packet(String key)throws Exception{
        JSONObject snap=Book.get(main).snapshot(true);
        return Vault.seal(key,Book.json("version",1,"rows",snap.getJSONArray("rows"),"cfg",new JSONObject(),"time",System.currentTimeMillis()));
    }
    private void sendBytes(DataOutputStream out,byte[] payload)throws Exception{out.writeInt(payload.length);out.write(payload);out.flush();}
    private JSONObject receive(DataInputStream in,String key)throws Exception{
        int size=in.readInt();if(size<50||size>20*1024*1024)throw new IOException();byte[] data=new byte[size];in.readFully(data);
        JSONObject o=Vault.unpack(key,data);if(Math.abs(System.currentTimeMillis()-o.optLong("time"))>300000)throw new IOException();return o;
    }
    private void transfer(Socket s,String pass,boolean client)throws Exception{
        active=s;s.setSoTimeout(25000);DataInputStream in=new DataInputStream(s.getInputStream());DataOutputStream out=new DataOutputStream(s.getOutputStream());
        if(client)sendBytes(out,packet(pass));
        JSONObject other=receive(in,pass);
        if(!client)sendBytes(out,packet(pass));if(!open)return;
        received=other;JSONArray rows=other.getJSONArray("rows");int changes=0,conflicts=0;
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i),local=Book.get(main).getRow(r.getString("id"));
            if(local.length()==0)changes++;else if(r.optLong("updated")!=local.optLong("updated"))conflicts++;
        }
        event("confirm","add",changes,"conflicts",conflicts);
    }
    void merge(boolean newest)throws Exception{
        if(!open||received==null)throw new IOException();
        Book book=Book.get(main);JSONArray rows=received.getJSONArray("rows"),accepted=new JSONArray();
        synchronized(book){
          for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i),local=book.getRow(r.getString("id"));
            if(local.length()==0||newest&&r.optLong("updated")>local.optLong("updated"))accepted.put(r);
          }
          android.database.sqlite.SQLiteDatabase db=book.getWritableDatabase();db.beginTransaction();
          try{for(int i=0;i<accepted.length();i++)book.writeRow(accepted.getJSONObject(i),false);db.setTransactionSuccessful();}finally{db.endTransaction();}
        }
        book.changed();main.send("done",Book.json("message","已合并 "+accepted.length()+" 笔变更"));close();
    }
}

