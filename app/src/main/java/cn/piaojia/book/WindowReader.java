package cn.piaojia.book;

import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.os.Build;
import androidx.annotation.RequiresApi;
import java.util.*;
import java.util.concurrent.*;

/** Android 14+ only. Explicitly enabled, window-scoped reads. No screen-wide fallback. */
@RequiresApi(34)
final class WindowReader {
    static final String BUSY="上一次识图尚未完成";
    static final String TOO_SOON="系统限制了连续识图";
    static boolean transientFailure(String reason){
        return VisualReceipt.BLANK.equals(reason)||VisualReceipt.NO_TOTAL.equals(reason)||
                VisualReceipt.NO_NAME.equals(reason)||VisualReceipt.ICON_ONLY.equals(reason)||
                VisualReceipt.DISPUTED.equals(reason)||BUSY.equals(reason)||TOO_SOON.equals(reason);
    }
    interface Reply { void accept(VisualReceipt.Result name,String reason); }
    private static final ExecutorService cpu=Executors.newSingleThreadExecutor();
    private static boolean busy;
    static void read(PageService service,int window,long amount,boolean early,Reply reply){
        if(Build.VERSION.SDK_INT<34||window<0||amount<=0&&!early||!service.permitsWindow(early)){reply.accept(null,"支付窗口暂不可用，可从截图补充");return;}
        if(busy){reply.accept(null,BUSY);return;}
        busy=true;
        try{
            service.takeScreenshotOfWindow(window,cpu,new AccessibilityService.TakeScreenshotCallback(){
                private void deliver(VisualReceipt.Result name,String reason){
                    service.getMainExecutor().execute(()->{busy=false;reply.accept(name,reason);});
                }
                @Override public void onFailure(int code){
                    deliver(null,switch(code){
                        case AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT->TOO_SOON;
                        case AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW->"支付窗口受保护，已跳过识图";
                        case AccessibilityService.ERROR_TAKE_SCREENSHOT_INVALID_WINDOW->"支付窗口已关闭";
                        case AccessibilityService.ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS->"无障碍连接失效，未取得窗口";
                        default->"系统未允许读取该支付窗口";
                    });
                }
                @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                    try{
                        if(!service.permitsWindow(early)){
                            result.getHardwareBuffer().close();deliver(null,"窗口识图已关闭");return;
                        }
                        VisualReceipt.Analysis analysis=recognize(service,result,amount,early);
                        deliver(analysis.result,analysis.issue);
                    }catch(LinkageError|OutOfMemoryError e){deliver(null,"本机识别模型加载失败或内存不足");}
                    catch(Exception e){deliver(null,"支付窗口处理失败");}
                }
            });
        }catch(RuntimeException e){busy=false;reply.accept(null,"系统未允许读取该支付窗口");}
    }
    private static VisualReceipt.Analysis recognize(PageService service,AccessibilityService.ScreenshotResult result,long amount,boolean early)throws Exception{
        int w,h;int[] pixels;
        try(HardwareBuffer buffer=result.getHardwareBuffer()){
            Bitmap src=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
            if(src==null)return new VisualReceipt.Analysis(VisualReceipt.BLANK);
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
            return VisualReceipt.analyze(lines,w,amount,early);
        }finally{Arrays.fill(pixels,0);}
    }
    private WindowReader(){}
}

