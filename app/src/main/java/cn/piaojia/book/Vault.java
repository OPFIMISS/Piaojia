package cn.piaojia.book;

import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import android.security.keystore.*;
import android.content.*;
import org.json.*;

final class Vault {
 static final SecureRandom random=new SecureRandom();
 static final byte[] SIGN={'P','J','B','K',1};
 static final String ALIAS="pj-local-v1";
 static byte[] bytes(int n){byte[] b=new byte[n];random.nextBytes(b);return b;}
 static String enc(byte[] b){return Base64.getEncoder().encodeToString(b);}
 static byte[] dec(String s){return Base64.getDecoder().decode(s);}
 static byte[] utf(String s){return s.getBytes(StandardCharsets.UTF_8);}
 static SecretKey derive(String pass,byte[] salt)throws Exception{
    PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,210000,256);
    try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}finally{spec.clearPassword();}
 }
 static synchronized SecretKey localKey()throws Exception{
    KeyStore keys=KeyStore.getInstance("AndroidKeyStore");keys.load(null);
    if(keys.containsAlias(ALIAS))return (SecretKey)keys.getKey(ALIAS,null);
    KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
    gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
    return gen.generateKey();
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("vault",Context.MODE_PRIVATE);}
 static boolean has(Context c,String key){return prefs(c).contains(key);}
 static void save(Context c,String k,String s)throws Exception{
    if(s==null||s.isEmpty()){prefs(c).edit().remove(k).commit();return;}
    Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,localKey());cipher.updateAAD(utf(k));
    if(!prefs(c).edit().putString(k,enc(cipher.getIV())+"."+enc(cipher.doFinal(utf(s)))).commit())throw new IOException();
 }
 static String read(Context c,String k)throws Exception{
    if(!has(c,k))return "";
    String[] raw=prefs(c).getString(k,"").split("\\.");
    Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.DECRYPT_MODE,localKey(),new GCMParameterSpec(128,dec(raw[0])));ci.updateAAD(utf(k));
    return new String(ci.doFinal(dec(raw[1])),StandardCharsets.UTF_8);
 }
 static void pin(Context c,String pin)throws Exception{
    if(pin.isEmpty()){save(c,"pin","");return;}
    if(!pin.matches("\\d{6,12}"))throw new IllegalArgumentException("请输入 6 到 12 位数字");
    byte[] salt=bytes(16);save(c,"pin",enc(salt)+"."+enc(derive(pin,salt).getEncoded()));
 }
 static boolean check(Context c,String pin)throws Exception{
    if(!has(c,"pin"))return true;
    String[] stored=read(c,"pin").split("\\.");
    return MessageDigest.isEqual(derive(pin,dec(stored[0])).getEncoded(),dec(stored[1]));
 }
 static byte[] seal(String pass,JSONObject data)throws Exception{
    if(pass.length()<8)throw new IllegalArgumentException("备份密码至少 8 位");
    ByteArrayOutputStream zip=new ByteArrayOutputStream();
    try(GZIPOutputStream out=new GZIPOutputStream(zip)){out.write(utf(data.toString()));}
    byte[] salt=bytes(16),iv=bytes(12);
    Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.ENCRYPT_MODE,derive(pass,salt),new GCMParameterSpec(128,iv));ci.updateAAD(SIGN);
    ByteArrayOutputStream result=new ByteArrayOutputStream();result.write(SIGN);result.write(salt);result.write(iv);result.write(ci.doFinal(zip.toByteArray()));return result.toByteArray();
 }
 static JSONObject unpack(String pass,byte[] src)throws Exception{
    if(src.length<50||!Arrays.equals(SIGN,Arrays.copyOf(src,5)))throw new IOException("文件格式不正确");
    Cipher ci=Cipher.getInstance("AES/GCM/NoPadding");ci.init(Cipher.DECRYPT_MODE,derive(pass,Arrays.copyOfRange(src,5,21)),new GCMParameterSpec(128,Arrays.copyOfRange(src,21,33)));ci.updateAAD(SIGN);
    byte[] clear=ci.doFinal(src,33,src.length-33);
    try(GZIPInputStream in=new GZIPInputStream(new ByteArrayInputStream(clear))){JSONObject o=new JSONObject(new String(readAll(in,64*1024*1024),StandardCharsets.UTF_8));if(o.optInt("version")!=1||o.optJSONObject("cfg")==null||o.optJSONArray("rows")==null)throw new IOException();return o;}
 }
 static byte[] readAll(InputStream in,int limit)throws IOException{
    if(in==null)throw new IOException();ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;
    while((n=in.read(b))!=-1){if(data.size()+n>limit)throw new IOException("文件过大");data.write(b,0,n);}return data.toByteArray();
 }
}

