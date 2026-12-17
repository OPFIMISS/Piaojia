package cn.piaojia.book;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.*;
import org.json.*;

/** Desktop runner for the shipping detection, recognition and tiling logic. No network access. */
public final class ReadFixture {
    public static void main(String[] args)throws Exception{
        Path dir=Paths.get("app/src/main/assets/ocr");
        try(LocalOcr engine=new LocalOcr(name->Files.readAllBytes(dir.resolve(name)))){
            for(String file:args){
                BufferedImage img=ImageIO.read(Paths.get(file).toFile());
                int w=img.getWidth(),h=img.getHeight(),step=LocalOcr.TILE;
                List<LocalOcr.Line> lines=new ArrayList<>();
                for(int y=0;y<h;y+=step){
                    int top=Math.max(0,y-LocalOcr.OVERLAP),bottom=Math.min(h,y+step+LocalOcr.OVERLAP);
                    int[] rgb=img.getRGB(0,top,w,bottom-top,null,0,w);
                    for(LocalOcr.Line l:engine.recognize(rgb,w,bottom-top)){
                        l.map(1,top);
                        if(l.cy()>=y&&l.cy()<y+step)lines.add(l);
                    }
                }
                for(LocalOcr.Line l:lines)System.out.printf(Locale.ROOT,"%4d %4d %3d %3d  %.2f %.2f  %s%n",l.left,l.cy(),l.w(),l.h(),l.score,l.min,l.text);
                Files.writeString(Paths.get(file+".json"),OcrDocument.create(lines,w,h).toString());
            }
        }
    }
}

