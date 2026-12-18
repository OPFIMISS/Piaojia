package cn.piaojia.book;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.graphics.*;
import android.media.ExifInterface;
import android.provider.OpenableColumns;
import android.util.Xml;
import org.json.*;
import org.xmlpull.v1.XmlPullParser;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.charset.*;

final class Reader {
    private final Context ctx;
    Reader(Context c){ctx=c;}
    InputStream open(Uri uri)throws IOException{return ctx.getContentResolver().openInputStream(uri);}
    String name(Uri uri){
        try(Cursor cur=ctx.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cur!=null&&cur.moveToNext())return cur.getString(0);
        }catch(Exception ignored){}return "";
    }
    private Matrix photoOrientation(Uri uri){
        Matrix m=new Matrix();
        try(InputStream in=open(uri)){
            int dir=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);
            switch(dir){
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:m.setScale(-1,1);break;
                case ExifInterface.ORIENTATION_ROTATE_180:m.setRotate(180);break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL:m.setScale(1,-1);break;
                case ExifInterface.ORIENTATION_TRANSPOSE:m.setRotate(90);m.postScale(-1,1);break;
                case ExifInterface.ORIENTATION_ROTATE_90:m.setRotate(90);break;
                case ExifInterface.ORIENTATION_TRANSVERSE:m.setRotate(-90);m.postScale(-1,1);break;
                case ExifInterface.ORIENTATION_ROTATE_270:m.setRotate(-90);break;
            }
        }catch(Exception ignored){}
        return m;
    }
    JSONObject photo(Uri uri,String which)throws Exception{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=open(uri)){BitmapFactory.decodeStream(in,null,o);}
        int longest=Math.max(o.outHeight,o.outWidth),max=which.equals("avatar")?640:2400;
        if(o.outWidth<1||o.outHeight<1||longest>180000)throw new IOException();
        o.inJustDecodeBounds=false;o.inSampleSize=1;
        while(longest/o.inSampleSize>=max*2||(long)o.outHeight*o.outWidth/o.inSampleSize/o.inSampleSize>8000000)o.inSampleSize*=2;
        Matrix transform=photoOrientation(uri);
        Bitmap b;try(InputStream in=open(uri)){b=BitmapFactory.decodeStream(in,null,o);}
        if(b==null)throw new IOException();
        try{
            float scale=Math.min(1f,(float)max/Math.max(b.getWidth(),b.getHeight()));
            transform.postScale(scale,scale);
            if(!transform.isIdentity()){
                Bitmap fixed=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),transform,true);
                if(b!=fixed)b.recycle();
                b=fixed;
            }
            android.util.AtomicFile image=new android.util.AtomicFile(ctx.getFileStreamPath(which+".jpg"));
            FileOutputStream out=image.startWrite();
            try{
                if(!b.compress(Bitmap.CompressFormat.JPEG,91,out))throw new IOException();
                image.finishWrite(out);
            }catch(Exception e){image.failWrite(out);throw e;}
            Bitmap tiny=Bitmap.createScaledBitmap(b,1,1,true);int color=tiny.getPixel(0,0);
            if(tiny!=b)tiny.recycle();
            float[] hsv=new float[3];Color.colorToHSV(color,hsv);hsv[1]=Math.max(.38f,hsv[1]);hsv[2]=.63f;
            return Book.json("path",which,"value",System.currentTimeMillis(),"color",String.format("#%06X",0xFFFFFF&Color.HSVToColor(hsv)));
        }finally{b.recycle();}
    }
    LocalOcr recognizer()throws Exception{
        return new LocalOcr(file->{
            try(InputStream in=ctx.getAssets().open("ocr/"+file)){
                // AssetInputStream exposes the remaining asset size, including compressed models.
                int size=in.available();
                if(size<1||size>24*1024*1024)throw new IOException("模型大小异常");
                byte[] data=new byte[size];
                new DataInputStream(in).readFully(data);
                return data;
            }
        },Book.get(ctx).cfg().optBoolean("doubleOcr",true));
    }
    JSONObject sample() throws Exception{
        long started=android.os.SystemClock.elapsedRealtime();
        int w=720,h=900;
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        int[] pixels=new int[w*h];
        try{
            Canvas canvas=new Canvas(image);canvas.drawColor(Color.WHITE);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setTextAlign(Paint.Align.CENTER);
            p.setColor(0xff202020);p.setTextSize(18);canvas.drawText("0.27",490,24,p);
            p.setTextSize(34);canvas.drawText("微信支付",360,100,p);
            p.setTextSize(42);canvas.drawText("支付成功",360,230,p);
            p.setTextSize(40);canvas.drawText("青禾咖啡",360,345,p);
            p.setTextSize(82);canvas.drawText("¥6.80",360,465,p);
            p.setTextSize(35);canvas.drawText("完成",360,808,p);
            image.getPixels(pixels,0,w,0,0,w,h);
        }finally{image.recycle();}
        try(LocalOcr engine=recognizer()){
            List<LocalOcr.Line> lines=engine.recognize(pixels,w,h);
            JSONObject doc=OcrDocument.create(lines,w,h);
            PaymentPage.Fragments flow=new PaymentPage.Fragments();
            flow.read("demo",17,"支付成功",false,1000);
            flow.read("demo",17,"青禾咖啡（**林）",false,1130);
            flow.read("demo",17,"¥6.80",false,1310);
            PaymentPage.Hint seen=flow.read("demo",17,"完成",false,1520);
            Trade notice=Trade.parse("微信","微信支付","已支付6.80元","通知",1700);
            boolean linked=seen!=null&&notice!=null&&"青禾咖啡".equals(seen.name)&&seen.matches("demo",notice.amount,notice.time,1800);
            Trade debit=Trade.parse("微信","微信支付分","青禾出行自动扣费2.00元","通知",1700);
            Trade bank=DebitNotice.bank("示例银行","您尾号0000的卡向微信支付-青禾出行支出2.00元，余额68.00元",2000);
            boolean background=debit!=null&&bank!=null&&!debit.pending&&debit.amount==200&&bank.amount==200&&
                    "青禾出行".equals(debit.name)&&debit.name.equals(bank.name);
            return doc.put("background",background).put("matched","青禾咖啡".equals(VisualReceipt.visualName(lines,w,680))).put("proof",engine.proofActive())
                    .put("linked",linked).put("elapsed",android.os.SystemClock.elapsedRealtime()-started);
        }
    }
    JSONObject image(Uri uri,LocalOcr engine)throws Exception{
        List<LocalOcr.Line> lines=new ArrayList<>();int width,height;
        try(InputStream input=open(uri)){
            BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(input,false);
            if(decoder==null)throw new IOException();
            try{
                width=decoder.getWidth();height=decoder.getHeight();
                if(width<=0||height<=0||width>24000||height>180000)throw new IOException("图片尺寸超限");
                BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;
                while(width/opt.inSampleSize>1800)opt.inSampleSize*=2;
                int scale=opt.inSampleSize,step=LocalOcr.TILE*scale,margin=LocalOcr.OVERLAP*scale;
                for(int top=0;top<height;top+=step){
                    int y=Math.max(0,top-margin),end=Math.min(height,top+step+margin);
                    Bitmap part=decoder.decodeRegion(new Rect(0,y,width,end),opt);
                    if(part==null)continue;
                    int w=part.getWidth(),h=part.getHeight();int[] pixels=new int[w*h];
                    try{part.getPixels(pixels,0,w,0,0,w,h);}finally{part.recycle();}
                    for(LocalOcr.Line l:engine.recognize(pixels,w,h)){
                        l.map(scale,y);
                        if(l.cy()>=top&&l.cy()<top+step)lines.add(l);
                    }
                }
            }finally{decoder.recycle();}
        }
        return OcrDocument.create(lines,width,height).put("proof",engine.proofActive());
    }
    // Decode only the two requested strips, on demand, while the import editor is open.
    String evidence(Uri uri,int first,int last)throws IOException{
        try(InputStream input=open(uri)){
            BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(input,false);
            if(decoder==null)throw new IOException();
            try{
                int w=decoder.getWidth(),h=decoder.getHeight(),half=Math.max(42,w/11);
                if(first<=0||last<=0||first>=h||last>=h||w>24000)return "";
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inSampleSize=1;while(w/options.inSampleSize>1080)options.inSampleSize*=2;
                int top=Math.max(0,Math.min(first,last)-half);
                Rect rect=new Rect(0,top,w,Math.min(Math.min(h,Math.max(first,last)+half),top+half*5));
                Bitmap strip=decoder.decodeRegion(rect,options);
                if(strip==null)return "";
                try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    strip.compress(Bitmap.CompressFormat.JPEG,91,out);
                    return "data:image/jpeg;base64,"+android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
                }finally{strip.recycle();}
            }finally{decoder.recycle();}
        }
    }
    JSONObject sheet(Uri uri)throws Exception{
        byte[] bytes;try(InputStream input=open(uri)){bytes=Vault.readAll(input,24*1024*1024);}
        if(bytes.length>3&&bytes[0]=='P'&&bytes[1]=='K')return Book.json("type","sheet","cells",xlsx(bytes));
        String s=new String(bytes,StandardCharsets.UTF_8);
        if(s.contains("\uFFFD"))s=new String(bytes,Charset.forName("GB18030"));
        if(!s.isEmpty()&&s.charAt(0)=='\ufeff')s=s.substring(1);
        return Book.json("type","csv","text",s);
    }
    static JSONArray xlsx(byte[] bytes)throws Exception{
        byte[] dict=null,table=null;int remaining=40*1024*1024;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
            ZipEntry e;
            while((e=zip.getNextEntry())!=null){
                String path=e.getName();
                if(path.equals("xl/sharedStrings.xml")){dict=Vault.readAll(zip,remaining);remaining-=dict.length;}
                else if(path.equals("xl/worksheets/sheet1.xml")){table=Vault.readAll(zip,remaining);remaining-=table.length;}
                if(remaining<0)throw new IOException();
            }
        }
        if(table==null)throw new IOException("请先解压官方账单");
        List<String> words=new ArrayList<>();JSONArray rows=new JSONArray();
        if(dict!=null){
            XmlPullParser xml=Xml.newPullParser();xml.setInput(new ByteArrayInputStream(dict),"UTF-8");StringBuilder word=new StringBuilder();
            for(int e=xml.next();e!=XmlPullParser.END_DOCUMENT;e=xml.next()){
                if(e==XmlPullParser.START_TAG&&"si".equals(xml.getName()))word.setLength(0);
                if(e==XmlPullParser.START_TAG&&"t".equals(xml.getName()))word.append(xml.nextText());
                if(e==XmlPullParser.END_TAG&&"si".equals(xml.getName()))words.add(word.toString());
            }
        }
        XmlPullParser x=Xml.newPullParser();x.setInput(new ByteArrayInputStream(table),"UTF-8");
        JSONArray row=null;String type=null,raw="";int col=0;
        for(int e=x.next();e!=XmlPullParser.END_DOCUMENT;e=x.next()){
            String k=x.getName();
            if(e==XmlPullParser.START_TAG){
                if("row".equals(k))row=new JSONArray();
                if("c".equals(k)){
                    type=x.getAttributeValue(null,"t");String addr=x.getAttributeValue(null,"r");raw="";col=0;
                    if(addr!=null)for(char c:addr.toCharArray()){if(c<'A'||c>'Z')break;col=26*col+c-'A'+1;}
                    col=Math.max(0,col-1);
                }
                if("t".equals(k)||"v".equals(k))raw+=x.nextText();
            }else if(e==XmlPullParser.END_TAG&&row!=null){
                if("c".equals(k)&&col<100){
                    if("s".equals(type)&&raw.matches("\\d+"))raw=words.get(Integer.parseInt(raw));
                    row.put(col,raw);
                }else if("row".equals(k)){rows.put(row);row=null;if(rows.length()>60000)throw new IOException();}
            }
        }
        return rows;
    }
}

