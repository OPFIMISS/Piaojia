package cn.piaojia.book;

import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Exercise the same upper-window crop used on Android. No image or text saved. */
public final class CheckWindow {
    public static void main(String[] args)throws Exception{
        BufferedImage screen=ImageIO.read(Paths.get(args[0]).toFile());
        int left=Integer.parseInt(args[1]), width=Integer.parseInt(args[2]);
        long expected=Long.parseLong(args[3]);
        Path assets=Paths.get("app/src/main/assets/ocr");
        try(LocalOcr engine=new LocalOcr(name->Files.readAllBytes(assets.resolve(name)))){
            for(int w:new int[]{width,1080}){
                int h=Math.min(Math.round(w*1.17f),screen.getHeight()*w/width);
                BufferedImage crop=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                Graphics2D g=crop.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(screen,0,0,w,h,left,0,left+width,Math.round(h*width/(float)w),null);g.dispose();
                List<LocalOcr.Line> lines=engine.recognize(crop.getRGB(0,0,w,h,null,0,w),w,h);
                for(LocalOcr.Line l:lines)System.out.printf(Locale.ROOT,"%d %d %dx%d %.3f %.3f %s %s%n",l.left,l.cy(),l.w(),l.h(),l.score,l.min,l.disputed?"?":"",l.text);
                String name=VisualReceipt.visualName(lines,w,expected);
                VisualReceipt.Result early=VisualReceipt.read(lines,w,0,true);
                if(early==null||!early.name.equals(name)||early.amount!=expected)throw new AssertionError("Early hint mismatch");
                System.out.println("width="+w+", matched="+name+", wrong amount rejected="+VisualReceipt.visualName(lines,w,expected+1).isEmpty());
                if(args.length>4&&!args[4].equals(name))throw new AssertionError("Unexpected merchant");
            }
        }
    }
}
