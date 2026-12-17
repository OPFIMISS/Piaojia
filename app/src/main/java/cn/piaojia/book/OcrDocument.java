package cn.piaojia.book;

import org.json.*;
import java.util.*;

/** Keep column coordinates and confidence through to the bill parser. */
final class OcrDocument {
    static JSONObject create(List<LocalOcr.Line> lines,int width,int height)throws JSONException{
        lines.sort(Comparator.comparingInt(LocalOcr.Line::cy));
        JSONArray rows=new JSONArray();
        for(int i=0;i<lines.size();){
            LocalOcr.Line first=lines.get(i);int end=i+1;
            while(end<lines.size()){
                LocalOcr.Line other=lines.get(end);
                if(other.cy()-first.cy()>Math.max(4,Math.min(other.h(),first.h())*.53))break;
                end++;
            }
            List<LocalOcr.Line> group=new ArrayList<>(lines.subList(i,end));
            group.sort(Comparator.comparingInt(l->l.left));
            JSONArray parts=new JSONArray(),boxes=new JSONArray();
            int maxHeight=0;
            LocalOcr.Line last=null;
            for(LocalOcr.Line l:group){
                if(last!=null&&Math.abs(last.left-l.left)<Math.min(last.w(),l.w())*.5&&last.text.equals(l.text))continue;
                parts.put(l.text);
                boxes.put(new JSONObject().put("x",l.left).put("w",l.w()).put("h",l.h())
                  .put("p",Math.round(l.score*100)).put("min",Math.round(l.min*100)).put("disputed",l.disputed));
                maxHeight=Math.max(maxHeight,l.h());last=l;
            }
            rows.put(new JSONObject().put("y",first.cy()).put("h",maxHeight).put("parts",parts).put("boxes",boxes));
            i=end;
        }
        return new JSONObject().put("type","image").put("width",width).put("height",height).put("lines",rows);
    }
}

