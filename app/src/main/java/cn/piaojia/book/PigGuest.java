package cn.piaojia.book;

import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.JSONObject;

/** Called only by the PigHub button. No WebView navigation, cookies or ledger input. */
final class PigGuest {
    private static final String[] GUESTS={
        "萝卜猪.jpg","猪要打败期末.jpg","猪喝咖啡.png","猪糖画.jpg","猪睡觉_2.png","柠檬猪.jpg",
        "猪开心.jpg","猪烤棉花糖.png","猪发呆.jpg","珍猪奶茶_1.jpg","西瓜猪.png","猪学习.jpg",
        "猪画画.png","苹果猪.png","猪吃饭.jpg","猪克力.jpg","猪摸鱼.jpg","猪上课.png",
        "猪听音乐.jpg","猪思考(胡萝卜).jpg","猪睡觉.jpg","珍猪奶茶.jpg","猪打工.png","猪画画.jpg"
    };
    private static final OkHttpClient http=new OkHttpClient.Builder().followRedirects(false)
            .followSslRedirects(false).callTimeout(12,TimeUnit.SECONDS).build();
    static JSONObject today()throws IOException{
        LocalDate date=LocalDate.now();
        String file=GUESTS[Math.floorMod((int)date.toEpochDay(),GUESTS.length)];
        HttpUrl url=new HttpUrl.Builder().scheme("https").host("pighub.top").addPathSegment("images").addPathSegment(file).build();
        Request request=new Request.Builder().url(url).header("Accept","image/jpeg, image/png").build();
        byte[] bytes;
        try(Response response=http.newCall(request).execute()){
            ResponseBody body=response.body();
            if(!response.isSuccessful()||body==null||body.contentLength()>6*1024*1024)throw new IOException();
            bytes=Vault.readAll(body.byteStream(),6*1024*1024);
        }
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(!"image/png".equals(options.outMimeType)&&!"image/jpeg".equals(options.outMimeType)||
                options.outWidth<1||options.outHeight<1||options.outWidth>4096||options.outHeight>4096)throw new IOException();
        options.inJustDecodeBounds=false;options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>640)options.inSampleSize*=2;
        Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(image==null)throw new IOException();
        try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
            return Book.json("day",date.toString(),"name",file.replaceFirst("(?:_\\d+)?\\.[a-z]+$",""),
                    "src","data:image/png;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP));
        }finally{image.recycle();}
    }
    private PigGuest(){}
}
