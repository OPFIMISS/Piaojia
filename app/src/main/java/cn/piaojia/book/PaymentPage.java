package cn.piaojia.book;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** A partial page may supply a missing merchant. It can never initiate a charge on its own. */
final class PaymentPage {
    static final String SUCCESS="支付成功|付款成功|已支付|已付款|收款成功|转账成功|退款成功|扣款成功|转账已收款|红包已领取|已存入零钱|已收款|交易成功";
    static final String FINISH="完成|返回商家|返回商户|返回应用|返回小程序|返回商家服务";
    private static final Pattern MONEY=Pattern.compile("(?<![\\d.])(?:¥\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)|([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*元|^\\s*([0-9][0-9,]*\\.\\d{2})\\s*$)(?![\\d.])",Pattern.MULTILINE);
    private static final Pattern SPOKEN_MONEY=Pattern.compile("(?<![\\d.])(\\d{1,9})[ \\t]*元[ \\t]*(?:(\\d)[ \\t]*角(?:[ \\t]*(\\d)[ \\t]*分)?|(\\d{1,2})[ \\t]*分(?!钟|期|享|类|贝|店|组))");
    private static final Pattern HEADING=Pattern.compile("(?m)^(?:微信支付|支付宝)?(?:支付成功|付款成功|交易成功|扣款成功)(?:[ ,。!！:¥]|$)");
    static boolean heading(String text){return HEADING.matcher(text).find();}
    static String normalizeMoney(String value){
        if(!value.contains("元")||(!value.contains("角")&&!value.contains("分")))return value;
        Matcher m=SPOKEN_MONEY.matcher(value);
        StringBuffer normalized=new StringBuffer();
        while(m.find()){
            String fraction=m.group(4);
            if(fraction==null)fraction=m.group(2)+(m.group(3)==null?"0":m.group(3));
            if(fraction.length()==1)fraction="0"+fraction;
            m.appendReplacement(normalized,m.group(1)+"."+fraction+"元");
        }
        return m.appendTail(normalized).toString();
    }
    private static final Pattern HISTORY=Pattern.compile("(?m)^(?:微信支付凭证|账单详情|交易详情|账单列表|交易记录|全部账单|零钱明细|聊天信息|转账记录|查看历史记录)(?:\\s*[>›])?\\s*(?:\\n|$)");
    static String canonical(String input){
        String s=Normalizer.normalize(input,Normalizer.Form.NFKC).replace('\u00a0',' ')
                .replaceAll("[，,；;、]\\s*(?=(?:支付成功|付款成功|已支付|已付款|完成|¥|收款方|商户名称|商家名称))","\n")
                .replaceAll("(?<=[\\p{IsHan}]) +(?=[\\p{IsHan}])","")
                .replaceAll("(?<=¥)\\s*(?=\\d)","")
                .replaceAll("(?<=\\d)\\s*\\.\\s*(?=\\d)",".")
                .replaceAll("(?<=\\d)\\s+(?=元(?:\\s|$))","")
                .replaceAll("(?m)^[ \\t]+|[ \\t]+$","")
                .replaceAll("\\n{2,}","\n").trim();
        return normalizeMoney(s);
    }
    static String joinFragments(List<String> words){
        StringBuilder out=new StringBuilder();
        for(String part:words){
            String trimmed=part.trim();
            if(trimmed.isEmpty())continue;
            if(out.length()>0&&Character.isLetterOrDigit(out.charAt(out.length()-1))&&
                    out.charAt(out.length()-1)<128&&trimmed.matches("[a-zA-Z].*"))out.append(' ');
            out.append(trimmed);
        }
        return out.toString();
    }
    static boolean history(String s){
        if(Trade.has(s,"聊天信息|账单列表|交易记录|查看历史记录|搜索账单|我的账单|支付服务\\s*\\n优惠|按住说话|发送给朋友|支付分记录"))return true;
        if(Trade.has(s,"(?:交易|支付)时间\\s*[:\\n]")&&!successPanel(s))return true;
        Matcher m=HISTORY.matcher(s);
        while(m.find()){
            if(m.start()==0||!Trade.has(s.substring(0,m.start()),SUCCESS)||!Trade.has(s,FINISH))return true;
        }
        return false;
    }
    static boolean unsafe(String s){
        return s.length()>8000||history(s)||Trade.has(s,"输入密码|支付密码|验证码|动态码|等待付款|确认付款|确认支付|立即付款|立即支付|收银台|指纹验证|付款码|失败|已关闭|已取消|未成功|交易关闭|待付款|待支付|待领取|未支付|退款中|处理中|收款码|付款请求|语音通话");
    }
    static boolean resultClass(String className){
        return Trade.has(className.toLowerCase(Locale.ROOT),"(?:wallet|cashier|pay|alipay|trade|msp)[a-z0-9_.$]*(?:payresult|ordersuccess|orderinfo|resultui|paysuccess|successactivity|resultactivity|resultpage|orderresult|paysuc)");
    }
    private static final Pattern EXTRA_AMOUNT=Pattern.compile(
            "(?:余额|优惠|原价|节省|订单金额|立减|积分|返现|折扣|手续费|可用额度|奖励金?|红包抵扣|抵扣|优惠券|已省|可省|返现红包|现金奖励|可领|领取|满减|已优惠)[:\\s为共减+\\-]*$");
    static boolean auxiliaryAmount(String prefix){return EXTRA_AMOUNT.matcher(prefix).find();}
    static Set<Long> totals(String text){
        Set<Long> found=new LinkedHashSet<>();
        Matcher m=MONEY.matcher(text);
        while(m.find()){
            if(auxiliaryAmount(text.substring(Math.max(0,m.start()-16),m.start())))continue;
            long amt=Trade.cents(m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3));
            if(amt>0)found.add(amt);
        }
        return found;
    }
    static boolean matches(String text,long expected){
        Set<Long> amounts=totals(text);
        return expected>0&&amounts.size()==1&&amounts.contains(expected);
    }
    private static final Pattern CARD_METHOD=Pattern.compile("^(?:使用|通过|已从|从)(?:零钱通?|银行卡|余额宝?|花呗|信用卡|储蓄卡|[\\p{IsHan}]{2,12}银行(?:储蓄卡|信用卡|借记卡)?(?:\\(\\d{4}\\))?)(?:自动)?(?:支付|付款|扣款|扣费)$");
    static boolean cardMethod(String line){return CARD_METHOD.matcher(line).matches();}
    static boolean datedCard(String text){
        return Trade.has(text,"昨天|前天|\\d{1,2}月\\d{1,2}日|20\\d\\d[-/.年]\\d{1,2}[-/.月]\\d{1,2}|(?m)^(?:今天)?\\s*\\d{1,2}:\\d{2}");
    }
    // A background notice does not authorize a new image read. Accept only a current
    // debit receipt in the existing accessibility stream, never a historical feed.
    static String debitRecipient(String text,long expected,boolean known){
        if(text.isEmpty()||text.length()>620||datedCard(text)||unsafe(text)||
                Trade.has(text,"聊天|输入框|发送消息|服务使用通知|退款|红包|转账|收款成功|待扣|未扣|扣款前")||
                !matches(text,expected))return "";
        String[] lines=text.split("\n");
        int method=-1;
        for(int i=0;i<lines.length;i++){
            if(!cardMethod(lines[i]))continue;
            if(method>=0)return "";
            method=i;
        }
        if(method<0){
            if(!(known||successPanel(text))||!Trade.has(text,"扣款成功|扣费成功|自动扣[费款]|扣费服务|扣款服务"))return "";
            Payee merchant=Payee.explicit(text);
            return merchant.explicit&&validName(merchant.name)?merchant.name:"";
        }
        if(method+1>=lines.length||!matches(lines[method+1],expected)||
                !Trade.has(lines[method],"扣[费款]")||
                !(known||Trade.has(text,"(?m)^(?:微信支付(?:分)?|支付宝|扣款成功|扣费凭证)$")))return "";
        String detail=String.join("\n",Arrays.copyOfRange(lines,method+2,lines.length));
        Payee merchant=Payee.explicit(detail);
        return merchant.explicit&&validName(merchant.name)?merchant.name:"";
    }
    private static boolean compactResult(String text){
        // Some WeChat result screens expose a title, amount and Done, without a success label.
        return text.length()<=240&&Trade.has(text,"(?m)^(?:微信支付|支付宝支付|支付宝)$")&&
               Trade.has(text,"(?m)^(?:完成|返回商家|返回商户|返回应用|返回小程序)(?:按钮)?$")&&
               !Trade.has(text,"小窗打开|通知栏|聊天|发送消息|收款成功|已收款|退款|转账|红包|到账|付款给");
    }
    static final class Hint {
        final String pkg,name;
        final long amount,at;
        final boolean visual;
        Hint(String pkg,String name,long amount,long at){this(pkg,name,amount,at,false);}
        Hint(String pkg,String name,long amount,long at,boolean visual){
            this.pkg=pkg;this.name=name;this.amount=amount;this.at=at;this.visual=visual;
        }
        boolean matches(String target,long cents,long posted,long now){
            return pkg.equals(target)&&cents==amount&&now>=at&&now-at<=(visual?5000:4000)&&
                   posted>=at-1500&&posted<=at+4000;
        }
        // A still-running OCR job may finish after the cache lifetime. Its frame must
        // already have been tied to this live debit while it was being processed.
        boolean finishesFor(String target,long cents,long posted,long now){
            return visual&&pkg.equals(target)&&cents==amount&&posted>=at-1500&&posted<=at+4000&&
                    now>=at&&now>=posted&&now-posted<=15000;
        }
    }
    static final class Fragments {
        private int window=-1;
        private String pkg="",digits="";
        private long start,amount;
        private Payee payee=Payee.NONE,isolated=Payee.NONE,previous=Payee.NONE;
        private boolean success,done,trusted,skipValue,expectPayee;
        boolean active(){return window>=0;}
        void reset(){
            window=-1;pkg=digits="";amount=0;start=0;payee=isolated=previous=Payee.NONE;
            success=done=trusted=skipValue=expectPayee=false;
        }
        Hint read(String target,int id,String text,boolean known,long now){
            if(!pkg.equals(target)||window!=id||now-start>1800||now<start)reset();
            if(!Normalizer.isNormalized(text,Normalizer.Form.NFKC))text=canonical(text);
            if(id<0||text.length()>550||unsafe(text)||
                    Trade.has(text,"聊天|发送消息|收款成功|已收款|退款|转账|红包|到账|通知栏|小窗打开|输入框|收款码")){
                reset();return null;
            }
            boolean paid=heading(text);
            boolean finished=Trade.has(text,"(?m)^(?:"+FINISH+")(?:按钮)?$");
            if(!active()){
                if(!known&&!paid)return null;
                start=now;pkg=target;window=id;
            }
            trusted|=known;
            if(!known&&!paid&&!finished&&!success)return null;
            // Some providers issue separate events for currency, integer, dot and cents.
            // Never use a partial number, or concatenate values from unrelated controls.
            if(success&&amount==0&&(trusted||!isolated.name.isEmpty()||!payee.name.isEmpty())){
                if(text.equals("¥")){digits="¥";previous=Payee.NONE;expectPayee=skipValue=false;return null;}
                if(!digits.isEmpty()&&text.matches("[\\d.]{1,12}")){
                    String joined=digits+text;
                    if(joined.matches("¥\\d{1,9}\\.\\d{2}"))text=joined;
                    else if(joined.matches("¥\\d{1,9}(?:\\.\\d?)?")){digits=joined;return null;}
                    else{reset();return null;}
                }
                if(!text.isEmpty())digits="";
            }
            Set<Long> totals=totals(text);
            if(totals.size()>1||amount>0&&!totals.isEmpty()&&!totals.contains(amount)){
                reset();return null;
            }
            if(!totals.isEmpty())amount=totals.iterator().next();
            success|=paid;done|=finished;
            Payee part=Payee.explicit(text);
            if(part==Payee.NONE&&!totals.isEmpty()&&(paid||finished||trusted&&success))part=Payee.page(text);
            if(part==Payee.NONE&&totals.isEmpty()&&success){
                for(String value:text.split("\\n")){
                    if(value.isEmpty())continue;
                    // A separate masked suffix confirms only the immediately preceding
                    // candidate. It can never act as a name on its own.
                    boolean suffix=value.matches("\\(\\s*[*•]{1,6}\\s*\\p{L}{0,3}\\s*\\)");
                    Payee current=skipValue||suffix?Payee.NONE:Payee.isolated(value);
                    if(suffix)isolated=isolated.combine(previous);
                    else if(expectPayee)payee=payee.combine(current);
                    else if(trusted||maskedName(value))isolated=isolated.combine(current);
                    previous=current;
                    expectPayee=!skipValue&&value.matches("(?:"+Payee.RECIPIENT+"):?");
                    skipValue=value.matches(Payee.CAPTION+"|(?:优惠|商户单号|交易单号):?");
                }
            }else if(!text.isEmpty()){
                previous=Payee.NONE;expectPayee=skipValue=false;
            }
            payee=payee.combine(part);
            Payee selected=payee==Payee.NONE?isolated:payee;
            if(!success||!done||amount<=0||!validName(selected.name))return null;
            Hint result=new Hint(pkg,selected.name,amount,now);
            reset();return result;
        }
    }
    private static boolean maskedName(String value){
        return value.matches(".{2,48}\\(\\s*[*•]{1,6}\\s*\\p{L}{0,3}\\s*\\)");
    }
    static Payee suggestion(String text){
        if(unsafe(text)||!successPanel(text)||!totals(text).isEmpty()||Trade.has(text,"商品|备注|摘要|扣费内容|付款人|付款方(?!式)"))return Payee.NONE;
        Payee candidate=Payee.explicit(text);
        for(String line:text.split("\\n"))if(maskedName(line))candidate=candidate.combine(Payee.isolated(line));
        return candidate.conflict||validName(candidate.name)?candidate:Payee.NONE;
    }
    static Hint beforeNotice(String pkg,String text,boolean knownResult,long at){
        if(unsafe(text)||Trade.has(text,"聊天|小窗打开|通知栏|发送消息|收款成功|已收款|退款|红包|转账|输入框"))return null;
        boolean done=Trade.has(text,FINISH);
        if(!done&&!(knownResult&&heading(text)&&text.length()<=240))return null;
        if(!knownResult&&!compactResult(text)&&!successPanel(text))return null;
        Set<Long> amounts=totals(text);
        if(amounts.size()!=1)return null;
        long amount=amounts.iterator().next();
        String name=counterparty(text,amount,knownResult);
        return name.isEmpty()?null:new Hint(pkg,name,amount,at);
    }
    static boolean successPanel(String text){
        return text.length()<=460&&Trade.has(text,"(?m)^(?:微信支付|支付宝)?(?:支付成功|付款成功|扣款成功|交易成功)(?:[，,。!！ ]|$)")&&
               Trade.has(text,"(?m)^(?:完成|返回商户|返回商家|返回应用|返回小程序)(?:按钮)?$")&&
               !Trade.has(text,"聊天|发送消息|语音|朋友|收款成功|已收款|退款|转账|红包|到账|通知栏|小窗打开|复制链接|输入框|发送给");
    }
    // On some custom-drawn pages the amount and title aren't exposed until
    // after the animation. The exact success/finish pair is independently
    // checked in the window image before a hint can survive.
    static boolean bareResult(String text,int width,int height,int titleX,int titleY,int doneX,int doneY){
        String controls=text.replaceAll("(?m)^(?:(?:商户|商家|收款方)?(?:头像|图标)|支付成功图标|图片|Logo|logo)\\n","");
        return width>0&&height>width&&titleY>0&&titleY<height*.29&&doneY>height*.56&&doneY<height&&
                Math.abs(titleX-width/2)<width*.18&&Math.abs(doneX-width/2)<width*.20&&
                controls.matches("(?:(?:微信支付|支付宝)\\n)?(?:微信支付|支付宝)?(?:支付成功|付款成功|扣款成功|交易成功)[!！。]?\\n(?:"+FINISH+")(?:按钮)?");
    }
    static boolean canReadAhead(String text,boolean known){
        if(unsafe(text)||text.length()>460||Trade.has(text,"聊天|发送消息|收款成功|已收款|退款|转账|红包|到账|通知栏|小窗打开"))return false;
        Set<Long> found=totals(text);
        if(found.size()>1)return false;
        if(successPanel(text))return known||!found.isEmpty();
        // In a custom view only the Done button may be accessible. A recognised
        // result activity and an OCR success heading are both required in this case.
        return known&&Trade.has(text,"(?m)^(?:完成|返回商家|返回商户|返回应用|返回小程序)(?:按钮)?$")&&
                (text.length()<=28||compactResult(text));
    }
    static boolean resultResource(String id){
        if(id==null)return false;
        return Trade.has(id.toLowerCase(Locale.ROOT),":id/(?:wallet_)?(?:pay_result|payment_result|pay_success|order_success|wallet_order_info|cashier_result)(?:_|$)");
    }
    static boolean merchantResource(String id){
        if(id==null)return false;
        return id.toLowerCase(Locale.ROOT).matches(".+:id/(?:[a-z0-9]+_)*(?:merchant|payee|mch|seller|counterparty|shop)_(?:name|title|display_name|short_name)(?:_text|_tv|_view)?");
    }
    static boolean canReadWindow(String text,boolean knownResult,long expected){
        if(expected<=0||unsafe(text)||Trade.has(text,"聊天|发送消息|收款成功|已收款|退款|转账已收款|收款到账|已存入零钱"))return false;
        Set<Long> found=totals(text);
        if(!found.isEmpty()&&(found.size()!=1||!found.contains(expected)))return false;
        // A custom-drawn amount can be invisible to accessibility. The OCR result
        // must still match the existing debit and is never used to create a bill.
        if(found.isEmpty()&&successPanel(text))return true;
        // Some WeChat result activities expose an empty accessibility tree. The
        // notification already supplied the amount, so a single bounded screenshot
        // attempt is safe. VisualReceipt still has to confirm that amount and a
        // payment-result layout before a merchant can be written.
        if(text.trim().isEmpty()&&expected>0)return true;
        return knownResult&&(text.isEmpty()||Trade.has(text,SUCCESS+"|"+FINISH)||found.contains(expected))
             ||found.contains(expected)&&Trade.has(text,FINISH)&&(Trade.has(text,SUCCESS)||compactResult(text));
    }
    static String counterparty(String raw,long expected,boolean knownResult){
        String text=canonical(raw);
        if(unsafe(text)||!matches(text,expected))return "";
        boolean done=Trade.has(text,FINISH),success=Trade.has(text,SUCCESS);
        boolean masked=heading(text)&&text.length()<=240&&!Trade.has(text,"聊天|输入框|发送消息|小窗打开|通知栏")&&
                Arrays.stream(text.split("\\n")).anyMatch(PaymentPage::maskedName);
        if(!(done||knownResult&&success||masked||success&&Trade.has(text,"商户名称|商家名称|收款方|收款商户|支付方式|付款方式")))return "";
        if(Trade.has(text,"收款成功|已收款|退款成功|转账已收款|红包已领取|收款到账|已存入零钱"))return "";
        String name=Payee.page(text).name;
        return validName(name)?name:"";
    }
    static boolean validName(String name){
        return !name.isEmpty()&&!Trade.has(name,"^(?:微信|支付宝|财付通|钱包|服务通知|通知|导航|关闭|按钮|成功|图标|安全|支付|交易|订单|返回|帮助|更多|加载|优惠|完成|提示|小窗|账单|投诉|反馈|商品说明|头像|推荐|收款|付款|金额|已完成|去看看|零钱|到账|收藏|分享|图片|扣费|二维码|广告|小程序|经营收款|财付通支付科技)|^.{0,2}银行$|[¥￥]|^\\d{6,}|^.{0,2}元$");
    }
    private PaymentPage(){}
}

