package cn.piaojia.book;

import java.util.*;
import java.util.regex.*;

final class Payee {
    static final String SERVICE="(?:服务商家|服务商户|扣款商户|扣费商户|扣款商家|扣费商家|代扣商户|扣费服务|扣款服务|服务提供方)(?:名称)?";
    static final String RECIPIENT=SERVICE+"|商户简称|商家简称|收款方名称|收款单位|收款商家|商家名称|商户名称|商家全称|商户全称|收款方(?:全称)?|收款商户|交易对方|对方名称|收款人";
    static final String LABELS=RECIPIENT+"|付款人|付款方|付款给|转账给|商家|商户";
    static final String DESCRIPTION="商品(?:名称|说明|详情)?|扣[费款]内容|服务内容|服务名称|先享服务|摘要|备注";
    static final String CAPTION="(?:"+DESCRIPTION+"|付款方式|支付方式|扣款方式|收款方式|付款人|付款方)[: ]*";
    private static final Pattern FIELD=Pattern.compile("(?<!返回)(?<!进入)(?<!联系)(?<!查看)("+LABELS+")(?!式|单号|编号|号|服务|信息|详情|订单|助手|付款|支付|消费|扣款|收款|银行|账号|账户|姓名|卡号|备注|优惠|地址|电话|联系方式|二维码)[ \\t:为]*(?:\\n[ \\t]*)?([^,。;\\n\\t¥]{1,64})");
    private static final Pattern NEXT=Pattern.compile("\\s*(?:(?:"+LABELS+")[ :]|"+DESCRIPTION+"|交易金额|支付时间|交易状态|商户单号|商户订单|扣[款费]金额|付款方式|支付方式|收款方式|扣款方式|\\d+\\.\\d{2}元)");
    private static final Pattern TO=Pattern.compile("(?:向|在|给)([^,。;\\n¥]{2,48}?)(?:支付|付款|消费|转账|扣款)|(?:通过[^,;\\n]{1,16}扣款|使用[^,;\\n]{1,16}支付|已支付|已付款|支付成功|付款成功|成功支付|成功付款|扣款成功|支付了)[:\\s]*¥?\\s*\\d[\\d,.]*\\s*元?\\s*(?:给|至|付款给|支付给|向)\\s*([^,。;\\n¥]{2,48})");
    private static final Pattern OFFICIAL=Pattern.compile("^(?:微信支付(?:助手)?|支付宝(?:支付)?|付款成功|支付成功|扣款成功)[ ·:|\\-]+(.+)$");
    private static final Pattern DEBIT=Pattern.compile("(?:通过.{1,16}扣款|使用.{1,16}支付|已支付|支付成功|付款成功|已付款|已扣款|扣款成功|成功付款|成功支付|实付(?:金额)?|支付金额|付款金额)\\s*:?\\s*¥?\\s*\\d");
    private static final Pattern META=Pattern.compile(
            "^(?:花呗分期|信用卡分期|分期付款|余额宝|付款奖励|奖励金|奖励到账|再赚|领券|返现|消费图鉴|分期免息)|通知|支付|扣款|收款|元$|账户|提醒|时间|说明|交易|到账|余额|零钱|成功|失败|银行卡|微信|支付宝|退款|订单|红包|转账|账单|优惠|积分|消息|商户单号|尾号|免密|签约|储蓄卡|信用卡|\\d{7}"+
            "|^(?:你|您|感谢|请|已|本次|共计|合计|剩余|当前|对方|备注|摘要|详情|查看|完成|返回|点击|领取|打开|前往|广告|推荐|活动|商品|服务通知|服务提醒|扣费|金额|付款|按钮|图片|头像|帮助|标题|成功|确认|关注|优惠|小程序|开通|自动续费|连续包月|营销|去看看|立即|使用|通过|商家服务|商户服务|消息|系统|温馨提示|发票|手续费|安全|立减|限时|转入|转出|验证码)"+
            "|^(?:人民币|CNY|RMB|财付通|花呗|借呗|银行卡|月卡|季卡|年卡|会员|会员月卡|会员年卡|更多|图标|关闭|小窗打开|首页|钱包|服务|导航|其他|银行|支付方式|服务商|客服|收银台|二维码|详情|分享|收藏|折扣|广告|会员权益|已完成|收款码|拍照|完成|帮助|账务|交易单号|原价)$");
    final String name,reason;
    final boolean conflict,explicit;
    private Payee(String name,String reason,boolean conflict){
        this(name,reason,conflict,false);
    }
    private Payee(String name,String reason,boolean conflict,boolean explicit){
        this.name=name;this.reason=reason;this.conflict=conflict;this.explicit=explicit;
    }
    static final Payee NONE=new Payee("","没有可用的商户字段",false);
    static final Payee CONFLICT=new Payee("","商户候选冲突",true);
    private static void add(Map<String,String> names,String raw){
        String name=Trade.cleanName(raw);
        if(name.isEmpty()||name.matches("名称|全称|助手|服务|信息|详情|号.*|微信|支付宝|财付通|未知商户|未识别商户|商户待补充")||
                Trade.has(name,"^(?:"+DESCRIPTION+"|扣款金额|交易对方|订单|收款金额|先[购用享乘].{0,5}后付|按时支付)|[.…]{2,}|…|\\d{7,}|[\\r\\n¥]"))return;
        names.putIfAbsent(name.toLowerCase(Locale.ROOT).replaceAll("[\\s（）()·-]",""),name);
    }
    private static Payee result(Map<String,String> names,String source){
        if(names.isEmpty())return NONE;
        return names.size()>1?CONFLICT:new Payee(names.values().iterator().next(),source,false);
    }
    static Payee explicit(String text){return explicit(text,false);}
    static Payee debit(String text){
        Map<String,String> names=new LinkedHashMap<>();
        nearby(names,text);
        return result(names,"扣款通知中的商户");
    }
    private static Payee explicit(String text,boolean income){
        Map<String,String> names=new LinkedHashMap<>();
        Map<String,String> aliases=new LinkedHashMap<>();
        String normalized=stripDescriptions(text);
        Matcher fields=FIELD.matcher(normalized);
        while(fields.find()){
            String label=fields.group(1);
            int next=fields.end(1);
            if(("商家".equals(label)||"商户".equals(label))&&next<normalized.length()&&": \t\n为".indexOf(normalized.charAt(next))<0){
                fields.region(next,normalized.length());continue;
            }
            String value=fields.group(2);
            Matcher nextField=NEXT.matcher(value);
            int end=nextField.find()?nextField.start():value.length();
            if(end<value.length())fields.region(fields.start(2)+end,normalized.length());
            if(!income&&label.matches("付款人|付款方")||income&&label.matches("收款人|收款方.*|收款单位"))continue;
            if(end>0)add(label.endsWith("简称")?aliases:names,value.substring(0,end));
        }
        // Keep the legal payee separate from a display alias.
        if(names.size()>1)return new Payee("","多个明确商户字段不一致",true);
        if(!names.isEmpty())return new Payee(names.values().iterator().next(),
                aliases.isEmpty()?"已识别明确商户字段":"已优先采用明确收款方",false,true);
        if(!aliases.isEmpty())return result(aliases,"商户简称");
        Matcher directed=TO.matcher(normalized);
        while(directed.find())add(names,directed.group(1)!=null?directed.group(1):directed.group(2));
        return result(names,"付款对象");
    }
    static String stripDescriptions(String text){
        return text.replaceAll("(?m)^(?:"+DESCRIPTION+")[: ]*\\n(?!("+LABELS+")[: ])[^\\n]*$","\n")
                .replaceAll("(?m)(?:"+DESCRIPTION+")[: ]+[^,;。\\n]*?(?=\\s+(?:"+LABELS+"):|[,;。\\n]|$)"," ");
    }
    // Only normalize a divider *inside* a name. Do not discard a branch or change digits.
    static String branch(String value){
        return value.replaceAll("(?<=[\\p{L}\\d])\\h*[丨｜|│]\\h*(?=[\\p{L}\\d])","|");
    }
    private static void nearby(Map<String,String> names,String raw){
        String value=branch(raw.trim().replaceFirst("^[【\\[](.+)[】\\]]$","$1").trim());
        if(value.matches("[\\p{L}\\d &·()＊*•._'|\\-]{2,60}")&&!META.matcher(value).find()&&
                !Trade.has(value,"^("+DESCRIPTION+"|先享后付|先用后付|先乘后付|先选购后付款|先乘车后付款|按时支付)|^\\||\\|$|\\|\\|")&&
                !Trade.has(value,"^(?:商家|商户|收款方)?(?:头像|图标|图片|标志|头像图片|名称|信息)$"))add(names,value);
    }
    // Only use this for a short-lived payment result, never for notification/chat text.
    static Payee isolated(String value){
        if(value.length()>60||value.contains("\n")||Trade.has(value,"详情|说明|服务|广告|会员|优惠|首页|收银|账单|扫码|二维码|加载|分享|活动|奖励|积分|红包|[<>]|\\d+\\.\\d{2}"))return NONE;
        Map<String,String> names=new LinkedHashMap<>();
        nearby(names,value);
        return result(names,"支付页分次显示的名称");
    }
    static Payee notice(String text,boolean income){
        Payee labelled=explicit(text,income);
        if(labelled!=NONE)return labelled;
        String[] lines=text.split("\\n+");
        Map<String,String> names=new LinkedHashMap<>();
        boolean debit=false;
        for(int index=0;index<lines.length;index++){
            String line=lines[index].trim();
            String combined=line;
            if(index+1<lines.length&&line.matches(".*(?:支付|付款|扣款|成功|实付|金额)[: ]*¥?"))
                combined+=" "+lines[index+1].trim();
            Matcher payment=DEBIT.matcher(combined);
            if(!payment.find())continue;
            debit=true;
            int end=payment.end()>line.length()?index+1:index;
            String prefix=combined.substring(0,payment.start()).replaceFirst("^(?:微信支付|支付宝)[ :·]+","").replaceFirst("[ ,:;·|]+$","");
            nearby(names,prefix);
            if(index>0&&(index==1||!lines[index-2].trim().matches(CAPTION)))
                nearby(names,lines[index-1]);
            // An unlabelled trailing line can be an item, not a recipient. It may
            // contradict the header, but cannot supply a merchant by itself.
            if(!names.isEmpty()&&end+1<lines.length)nearby(names,lines[end+1]);
        }
        if(!debit)return NONE;
        for(String line:lines){
            Matcher title=OFFICIAL.matcher(line.trim());
            if(title.matches())nearby(names,title.group(1));
        }
        return result(names,"付款通知标题或相邻字段");
    }
    static Payee supplemental(String title,String extra,long amount,boolean bigTitle){
        if(extra==null||extra.length()>500||amount<=0)return NONE;
        String text=PaymentPage.canonical(extra);
        if(PaymentPage.unsafe(text)||Trade.has(text,"服务使用通知|扣款预告|即将扣费|待扣款|签约成功"))return NONE;
        Set<Long> totals=PaymentPage.totals(text);
        if(!totals.isEmpty()&&(totals.size()!=1||!totals.contains(amount)))return NONE;
        Payee field=explicit(text);
        if(field!=NONE)return field;
        if(!bigTitle||text.contains("\n"))return NONE;
        Matcher header=OFFICIAL.matcher(text);
        Map<String,String> names=new LinkedHashMap<>();
        if(header.matches())nearby(names,header.group(1));
        else if(title.matches("微信支付|支付宝|付款成功|支付成功|扣款成功"))nearby(names,text);
        return result(names,"展开通知标题");
    }
    // Expanded fields can be the only place an OEM publishes the actual recipient.
    // A product-only big title is never enough for an automatic debit.
    static Payee withExtras(Trade trade,String title,String expanded,String... extras){
        Payee base=trade.payee;
        if(base.conflict||base.explicit)return base;
        Payee fields=NONE,other=NONE;
        for(String extra:extras){
            Payee p=supplemental(title,extra,trade.amount,false);
            if(p.explicit||p.conflict)fields=fields.combine(p);
            else other=other.combine(p);
        }
        if(!title.equals(expanded)){
            Payee p=supplemental(title,expanded,trade.amount,!trade.backgroundDebit);
            if(p.explicit||p.conflict)fields=fields.combine(p);
            else other=other.combine(p);
        }
        return fields!=NONE?fields:base!=NONE?base:other;
    }
    Payee combine(Payee other){
        if(conflict||other.conflict)return CONFLICT;
        if(name.isEmpty())return other;
        if(other.name.isEmpty()||name.equalsIgnoreCase(other.name))return this;
        return CONFLICT;
    }
    static Payee page(String text){return page(text,false);}
    static Payee page(String text,boolean income){
        Payee labelled=explicit(text,income);
        if(labelled!=NONE)return labelled;
        String[] lines=text.replaceAll("(?:支付成功|付款成功|交易成功|已支付|已付款)[,: ]*","\n")
                .replaceAll("(?<=[\\p{L})])[, ]+(?=¥|\\d+\\.\\d\\d)","\n")
                .replaceAll("(?<=\\d)[, ]*(?=完成|返回商家|返回应用)","\n").split("[\\n\\r,;]+");
        Map<String,String> names=new LinkedHashMap<>();
        for(int index=0;index<lines.length;index++){
            String line=lines[index].trim();
            if(Trade.has(line,"¥|元|\\d+\\.\\d{2}")&&!PaymentPage.totals(line).isEmpty()&&!Trade.has(line,"原价|优惠|立减|余额|手续费|节省|抵扣")){
                nearby(names,line.replaceFirst("(?:¥\\s*\\d[\\d,.]*|\\d[\\d,.]*元|^\\d+\\.\\d{2}$)",""));
                for(int step:new int[]{-1,1}){
                    int neighbor=index+step;
                    if(neighbor<0||neighbor>=lines.length)continue;
                    if(lines[neighbor].trim().matches("¥|元|人民币|CNY|RMB|[（(][*＊•]+.{0,3}[）)]"))neighbor+=step;
                    if(neighbor>=0&&neighbor<lines.length&&(neighbor==0||!lines[neighbor-1].trim().matches(CAPTION)))
                        nearby(names,lines[neighbor]);
                }
            }
        }
        if(names.size()>1)return new Payee("","付款金额相邻名称冲突",true);
        return result(names,"支付结果页名称");
    }
}
