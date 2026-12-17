package cn.piaojia.book;

import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.os.Build;
import androidx.annotation.RequiresApi;
import java.util.*;
import java.util.concurrent.*;

/** Android 14+ only. One explicitly enabled, window-scoped read. No screen-wide fallback. */
@RequiresApi(34)
final class WindowReader {
    static final String NO_MATCH="窗口识图未找到匹配金额和商户";
    interface Reply { void accept(VisualReceipt.Result name,String reason); }
    private static final ExecutorService cpu=Executors.newSingleThreadExecutor();
    private static boolean busy;
    static void read(PageService service,int window,long amount,boolean early,Reply reply){
        if(busy||Build.VERSION.SDK_INT<34||window<0||amount<=0&&!early||!service.permitsWindow(early)){reply.accept(null,"支付窗口暂不可用，可从截图补充");return;}
        busy=true;
        try{
            service.takeScreenshotOfWindow(window,cpu,new AccessibilityService.TakeScreenshotCallback(){
                private void deliver(VisualReceipt.Result name,String reason){
                    service.getMainExecutor().execute(()->{busy=false;reply.accept(name,reason);});
                }
                @Override public void onFailure(int code){
                    deliver(null,"系统未允许读取该支付窗口");
                }
                @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                    try{
                        if(!service.permitsWindow(early)){
                            result.getHardwareBuffer().close();deliver(null,"窗口识图已关闭");return;
                        }
                        VisualReceipt.Result name=recognize(service,result,amount,early);
                        deliver(name,name==null?NO_MATCH:"");
                    }catch(Exception|LinkageError|OutOfMemoryError e){deliver(null,"支付窗口无法识别");}
                }
            });
        }catch(RuntimeException e){busy=false;reply.accept(null,"系统未允许读取该支付窗口");}
    }
    private static VisualReceipt.Result recognize(PageService service,AccessibilityService.ScreenshotResult result,long amount,boolean early)throws Exception{
        int w,h;int[] pixels;
        try(HardwareBuffer buffer=result.getHardwareBuffer()){
            Bitmap src=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
            if(src==null)return null;
            try{
                int srcW=src.getWidth(),srcH=Math.min(src.getHeight(),Math.round(srcW*1.17f));
                w=Math.min(1152,srcW);h=Math.max(1,Math.round((float)w*srcH/srcW));
                Bitmap crop=Bitmap.createBitmap(src,0,0,srcW,srcH);
                Bitmap scaled=Bitmap.createScaledBitmap(crop,w,h,true);
                Bitmap readable=scaled.copy(Bitmap.Config.ARGB_8888,false);
                try{
                    pixels=new int[w*h];readable.getPixels(pixels,0,w,0,0,w,h);
                }finally{
                    readable.recycle();if(scaled!=crop)scaled.recycle();if(crop!=src)crop.recycle();
                }
            }finally{src.recycle();}
        }
        try(LocalOcr engine=new Reader(service).recognizer()){
            List<LocalOcr.Line> lines=engine.recognize(pixels,w,h);
            return VisualReceipt.read(lines,w,amount,early);
        }finally{Arrays.fill(pixels,0);}
    }
    private WindowReader(){}
}

