package cn.piaojia.book;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** A partial page may supply a missing merchant. It can never initiate a charge on its own. */
final class PaymentPage {
    static final String SUCCESS="支付成功|付款成功|已支付|已付款|收款成功|转账成功|退款成功|扣款成功|转账已收款|红包已领取|已存入零钱|已收款|交易成功";
    static final String FINISH="完成|返回商家|返回商户|返回应用|返回小程序|返回商家服务";
    private static final Pattern MONEY=Pattern.compile("(?<![\\d.])(?:¥\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)|([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*元|^\\s*([0-9][0-9,]*\\.\\d{2})\\s*$)(?![\\d.])",Pattern.MULTILINE);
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
        return s;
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
        if(Trade.has(s,"聊天信息|账单列表|交易记录|查看历史记录|搜索账单|我的账单|支付服务\\s*\\n优惠|按住说话|发送给朋友|支付分记录|交易时间\\s*[:\\n]|支付时间\\s*[:\\n]"))return true;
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
    static Set<Long> totals(String text){
        Set<Long> found=new LinkedHashSet<>();
        Matcher m=MONEY.matcher(text);
        while(m.find()){
            if(Trade.has(text.substring(Math.max(0,m.start()-12),m.start()),"(余额|优惠|原价|节省|订单金额|立减|积分|返现|折扣|手续费|可用额度)[:\\s为]*$"))continue;
            long amt=Trade.cents(m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3));
            if(amt>0)found.add(amt);
        }
        return found;
    }
    static boolean matches(String text,long expected){
        Set<Long> amounts=totals(text);
        return expected>0&&amounts.size()==1&&amounts.contains(expected);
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
    }
    static Hint beforeNotice(String pkg,String text,boolean knownResult,long at){
        if(unsafe(text)||!Trade.has(text,FINISH)||(!knownResult&&!compactResult(text)&&!successPanel(text)))return null;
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
    static boolean canReadWindow(String text,boolean knownResult,long expected){
        if(expected<=0||unsafe(text)||Trade.has(text,"聊天|发送消息|收款成功|已收款|退款|转账已收款|收款到账|已存入零钱"))return false;
        Set<Long> found=totals(text);
        if(!found.isEmpty()&&(found.size()!=1||!found.contains(expected)))return false;
        // A custom-drawn amount can be invisible to accessibility. The OCR result
        // must still match the existing debit and is never used to create a bill.
        if(found.isEmpty()&&successPanel(text))return true;
        return knownResult&&(text.isEmpty()||Trade.has(text,SUCCESS+"|"+FINISH)||found.contains(expected))
             ||found.contains(expected)&&Trade.has(text,FINISH)&&(Trade.has(text,SUCCESS)||compactResult(text));
    }
    static String counterparty(String raw,long expected,boolean knownResult){
        String text=canonical(raw);
        if(unsafe(text)||!matches(text,expected))return "";
        boolean done=Trade.has(text,FINISH),success=Trade.has(text,SUCCESS);
        if(!(done||knownResult&&success||success&&Trade.has(text,"商户名称|商家名称|收款方|收款商户|支付方式|付款方式")))return "";
        if(Trade.has(text,"收款成功|已收款|退款成功|转账已收款|红包已领取|收款到账|已存入零钱"))return "";
        String name=Trade.merchant(text,true);
        if(name.isEmpty()||Trade.has(name,"^(?:微信|支付宝|财付通|钱包|服务|通知|导航|关闭|按钮|成功|图标|安全|支付|交易|订单|返回|帮助|更多|加载|优惠|完成|提示|小窗|账单|投诉|反馈|商品说明|头像|推荐|收款|付款|金额|已完成|去看看|零钱|到账|收藏|分享|图片|扣费|二维码|广告|小程序|经营收款|财付通支付科技)|^.{0,2}银行$|[¥￥]|^\\d|^.{0,2}元$"))return "";
        return name;
    }
    private PaymentPage(){}
}

