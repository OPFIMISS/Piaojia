package cn.piaojia.book;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Completed charges that have no result activity. Never infer an amount from a balance. */
final class DebitNotice {
    private static final String CHARGE="(?:扣款|扣费|代扣|划扣|扣除|扣收|扣取|扣缴|扣了|扣减)";
    private static final String MODE="(?:自动|免密(?:支付)?|无感(?:支付)?|先用后付|先乘后付|先享后付|支付分|小额免密|委托)";
    private static final String NUMBER="(?:(?:\\d{1,3}(?:,\\d{3})+)|\\d{1,11})(?:\\.\\d{1,2})?(?![\\d.])";
    private static final String PRICE="(?:[ :为共计]*)(?:人民币|RMB|CNY)?\\s*¥?\\s*("+NUMBER+")\\s*元?";
    private static final Pattern DEBIT=Pattern.compile("(?:"+CHARGE+"(?:成功|完成|金额|了)?|(?:实际|实付|已)(?:付款|支付|消费)?金额|实付|免密支付(?:成功)?|(?:成功|已)支付|支付成功|付款成功|消费成功|已付|代付金额)"+PRICE);
    private static final Pattern BENEFICIARY=Pattern.compile("(?:给|向|至|付给)([^,。;\\n:¥]{2,48}?)(?:(?:已|成功|自动|免密)?"+CHARGE+"|(?:支付|付款)(?=\\d|¥)|[,。;\\n]|$)");
    private static final Pattern PREFIX=Pattern.compile("(?m)(?:^|[,;:「【])\\s*([^,;:¥\\n」】]{2,44}?)[」】]?(?:已为你|已为您|已成功|成功|已)?(?:自动|免密(?:支付)?|无感)?"+CHARGE+"(?:成功|完成)?(?=[: ¥\\d,。;]|人民币|$)");
    private static final Pattern PROHIBITED=Pattern.compile("验证码|校验码|动态码|密码|失败|未成功|未完成|未扣|未代扣|未支付|将(?:于|在|从|进行|自动|代扣|扣)|明天|明日|后天|下周|下月|即将|预计|预估|预约|预授权|预扣|下次扣|待扣|待代扣|等待|待支付|请支付|签约成功|已签约|开通成功|已开通|已关闭|解约|取消|已撤销|已退回|退款中|已退还|扣款前|扣费前|续费提醒|到期提醒|申请|授权码|额度不足|余额不足|限额|处理中|尚未|可能扣|每(?:日|天|月|周|年).{0,16}(?:扣款|代扣|扣费)|(?:将|拟于|拟在|即将).{0,24}(?:扣款|代扣|扣费|消费|支付)|应扣|待缴|扣款计划|减免金额|测试扣费|外币|美元|港元|港币|日元|欧元");
    private static final Pattern BANK_FEE=Pattern.compile("(?:支出|消费|支付|付款|扣款|扣费|代扣|划扣|扣除|扣收|扣缴)(?:金额|成功|人民币)?[ :为共计]*[\\-]?(?:人民币|CNY|RMB)?[¥ ]*("+NUMBER+")\\s*元");
    private static final Pattern BANK_HEADER=Pattern.compile("[【\\[][^】\\]\\n]{0,16}(?:银行|农商行|农信|信用社|建行|工行|招行|中行|农行|交行|邮储|光大|浦发)[】\\]]");
    private static final Pattern CARD=Pattern.compile("(?:尾号|卡号|借记卡|储蓄卡|信用卡|账户|账号|[您你]的?卡)[为是(尾号* :]*\\d{3,6}(?!\\d)|\\d{4}(?:卡|账户|账号)");
    private DebitNotice(){}
    static boolean related(String s){
        return Trade.has(s,CHARGE+"|免密支付|无感支付|支付分(?:服务)?扣|先用后付|先乘后付|先享后付");
    }
    static boolean blocked(String text){
        return PROHIBITED.matcher(text).find()||Trade.has(text,"扣费提醒|扣款提醒|代扣提醒")&&
                !Trade.has(text,CHARGE+"(?:成功|完成)|已(?:成功)?"+CHARGE+"|已从.{1,25}"+CHARGE);
    }
    static boolean actualLine(String text){
        return related(text)&&!blocked(text)&&DEBIT.matcher(text).find();
    }
    private static String usable(String raw){
        String n=raw.trim().replaceFirst("^(?:微信支付(?:分)?|支付宝(?:支付)?)[ :·-]*","")
                .replaceFirst("^(?:你|您)?(?:已)?(?:向|给|在|由|为)","")
                .replaceFirst("(?:已|为您|为你|自动|通过|成功|发起|免密支付|免密|服务费|代扣)$","").trim();
        if(Trade.has(n,"^([你您]|我|本次|已|使用|通过|从|收到|系统|服务通知|支付通知|银行卡|银行|余额宝|零钱|自动|扣款|扣费|代扣|免密|先用后付|无感|成功|完成|实付|本笔|本月|尊敬|尾号|本期|金额|商品|备注|付款|财付通|交易|费用|订单|账户|通知)|余额|[款费]通知|扣款|扣费|支付分|储蓄卡|信用卡|借记卡|银行|\\d{5,}|\\d\\.\\d|尾号|验证码|待支付|\\*{3}|^.{0,2}卡$"))return "";
        return n;
    }
    private static Payee payee(String s){
        Payee fields=Payee.explicit(s.replaceAll("交易对象|扣费商家|扣款商家|代扣商户|代扣单位|缴费单位|收费单位|收款机构|扣款单位|扣费单位|扣费方|扣款方","商户名称"));
        if(fields!=Payee.NONE)return fields;
        Payee found=Payee.NONE;
        for(Pattern p:new Pattern[]{BENEFICIARY,PREFIX}){
            Matcher m=p.matcher(s);
            while(m.find())found=found.combine(Payee.debit(usable(m.group(1))));
        }
        if(found!=Payee.NONE)return found;
        String[] lines=s.split("\\n");
        for(int i=0;i<lines.length;i++){
            if(!DEBIT.matcher(lines[i]).find())continue;
            for(int j:new int[]{i-1,i+1}){
                if(j<0||j>=lines.length||j>0&&lines[j-1].matches("商品(?:名称|说明)?|备注|摘要|扣费内容|付款方|付款人"))continue;
                found=found.combine(Payee.debit(usable(lines[j])));
            }
        }
        return found;
    }
    private static Trade charge(String channel,long at,long cents,Payee payee,String text){
        Trade t=new Trade();
        t.time=at;t.amount=cents;t.channel=channel;t.source="通知";t.backgroundDebit=true;
        t.payee=payee;t.name=payee.name.isEmpty()?channel+"支付":payee.name;
        t.cat=Trade.category(t.name,"out");
        if("未分类".equals(t.cat)&&Trade.has(text,"水费|电费|燃气费|取水|用水|电力缴费"))t.cat="居家";
        return t;
    }
    static Trade wallet(String channel,String text,long at){
        if(!related(text)||blocked(text)||Trade.has(text,"退款|退回|到账提醒|收款成功|已收款|转账|红包|还款提醒|收入|优惠券|广告"))return null;
        String s=text.replaceAll("[\\t ]+"," ").replaceAll("(?m)^[ ]+|[ ]+$","");
        Set<Long> totals=new LinkedHashSet<>();
        Matcher m=DEBIT.matcher(s);
        while(m.find()){
            String raw=m.group(1);
            if(!m.group().matches("(?s).*(?:元|¥|人民币|RMB|CNY|\\d\\.\\d).*"))continue;
            long cents=Trade.cents(raw);if(cents>0)totals.add(cents);
        }
        boolean receipt=Trade.has(s,CHARGE+"(?:成功|完成|凭证|通知)|已(?:成功)?"+CHARGE+"|"+MODE+"(?:服务)?(?:支付|付款|扣费|扣款)成功");
        if(totals.isEmpty()&&receipt)totals.addAll(PaymentPage.totals(s));
        if(totals.size()!=1)return null;
        if(!receipt&&!Trade.has(s,CHARGE+"(?:了)?\\s*[:为]?(?:人民币|¥|\\d)|免密支付\\s*[:¥\\d]|已支付|支付成功|付款成功"))return null;
        Trade t=charge(channel,at,totals.iterator().next(),payee(s),s);
        t.ref=Trade.match(s,"(?:交易单号|交易号|交易流水号|订单号|商户单号)[:\\s]*([a-zA-Z\\d_\\-]{6,80})");
        t.account=Trade.match(s,"(?:付款方式|支付方式|扣款方式|扣费方式|已从|通过|使用)[:\\s]*(零钱通|零钱|余额宝|余额|银行卡|储蓄卡|信用卡|借记卡)");
        return t;
    }
    static boolean bankSender(String title,String body){
        String sender=Normalizer.normalize(title,Normalizer.Form.NFKC).replaceFirst("^【([^】]+)】$","$1")
                .replaceFirst("\\s*\\(\\d{1,3}条(?:信息|消息|短信)\\)$","").replaceAll("[-\\s]","").replaceFirst("^\\+86","");
        return sender.matches("95\\d{3,10}|(?:中国)?[\\p{IsHan}]{1,12}(?:银行|农信|信用社|农商行)(?:\\(95\\d+\\))?")||
                sender.matches("106\\d{4,18}|短信|信息|消息|Messages|")&&BANK_HEADER.matcher(body).find();
    }
    static Trade bank(String sender,String body,long at){
        if(body.isEmpty()||body.length()>560||!bankSender(sender,body))return null;
        String s=Normalizer.normalize(body,Normalizer.Form.NFKC).replaceAll("[\\s\\u200B\\uFEFF]","");
        if(blocked(s)||!CARD.matcher(s).find()||Trade.has(s,"验证码|退款|退回|转入|存入|还款|收入|收款到账|向您|到账|充值提醒|交易提醒服务|汇款|总计|合计|取现|信用额度|点击链接|https?://"))return null;
        String before=s.split("(?:可用|账户|卡内|当前|活期|账面|剩余)?余额(?!宝)|可用额度|剩余可用",2)[0];
        Matcher fee=BANK_FEE.matcher(before);
        if(!fee.find())return null;
        long amount=Trade.cents(fee.group(1));
        String prefix=before.substring(0,fee.start());
        if(amount<=0||fee.find())return null;
        String channel=Trade.has(before,"微信|财付通")?"微信":Trade.has(before,"支付宝|蚂蚁花呗")?"支付宝":"银行卡";
        Payee merchant=Payee.explicit(before.replaceAll("交易对象|对方户名|缴费单位|扣款单位","商户名称"));
        if(merchant==Payee.NONE){
            String line=Trade.match(before,"(?:微信支付|财付通|支付宝|银联)(?:特约商户|快捷支付)?[-:/·]([^,。;()\\[\\]【】¥]{2,50}?)(?=支出|消费|付款|扣款|扣费|支付\\d|[,。;()\\[\\]【】]|$)");
            merchant=Payee.debit(usable(line));
        }
        if(merchant==Payee.NONE){
            String value=Trade.match(prefix,"(?:向|在|于|通过|给|商户[:为]?|支付宝[-:/]|微信(?:支付)?[-:/]|财付通[-:/])([^,;。:]{2,60})$");
            value=value.replaceFirst("^(?:(?:支付宝|微信支付|微信|财付通|银联)(?:快捷支付|特约商户|支付|商户)?[-:/·]*[向在]?)+","")
                    .replaceFirst("(?:快捷支付|扫码支付|刷卡|支付|自动|代扣)$","");
            merchant=Payee.debit(usable(value));
        }
        if(Trade.has(merchant.name,"(?:尾号|卡号|储蓄卡|借记卡|信用卡|可用额度|余额|账户|\\d{4,})"))merchant=Payee.NONE;
        Trade t=charge(channel,at,amount,merchant,before);
        t.account="银行卡";t.bankNotice=true;
        return t;
    }
}
