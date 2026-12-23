package cn.piaojia.book;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;

/** PP-OCRv4 with optional PP-OCRv6 Small re-reading on the same crops. Shared by Android and the desktop fixture runner. */
final class LocalOcr implements AutoCloseable {
    interface Models { byte[] get(String file) throws IOException; }
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession detector, recognizer;
    private final String[] alphabet;
    private final Models models;
    private OrtSession proof;
    private String[] proofAlphabet;
    private boolean tryProof;
    static final int TILE = 2048, OVERLAP = 160;
    static final class Line {
        int left, top, right, bottom;
        String text = "";
        float score, min;
        boolean disputed;
        Line(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
        int cy(){return (top+bottom)/2;}
        int h(){return bottom-top;}
        int w(){return right-left;}
        Line map(int scale,int origin){
            left*=scale;right*=scale;top=origin+top*scale;bottom=origin+bottom*scale;
            return this;
        }
    }
    LocalOcr(Models models) throws Exception {this(models,true);}
    LocalOcr(Models models,boolean dual) throws Exception {
        this.models=models;tryProof=dual;
        alphabet=keys(models.get("keys.txt"));
        try(OrtSession.SessionOptions opt = new OrtSession.SessionOptions()){
            opt.setIntraOpNumThreads(Math.min(3,Runtime.getRuntime().availableProcessors()));
            opt.setInterOpNumThreads(1);
            opt.setMemoryPatternOptimization(false);
            opt.setCPUArenaAllocator(false);
            detector=env.createSession(models.get("det.onnx"),opt);
            try {
                recognizer=env.createSession(models.get("rec.onnx"),opt);
            } catch(Exception failure){detector.close();throw failure;}
        }
    }
    private static String[] keys(byte[] data){
        String text=new String(data,java.nio.charset.StandardCharsets.UTF_8).replace("\r","");
        return ("\n"+text+"\n ").split("\n",-1);
    }
    boolean proofActive(){return proof!=null;}
    private boolean proofReady(){
        if(proof!=null)return true;
        if(!tryProof)return false;
        tryProof=false;
        try(OrtSession.SessionOptions opt=new OrtSession.SessionOptions()){
            opt.setIntraOpNumThreads(Math.min(3,Runtime.getRuntime().availableProcessors()));
            opt.setInterOpNumThreads(1);
            opt.setMemoryPatternOptimization(false);
            opt.setCPUArenaAllocator(false);
            proofAlphabet=keys(models.get("proof.txt"));
            proof=env.createSession(models.get("proof.onnx"),opt);
            return true;
        }catch(Exception|OutOfMemoryError unavailable){return false;}
    }
    @Override public void close() throws OrtException {
        try{if(proof!=null)proof.close();}finally{try{recognizer.close();}finally{detector.close();}}
    }
    private static int aligned(double n){return Math.max(32,32*(int)Math.round(n/32));}
    private static int clip(int v,int max){return Math.max(0,Math.min(v,max));}

    /** Convert ARGB to bilinear BGR, NCHW. Preserve the original pixels for the reading pass. */
    private static void resize(int[] pixels,int stride,Line rect,int dw,int dh,int pitch,
                                FloatBuffer buf,boolean invert){
        int area=pitch*dh;
        float xs=(float)rect.w()/dw,ys=(float)rect.h()/dh;
        int[] ix=new int[dw],jx=new int[dw];float[] weight=new float[dw];
        for(int x=0;x<dw;x++){
            float fx=Math.max(rect.left,rect.left+(x+.5f)*xs-.5f);
            ix[x]=(int)fx;jx[x]=Math.min(rect.right-1,ix[x]+1);weight[x]=fx-ix[x];
        }
        for(int y=0;y<dh;y++){
            float fy=Math.max(rect.top,rect.top+(y+.5f)*ys-.5f);
            int sy=(int)fy,row=sy*stride,next=Math.min(sy+1,rect.bottom-1)*stride;
            float v=fy-sy;
            for(int x=0;x<dw;x++){
                int a=pixels[row+ix[x]],b=pixels[row+jx[x]],c=pixels[next+ix[x]],d=pixels[next+jx[x]];
                float u=weight[x];
                for(int k=0;k<3;k++){
                    int shift=k*8;
                    float top=((a>>>shift)&255)*(1-u)+((b>>>shift)&255)*u;
                    float bot=((c>>>shift)&255)*(1-u)+((d>>>shift)&255)*u;
                    float val=(top+(bot-top)*v)/127.5f-1;
                    buf.put(k*area+y*pitch+x,invert?-val:val);
                }
            }
        }
    }
    private OrtSession.Result run(OrtSession model,FloatBuffer input,int width,int height)throws OrtException{
        try(OnnxTensor t=OnnxTensor.createTensor(env,input,new long[]{1,3,height,width})){
            return model.run(Collections.singletonMap(model.getInputNames().iterator().next(),t));
        }
    }
    List<Line> recognize(int[] pixels,int width,int height)throws OrtException{
        if(width<32||height<20)return new ArrayList<>();
        double scale=Math.min(1.5,Math.min(1024.0/width,1920.0/height));
        if(width>=736)scale=Math.min(1,scale);
        else scale=Math.min(scale,736.0/width);
        int w=aligned(width*scale),h=aligned(height*scale);
        boolean dark=darkSurface(pixels,width,height);
        List<Line> boxes=detect(pixels,width,height,w,h,dark);
        List<Line> result=new ArrayList<>();
        for(Line rect:boxes){
            read(pixels,width,rect,dark);
            if(rect.score<.93f&&rect.h()>13&&rect.w()>18){
                // Re-read this same physical region. Alternatives never become additional rows.
                int dy=Math.max(2,rect.h()/10);
                Line alt=new Line(Math.max(0,rect.left-dy),Math.max(0,rect.top-dy),
                        Math.min(width,rect.right+dy),Math.min(height,rect.bottom+dy));
                read(pixels,width,alt,dark);
                if(alt.score>rect.score+.025f&&alt.text.length()>=rect.text.length()-1)rect=alt;
            }
            // Read exactly the same region with a different recognizer. A second
            // opinion may amend a line but must never manufacture a new charge.
            if(rect.w()>12&&rect.h()>9&&needsProof(rect)&&proofReady()){
                Line other=new Line(rect.left,rect.top,rect.right,rect.bottom);
                try{
                    read(pixels,width,other,dark,proof,proofAlphabet);
                    rect=combine(rect,other);
                }catch(OrtException|IllegalStateException|OutOfMemoryError unavailable){
                    try{proof.close();}catch(OrtException ignored){}
                    proof=null;proofAlphabet=null;
                }
            }
            if(!rect.text.isEmpty()&&rect.score>=.49f)result.add(rect);
        }
        result.sort(Comparator.comparingInt(Line::cy));
        return result;
    }
    static boolean needsProof(Line l){
        return l.score<.967f||l.min<.82f||l.text.matches(".*[¥￥+−\\-\\d].*")||l.h()<29;
    }
    private static String normalized(String value){
        return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFKC)
           .replaceAll("\\s+","").replace('−','-').replace('—','-');
    }
    static Line combine(Line base,Line alt){
        if(alt.text.isEmpty()||alt.score<.68f)return base;
        String a=Payee.branch(normalized(base.text)),b=Payee.branch(normalized(alt.text));
        if(a.equals(b))return base.score>=alt.score?base:alt;
        // A different reading of the redacted personal suffix alone doesn't
        // make the shop name uncertain. Leave branch names and digits intact.
        String mask="(?<=\\p{L})\\([*•·]{1,6}\\p{L}{0,3}\\)$";
        if((a.contains("*")||b.contains("*"))&&a.replaceFirst(mask,"").equals(b.replaceFirst(mask,"")))
            return base.score>=alt.score?base:alt;
        String numA=a.replaceAll("[^0-9+\\-.]",""),numB=b.replaceAll("[^0-9+\\-.]","");
        if(!numA.isEmpty()||!numB.isEmpty()){
            if(numA.equals(numB)&&a.replace("¥","").equals(b.replace("¥","")))
                return b.contains("¥")&&alt.score>=.86f?alt:base;
            if(!numA.equals(numB)){
                // Never silently change a decimal place, a digit or the direction of a transaction.
                boolean sign=b.matches(".*[+-]\\d.*")&&numB.substring(1).equals(numA);
                Line chosen=alt.score>.88f&&(sign||base.score<.76f&&alt.score>base.score+.12f)?alt:base;
                if(alt.score>=.8f||base.score<.82f)chosen.disputed=true;
                return chosen;
            }
        }
        if(alt.score>.91f&&alt.min>.64f&&alt.score>base.score+.045f&&b.length()>=a.length()-1)return alt;
        if(base.score>.84f&&alt.score>.86f&&a.length()>=2&&b.length()>=2)base.disputed=true;
        return base;
    }
    private static boolean darkSurface(int[] argb,int w,int h){
        int count=0,dark=0;
        for(int y=8;y<h;y+=29)for(int x=8;x<w;x+=29){
            int p=argb[y*w+x];count++;
            if(((p>>16)&255)+((p>>8)&255)+(p&255)<275)dark++;
        }
        return dark*2>count;
    }
    private List<Line> detect(int[] pixels,int sw,int sh,int w,int h,boolean invert)throws OrtException{
        FloatBuffer input=FloatBuffer.allocate(w*h*3);
        resize(pixels,sw,new Line(0,0,sw,sh),w,h,w,input,invert);
        try(OrtSession.Result r=run(detector,input,w,h)){
            FloatBuffer map=((OnnxTensor)r.get(0)).getFloatBuffer();
            return regions(map,w,h,(float)sw/w,(float)sh/h);
        }
    }
    // DB probability map. Screenshots are axis-aligned, so axis-aligned connected components
    // avoid the cost of a second image-processing library. Grow each core to its glyph bounds.
    private static List<Line> regions(FloatBuffer map,int w,int h,float sx,float sy){
        int size=w*h;
        byte[] mask=new byte[size];
        for(int y=0;y<h-1;y++)for(int x=0;x<w-1;x++){
            int i=y*w+x;
            if(map.get(i)>.3f)mask[i]=mask[i+1]=mask[i+w]=mask[i+w+1]=1;
        }
        int[] todo=new int[Math.min(16384,size)];
        ArrayList<Line> out=new ArrayList<>();
        for(int i=0;i<size&&out.size()<240;i++){
            if(mask[i]==0)continue;
            int left=w,right=0,top=h,bottom=0,n=1;
            todo[0]=i;mask[i]=0;float sum=0;int count=0;
            for(int j=0;j<n;j++){
                int p=todo[j],x=p%w,y=p/w;
                left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);
                float score=map.get(p);if(score>.3f){sum+=score;count++;}
                for(int yy=Math.max(0,y-1);yy<=Math.min(h-1,y+1);yy++){
                    for(int q=yy*w+Math.max(0,x-1),end=yy*w+Math.min(w-1,x+1);q<=end;q++){
                        if(mask[q]==0)continue;
                        if(n==todo.length)todo=Arrays.copyOf(todo,Math.min(n*2,size));
                        todo[n++]=q;mask[q]=0;
                    }
                }
            }
            int rw=right-left,rh=bottom-top;
            if(rh<4||rw<4||rh>h*.52||count<11||sum/count<.54f||rw*3<rh)continue;
            float grow=.8f*rw*rh/(rw+rh);
            int l=Math.round(Math.max(0,left-grow)*sx),t=Math.round(Math.max(0,top-grow)*sy);
            int r=Math.round(Math.min(w,right+grow)*sx),b=Math.round(Math.min(h,bottom+grow)*sy);
            if(b>t&&r>l)out.add(new Line(l,t,r,b));
        }
        return out;
    }
    private void read(int[] pixels,int stride,Line rect,boolean invert)throws OrtException{
        read(pixels,stride,rect,invert,recognizer,alphabet);
    }
    private void read(int[] pixels,int stride,Line rect,boolean invert,OrtSession recognizer,String[] alphabet)throws OrtException{
        int dw=clip((int)Math.ceil(48f*rect.w()/rect.h()),1280);
        int w=Math.max(160,((dw+31)/32)*32);
        FloatBuffer input=FloatBuffer.allocate(3*48*w);
        resize(pixels,stride,rect,dw,48,w,input,invert);
        try(OrtSession.Result result=run(recognizer,input,w,48)){
            OnnxTensor scores=(OnnxTensor)result.get(0);
            int classes=(int)scores.getInfo().getShape()[2];
            if(classes!=alphabet.length)throw new IllegalStateException("识别模型和字符表不匹配 "+classes+" "+alphabet.length);
            FloatBuffer values=scores.getFloatBuffer();
            StringBuilder text=new StringBuilder();
            int last=-1,num=0;float total=0,min=1;
            for(int row=0;row<values.limit();row+=classes){
                int idx=0;float best=values.get(row);
                for(int k=1;k<classes;k++){
                    float prob=values.get(row+k);
                    if(prob>best){idx=k;best=prob;}
                }
                if(idx>0&&idx!=last){text.append(alphabet[idx]);total+=best;num++;min=Math.min(min,best);}
                last=idx;
            }
            rect.text=text.toString().trim();rect.score=total/Math.max(1,num);rect.min=min;
        }
    }
}


