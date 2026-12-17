package cn.piaojia.book;

import java.util.*;
import java.util.regex.*;
import java.math.*;

public final class Trade {
    public String name="", kind="out", cat="", channel="", ref="", account="", note="", source="", pageSession="";
    public long amount, time;
    public boolean pending;
    static final Pattern MONEY=Pattern.compile("(?:[¥￥]|人民币|CNY|RMB)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)(?![\\d.])|(?<![0-9.,])([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*元");
    static final Pattern DIRECT=Pattern.compile("(?:实付(?:金额)?|实际(?:支付|付款)|退款金额|到账金额|收款金额|交易金额|支付金额|付款金额|转账金额|支付成功|付款成功|成功付款|已支付|已付款|已扣款|扣款成功|退款成功|收款成功|转账成功|向你付款|收款到账|红包金额|转入金额|转出金额|已到账)\\s*[:：为共]?\\s*[¥￥]?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)(?![\\d.])");
    static String match(String s,String p) {
        Matcher m=Pattern.compile(p).matcher(s); return m.find()?m.group(1).trim():"";
    }
    static boolean has(String s,String p){return Pattern.compile(p).matcher(s).find();}
    static long cents(String s){
        try {return new BigDecimal(s.replace(",","")).movePointRight(2).longValueExact();}
        catch(Exception e){return 0;}
    }
    public static Trade parse(String channel,String title,String content,String source,long at){
        String s=java.text.Normalizer.normalize(title+"\n"+content,java.text.Normalizer.Form.NFKC).replace('\u00a0',' ').replace('，',',').trim();
        if(s.length()>8000||s.isEmpty()||has(s,"验证码|动态码|待付款|待支付|待收款|支付失败|付款失败|退款失败|扣款失败|交易失败|已取消|已关闭|等待付款|交易关闭|未支付|未付款|支付密码|处理中|待领取|未领取|等待确认收款|申请退款|退款申请|退款中|请支付|收款请求|收款码已发|点击领取|待转账|即将扣款|预计扣款|预扣款|免密支付已开通"))return null;
        boolean page="页面".equals(source);
        if("通知".equals(source)&&channel.equals("微信")&&!has(title,"^(微信支付|微信收款助手|微信支付助手|微信收款商业版|零钱通|微信转账助手|微信支付商家助手)([ ·:：].*)?$")&&!has(content,"^微信(?:支付|收款助手)[：:]"))return null;
        if(page){
            s=PaymentPage.canonical(s);
            if(PaymentPage.unsafe(s)||!has(s,PaymentPage.SUCCESS)||
               !has(s,PaymentPage.FINISH+"|收款方|付款方式|支付方式|转账给|商家名称|商户名称|收款人|转入零钱|存入零钱|付款金额|交易单号"))return null;
        }
        boolean refund=has(s,"退款|退回|已退还|退还成功");
        boolean transfer=has(s,"本人账户|转入余额宝|余额宝转出|提现成功|充值到零钱|零钱充值成功|银行卡转入零钱");
        boolean in=has(s,"已收到转账|转账已收款|已领取红包|红包已领取|收到红包|收款成功|收款到账|到账提醒|已到账|收款码到账|收钱到账|收钱码到账|收钱成功|向你(?:转账|付款|支付)|收到.{0,14}(?:红包|转账|付款)|已收款|已存入零钱|收款\\s*[￥¥\\d]|转账收入|收款通知");
        boolean out=has(s,"已转账|支出提醒|支付成功|付款成功|已支付|已付款|已扣款|成功付款|成功支付|通过(?:零钱|银行卡|余额)扣款|使用(?:零钱|银行卡|余额)支付|消费成功|扣款成功|转账成功|转账给|转账支出|发出红包|红包发送成功|付款通知|支出|支付了|付款给");
        if(!in&&!out&&!refund&&!transfer&&!has(s,"交易成功|支付金额|付款金额|转账金额|红包金额|收款金额|实付"))return null;
        Trade t=new Trade();t.source=source;t.channel=channel;t.time=at;
        t.kind=transfer?"move":refund?"refund":in&&!out?"in":"out";
        t.pending=refund?!has(s,"退款成功|已退款|退款已到账|已退还|已退回|退还成功|退款到账"):transfer||in==out||!has(s,"支付成功|付款成功|已支付|已付款|已扣款|成功付款|成功支付|通过(?:零钱|银行卡|余额)扣款|使用(?:零钱|银行卡|余额)支付|消费成功|扣款成功|收款成功|到账|收钱成功|已收款|已存入零钱|红包发送成功|已收到转账|已领取红包|转账成功|已转账|支付了");
        if(has(s,"待到账|预计到账|转账待收款|对方未收款|尚未收款|等待对方|待对方|领取后到账")) t.pending=true;
        String actual=match(s,"(?:实际支付|实付(?:金额)?|实际付款)\\s*[:：]?\\s*[¥￥]?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)");
        Set<Long> amounts=new LinkedHashSet<>(),labelled=new LinkedHashSet<>();
        Matcher m=MONEY.matcher(s);
        while(m.find()){
            if(has(s.substring(Math.max(0,m.start()-14),m.start()),"(?:余额|立减|优惠|原价|节省|折扣|积分|返现|手续费|合计|减免|可用额度)[：:\\s为共]*$"))continue;
            long a=cents(m.group(1)==null?m.group(2):m.group(1));if(a>0)amounts.add(a);
        }
        m=DIRECT.matcher(s);while(m.find()){long a=cents(m.group(1));if(a>0)labelled.add(a);}
        if(refund){String a=match(s,"(?:退款金额|已退还|退款成功|退回金额|退款到账)\\s*[:：]?\\s*[¥￥]?\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)");if(!a.isEmpty())actual=a;else actual="";}
        if(!actual.isEmpty())t.amount=cents(actual);
        else if(!labelled.isEmpty()){t.amount=labelled.iterator().next();t.pending|=labelled.size()>1;}
        else if(!amounts.isEmpty()){t.amount=amounts.iterator().next();t.pending|=amounts.size()>1;}
        if(actual.isEmpty()&&amounts.size()>1&&labelled.size()!=1)t.pending=true;
        if(t.amount<=0){if(!has(s,"支付成功|付款成功|收款成功|退款成功|扣款成功"))return null;t.pending=true;}
        t.name=merchant(s,page);
        if(t.name.isEmpty())t.name=channel+(refund?"退款":transfer?"互转":has(s,"红包")?"红包":has(s,"转账")?"转账":in?"收款":"支付");
        t.ref=match(s,refund?"(?:退款单号|退款流水号)[：:\\s]*([a-zA-Z\\d_\\-]{6,80})":"(?:交易单号|交易号|交易流水号|订单号|商户单号)[：:\\s]*([a-zA-Z\\d_\\-]{6,80})");
        t.account=match(s,"(?:付款方式|支付方式|扣款方式|收款账户)[：:\\s]+([^，,。；;\\n]{1,22})");
        if(t.account.isEmpty())t.account=match(s,"(?:使用|通过)(零钱通|零钱|银行卡|余额宝|余额)(?:支付|扣款)");
        if(has(s,"红包|转账")&&!has(s,"成功|已收款|已收到|已到账|已存入|已领取|已转账"))t.pending=true;
        if(page&&t.amount==0){
            String standalone=match(s,"(?m)^\\s*(\\d{1,10}\\.\\d{2})\\s*$");
            t.amount=cents(standalone);
            if(t.amount<=0)return null;
            t.pending=true;
        }
        t.cat=category(t.name,t.kind);return t;
    }
    private static final String LABELS="商户简称|商家简称|收款方名称|收款单位|收款商家|商家名称|商户名称|商家全称|商户全称|收款方(?:全称)?|收款商户|扣费服务|服务提供方|交易对方|对方名称|收款人|付款人|付款方|付款给|转账给|商家|商户";
    static String cleanName(String raw){
        String name=raw.replaceFirst("^[\\s：:，,·›>]+","").replaceFirst("[\\s›>]+$","")
                .split("\\s*(?:付款方式|支付方式|扣款方式|支付金额|付款金额|实付|交易时间|商品说明|订单号|优惠|交易单号|支付成功|付款成功|[¥￥]|返回商家|返回应用|完成$)",2)[0].trim();
        // A masked personal suffix on a merchant receipt is not part of the shop name.
        name=name.replaceFirst("(?<=\\p{L})\\s*[（(]\\s*[*＊•]{1,6}\\s*[\\p{L}]{0,3}\\s*[）)]$","").trim();
        if(name.matches("[*＊•]+[\\p{L}]{0,3}")||name.length()<2||name.length()>60||!has(name,"[\\p{L}]")||
            has(name,"^(?:成功|按钮|图标|返回应用|交易成功|查看详情|关闭|我的账单|系统通知|详情|安全支付|正在加载|商家服务|服务商|服务号|服务提醒|小窗打开|到账通知|完成|更多|确认|进入商家|查看|返回|账单|使用|通过|微信支付|微信收款|支付宝支付|支付凭证|支付分|立即|订单|商户单号|单号|交易|付款|支付|已支付|已付款|已扣款|实付|收款方|服务通知|付款码|原价|收款成功|到账|零钱|银行卡|余额|优惠|免密|本次|可用|继续|先购后付|广告|关注|收钱|扫码|小程序|你已|已完成|向商家|由|腾讯服务)|^("+LABELS+")$|\\d{1,2}:\\d{2}|银行.*[（(尾号]|[0-9]+\\.[0-9]+元"))return "";
        return name;
    }
    static String merchant(String text,boolean page){
        if(page)text=PaymentPage.canonical(text);
        // Prefer labelled counterparties, even when product text appears first.
        Matcher fields=Pattern.compile("(?<!返回)(?<!进入)(?:"+LABELS+")[：:\\s]*([^，,。；;\\n\\t¥￥]{1,60})").matcher(text);
        while(fields.find()){
            String candidate=cleanName(fields.group(1));
            if(!candidate.isEmpty()&&!candidate.matches("名称|全称|助手|服务|信息|详情|号.*"))return candidate;
        }
        String name=cleanName(match(text,"(?:向|在|给)([^，,。；;\\n¥￥]{1,42}?)(?:支付|付款|消费|转账|扣款)"));
        if(!name.isEmpty())return name;
        if(!page){
            String after=match(text,"(?:已支付|已付款|支付成功|付款成功|成功支付|成功付款|扣款成功|支付了)[:：\\s]*[¥￥]?\\s*\\d[\\d,.]*\\s*元?\\s*(?:给|至|付款给|支付给|向)\\s*([^，,。；;\\n¥￥]{2,48})");
            name=cleanName(after);
            if(!name.isEmpty())return name;
            // Some official templates put the payee on its own unlabelled line next to an explicit debit.
            String[] parts=text.split("\\n");
            for(int i=1;i<parts.length;i++){
                if(!has(parts[i],"通过.{1,14}扣款|使用.{1,14}支付|已支付|支付成功|付款成功|已付款"))continue;
                for(int k:new int[]{i-1,i+1}){
                    if(k<=0||k>=parts.length)continue;
                    String part=parts[k].trim();
                    if(!part.matches("[\\p{L}\\d &·（）()＊*•_-]{2,44}")||has(part,"通知|支付|扣款|收款|元$|账户|提醒|时间|说明|交易|到账|收支|费率|余额|零钱|成功|失败|咨询|点击|银行卡|微信|支付宝|退款|订单|红包|转账|^来自|^你|^您|^打开|^感谢|^请"))continue;
                    if(!has(part,"[＊*•]{1,5}.{0,4}[)）]$|店$|商行$|便利店|门市|超市|公司$|科技$|商贸$|百货$|餐厅|咖啡|饭馆|早餐|面馆|食堂|奶茶|商场|售货机|\\b(?:OpenAI|Steam|GitHub)\\b"))continue;
                    name=cleanName(part);if(!name.isEmpty())return name;
                }
            }
        }
        if(page){
            String clipped=text.replaceAll("(?:支付成功|付款成功|交易成功|已支付|已付款)[,，:： ]*","\n")
                .replaceAll("(?<=[\\p{L})])[,， ]+(?=¥|\\d+\\.\\d\\d)","\n")
                .replaceAll("(?<=\\d)[,， ]*(?=完成|返回商家|返回应用)","\n");
            String[] lines=clipped.split("[\\n\\r，,；;]+");
            for(int i=0;i<lines.length;i++){
                if(!has(lines[i],"[¥￥]\\s*\\d|[0-9.]+元|^\\s*\\d+\\.\\d{2}\\s*$"))continue;
                String inline=cleanName(lines[i].replaceFirst("^\\s*(?:支付成功|付款成功|交易成功)\\s*","").replaceFirst("[¥￥]?\\s*\\d[\\d,.]*(?:元)?","").trim());
                if(!inline.isEmpty())return inline;
                for(int offset:new int[]{-1,1,-2,2,-3,3}){
                    int j=i+offset;if(j<0||j>=lines.length)continue;
                    String raw=lines[j].trim();
                    if(raw.isEmpty()||raw.matches("(微信|支付宝|支付|人民币|CNY|RMB|元|¥|[0-9.,]+|完成|成功|标题|图片|头像|帮助|返回|关闭|按钮|收款方|商户|小窗打开)"))continue;
                    if(raw.matches(".*(?:微信支付|支付宝支付|支付成功|付款成功|优惠|立减|扣款|积分|到账|退款|交易单号|订单号|支付方式|支付时间|支付服务|推荐|领取|折扣|返现|小程序|¥|￥).*"))continue;
                    name=cleanName(raw);
                    if(!name.isEmpty())return name;
                }
            }
        }
        return cleanName(match(text,"(?:商品说明|商品名称)[：:\\s]+([^，,。；;\\n\\t¥￥]{2,45})"));
    }
    static String category(String name,String kind){
        if(kind.equals("move"))return "互转";
        if(kind.equals("in"))return name.contains("工资")?"工资":name.contains("红包")?"红包":"未分类";
        String[][] rules={{"API","api|openrouter|硅基流动"},{"AI","claude|openai|chatgpt|gemini|deepseek|深度求索|智谱|\\bglm\\b|kimi|豆包|通义|grok|智谱|anthropic|midjourney"},{"Steam","steam|valve"},{"饮品","蜜雪|茶百道|霸王茶姬|喜茶|奈雪|瑞幸|咖啡|古茗|奶茶|cotti|星巴克"},{"餐饮","肯德基|麦当劳|汉堡|面馆|小吃|饭店|餐饮|火锅|外卖|餐厅|烤腿|烧烤|粥|早餐|面馆|包子|馄饨|粉店|小食堂"},{"交通","地铁|公交|滴滴|铁路|12306|打车|高德"},{"快递","顺丰|中通|圆通|韵达|快递|邮政"},{"通讯","中国移动|中国电信|中国联通|话费|宽带|流量包"},{"医疗","药房|医院|诊所|大药房"},{"生鲜","菜市场|水果|生鲜|买菜|盒马"},{"娱乐","游戏|影院|哔哩哔哩|音乐|视频"},{"购物","售货机|便利店|百货|超市"},{"人情","红包"},{"居家","水费|电费|燃气|房租|物业费|自来水|国家电网|南方电网"},{"爱车","停车|加油|充电站"}};
        for(String[] pair:rules)if(has(name.toLowerCase(Locale.ROOT),pair[1]))return pair[0].equals("交通")?"出行":pair[0];
        return "未分类";
    }
}

