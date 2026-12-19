package cn.piaojia.book;

import android.net.Uri;
import android.content.*;
import android.provider.DocumentsContract;
import android.database.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.*;

final class Backup {
    static JSONObject archive(Context c)throws Exception{
        JSONObject data=Book.get(c).snapshot(true);
        JSONObject cfg=data.getJSONObject("cfg");
        for(String k:new String[]{"pin","biometric","apiKey","davPass","backupPass","autoBackup","davEnabled","private","relock"})cfg.remove(k);
        for(String key:new String[]{"wall","avatar"})if(cfg.optLong(key)!=0){
            File f=new File(c.getFilesDir(),key+".jpg");
            if(f.exists())try(InputStream input=new FileInputStream(f)){data.put(key,Vault.enc(Vault.readAll(input,12*1024*1024)));}
        }
        data.put("saved",System.currentTimeMillis());return data;
    }
    static void restore(Context c,JSONObject archive)throws Exception{
        JSONObject prefs=archive.getJSONObject("cfg"),old=Book.get(c).cfg();
        for(String k:new String[]{"private","relock","biometric"})if(old.has(k))prefs.put(k,old.get(k));else prefs.remove(k);
        for(String k:new String[]{"autoBackup","davEnabled","apiKey","pin","davPass","backupPass"})prefs.remove(k);
        for(String key:new String[]{"wall","avatar"})if(archive.has(key)){
            byte[] bytes=Vault.dec(archive.getString(key));try(FileOutputStream out=c.openFileOutput(key+".new",0)){out.write(bytes);}
        }
        Book.get(c).update(archive,true);
        for(String key:new String[]{"wall","avatar"})if(archive.has(key))new File(c.getFilesDir(),key+".new").renameTo(new File(c.getFilesDir(),key+".jpg"));
    }
    static String q(String value){
        String safe=value.replace("\"","\"\"");if(safe.matches("(?s)^\\s*[=+@\\-].*"))safe="'"+safe;return "\""+safe+"\"";
    }
    static byte[] csv(Context c)throws Exception{
        StringBuilder text=new StringBuilder("\ufeff交易时间,交易对方,金额,收/支,分类,子分类,支付方式,账户,转入账户,备注,标签,交易单号,原币,原币金额,交易状态,实际付款方式\r\n");
        JSONArray a=Book.get(c).snapshot(false).getJSONArray("rows");
        for(int i=0;i<a.length();i++){
            JSONObject r=a.getJSONObject(i);
            String time=Instant.ofEpochMilli(r.getLong("t")).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(r.optBoolean("timeUnknown")?"yyyy-MM-dd":"yyyy-MM-dd HH:mm:ss"));
            String kind=switch(r.optString("kind")){case "in"->"收入";case "refund"->"退款";case "move"->"互转";default->"支出";};
            text.append(q(time)).append(',').append(q(r.optString("n"))).append(',').append(String.format(Locale.US,"%.2f",r.optLong("amt")/100d)).append(',').append(kind);
            for(String key:new String[]{"cat","subcat","channel","account","to","note","tags","ref","currency","orig"})text.append(',').append(q(r.optString(key)));
            text.append(',').append(r.optString("state").equals("review")?"待确认":"成功")
                    .append(',').append(q(r.optString("payMethod"))).append("\r\n");
        }
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }
    static Uri dir(Context c){
        String p=c.getSharedPreferences("local",0).getString("dir","");return p.isEmpty()?null:Uri.parse(p);
    }
    static String autoName(){return "Piaojia-auto-"+LocalDate.now()+".pjb";}
    static boolean old(String n,int days){
        if(!n.matches("Piaojia-auto-\\d{4}-\\d{2}-\\d{2}\\.pjb"))return false;
        try{return LocalDate.parse(n.substring(13,23)).isBefore(LocalDate.now().minusDays(Math.max(0,Math.min(14,days)-1)));}catch(Exception e){return false;}
    }
    static void local(Context c,byte[] data,int days)throws Exception{
        Uri tree=dir(c);if(tree==null)throw new IOException("请先选择目录");
        String parent=DocumentsContract.getTreeDocumentId(tree);ContentResolver cr=c.getContentResolver();
        Uri kids=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent),today=null;
        List<Uri> expired=new ArrayList<>();
        try(Cursor cur=cr.query(kids,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
            while(cur!=null&&cur.moveToNext()){
                String name=cur.getString(1);if(name==null)continue;
                Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));
                if(name.equals(autoName()))today=doc;
                if(old(name,days))expired.add(doc);
            }
        }
        if(data!=null){
            if(today==null)today=DocumentsContract.createDocument(cr,DocumentsContract.buildDocumentUriUsingTree(tree,parent),"application/octet-stream",autoName());
            if(today==null)throw new IOException();
            try(OutputStream out=cr.openOutputStream(today,"wt")){if(out==null)throw new IOException();out.write(data);}
        }
        for(Uri u:expired)DocumentsContract.deleteDocument(cr,u);
    }
}

