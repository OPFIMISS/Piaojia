package cn.piaojia.book;

import org.json.JSONArray;
import org.json.JSONObject;
import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Route once at posting time. A bound card describes the payment, not a second ledger entry. */
final class Funding {
    static final String UNKNOWN="未知账户";
    private static final Pattern LABEL=Pattern.compile("(?:付款方式|支付方式|扣款方式|扣费方式|扣款账户|付款账户|收款账户|到账账户|退款去向|退回至|退回到)\\s*:?\\s*([^,。;\\n|]{1,40})");
    private static final Pattern INLINE=Pattern.compile("(?:已从|从|使用|通过|存入|退回|退至|由)\\s*((?:支付宝|微信)?(?:账户余额|余额宝|余额|零钱通|零钱|花呗|银行卡|储蓄卡|信用卡|借记卡)|[一-龥]{2,9}银行(?:储蓄卡|借记卡|信用卡)?)(?=\\s*(?:支付|扣款|扣费|代扣|付款|向|给|在|[(*,。\\n]|$))");
    private static final Pattern CARD=Pattern.compile("银行|信用卡|储蓄卡|借记卡|贷记卡|卡尾号|尾号\\d{3,4}|^(?:工行|农行|中行|建行|交行|招行|邮储)\\b");
    static String method(String text){
        String normalized=Normalizer.normalize(text,Normalizer.Form.NFKC);
        Matcher labels=LABEL.matcher(normalized);
        String found="";
        while(labels.find()){
            String value=labels.group(1).split("商户名称|商家名称|收款方|交易单号|订单号|支付时间|付款时间|商品说明|交易详情|查看详情|付款金额|支付金额|实际付款|支付成功|已扣款|实付|优惠|完成|[¥￥]",2)[0].trim();
            if(value.isEmpty())continue;
            value=value.replaceAll("\\d{5,}","***").replaceFirst("(?:支付|扣款|付款)$","");
            if(!found.isEmpty()&&!found.equals(value))return "多种付款方式";
            found=value;
        }
        if(!found.isEmpty())return found;
        Matcher inline=INLINE.matcher(normalized);
        return inline.find()?inline.group(1):"";
    }
    static final class Choice {
        final String account,source,method;
        Choice(String account,String source,String method){this.account=account;this.source=source;this.method=method;}
    }
    static boolean exists(JSONObject cfg,String name){
        if(name.isEmpty()||UNKNOWN.equals(name))return false;
        JSONArray accounts=cfg.optJSONArray("accounts");
        if(accounts==null)return name.matches("微信|支付宝|银行卡|现金");
        for(int i=0;i<accounts.length();i++){
            JSONObject a=accounts.optJSONObject(i);
            if(a!=null&&name.equals(a.optString("n")))return true;
        }
        return false;
    }
    private static String named(JSONObject cfg,String key){
        if(key.isEmpty())return UNKNOWN;
        JSONArray all=cfg.optJSONArray("accounts");
        if(all!=null)for(int i=0;i<all.length();i++){
            JSONObject a=all.optJSONObject(i);
            if(a!=null&&key.equals(a.optString("role"))&&!a.optString("n").isEmpty())return a.optString("n");
        }
        return exists(cfg,key)?key:UNKNOWN;
    }
    // Empty means the user explicitly chose "按付款方式". 4.0 used 未知账户 for an unset default.
    static String routedAccount(JSONObject cfg,String channel,String kind){
        if(!"out".equals(kind)&&!"refund".equals(kind))return "";
        String key="微信".equals(channel)?"wxAccount":"支付宝".equals(channel)?"aliAccount":"";
        if(key.isEmpty())return "";
        String preferred=cfg.optString(key,UNKNOWN);
        if(preferred.isEmpty())return "";
        if(exists(cfg,preferred))return preferred;
        String wallet=named(cfg,channel);
        return UNKNOWN.equals(wallet)?"":wallet;
    }
    // Only persist the category, never unfiltered notification text, account numbers or a card suffix.
    static String category(String s){
        if(Trade.has(s,"组合|多种|\\+|和银行卡|与银行卡|混合"))return "组合付款";
        if(CARD.matcher(s).find())return "银行卡";
        for(String label:new String[]{"余额宝","零钱通","花呗","零钱","余额"})if(s.contains(label))return label;
        return "";
    }
    static Choice resolve(JSONObject cfg,Trade t){
        String s=Normalizer.normalize(t.account,Normalizer.Form.NFKC).replaceAll("\\s+","");
        if(t.bankNotice)s="银行卡";
        String route=routedAccount(cfg,t.channel,t.kind),method=category(s);
        if(!route.isEmpty())return new Choice(route,"channel",method);
        if(s.isEmpty()||s.matches("微信支付|支付宝支付|支付宝|微信|自动扣费|免密支付")){
            return new Choice(UNKNOWN,"unknown","");
        }
        if("组合付款".equals(method))return new Choice(UNKNOWN,"unmapped",method);
        String name=UNKNOWN;
        if(s.contains("余额宝"))name=named(cfg,"余额宝");
        else if(s.contains("零钱通"))name=named(cfg,"零钱通");
        else if(s.contains("花呗"))name=named(cfg,"花呗");
        else if(CARD.matcher(s).find()){
            String best="";
            JSONArray all=cfg.optJSONArray("accounts");
            if(all!=null)for(int i=0;i<all.length();i++){
                JSONObject a=all.optJSONObject(i);if(a==null)continue;
                String n=a.optString("n");
                if(n.length()>best.length()&&!n.equals("银行卡")&&n.length()>=2&&s.contains(n)&&
                        (CARD.matcher(n).find()||n.matches("\\d{4}")))best=n;
            }
            name=best.isEmpty()?named(cfg,"银行卡"):best;
        }else if(s.matches("(?:微信)?零钱(?:支付)?")&&"微信".equals(t.channel))name=named(cfg,"微信");
        else if(s.matches("(?:支付宝)?(?:账户)?余额(?:支付)?")&&"支付宝".equals(t.channel))name=named(cfg,"支付宝");
        else if(!s.equals("余额")&&!s.equals("零钱")&&exists(cfg,s))name=s;
        return new Choice(name,UNKNOWN.equals(name)?"unmapped":t.bankNotice?"bank":"method",method);
    }
    // An SMS without a wallet name can arrive first. Once paired, use the wallet channel
    // regardless of delivery order. Never move an existing routed or hand-picked payment.
    static void pairBank(JSONObject cfg,JSONObject row,Trade incoming){
        if(row.optBoolean("manual")||row.optBoolean("deleted"))return;
        if("银行卡".equals(row.optString("channel"))&&!incoming.bankNotice)
            Book.put(row,"channel",incoming.channel);
        Trade bank=new Trade();
        bank.channel=row.optString("channel");bank.bankNotice=true;
        enrich(row,resolve(cfg,bank));
    }
    static boolean enrich(JSONObject row,Choice next){
        if(row.optBoolean("manual")||row.optBoolean("deleted")||"move".equals(row.optString("kind")))return false;
        String old=row.optString("account"),source=row.optString("accountSource");
        boolean described=!next.method.isEmpty()&&row.optString("payMethod").isEmpty();
        if(described)Book.put(row,"payMethod",next.method);
        if(row.optBoolean("accountChosen")||"chosen".equals(source)||"channel".equals(source)||
                "unknown".equals(next.source)||old.equals(next.account)&&source.equals(next.source))return described;
        boolean channelRoute="channel".equals(next.source);
        boolean bankFirst="bank".equals(source)&&"channel".equals(next.source)&&row.optBoolean("bankNotice");
        if(!old.isEmpty()&&!UNKNOWN.equals(old)&&!"default".equals(source)&&!bankFirst&&!channelRoute)return described;
        Book.put(row,"account",next.account,"accountSource",next.source);
        return true;
    }
    private Funding(){}
}
