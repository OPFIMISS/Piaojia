package cn.piaojia.book;
import org.junit.*;
import static org.junit.Assert.*;
import org.json.*;
import java.time.*;
public class TradeTest {
    @Test public void paymentMethodIsAvailableAsAnExplicitAlternative()throws Exception{
        JSONObject cfg=Book.json("aliAccount","","wxAccount","");
        for(String[] row:new String[][]{
                {"支付宝","支付方式：余额","支付宝"},{"支付宝","扣款方式\n支付宝余额","支付宝"},
                {"支付宝","已从银行卡扣款2.00元","银行卡"},{"支付宝","支付方式：中国工商银行储蓄卡(1234)","银行卡"},
                {"支付宝","付款方式：余额宝","未知账户"},{"支付宝","付款方式：花呗","未知账户"},
                {"微信","通过零钱扣款2元","微信"},{"微信","使用零钱通支付","未知账户"},
                {"微信","付款方式：银行卡+零钱","未知账户"},{"支付宝","支付方式：余额\n支付方式：银行卡","未知账户"}}){
            Trade t=new Trade();t.channel=row[0];t.account=Funding.method(row[1]);
            assertEquals(row[1],row[2],Funding.resolve(cfg,t).account);
        }
        Trade only=Trade.supplement("支付宝","支付宝","付款方式：支付宝余额",1000);
        assertNotNull(only);assertTrue(only.supplementOnly);assertEquals(0,only.amount);
        assertEquals("支付宝",Funding.resolve(cfg,only).account);
        assertNull(Trade.supplement("微信","普通聊天","付款方式：零钱",1000));
        Trade t=Trade.parse("支付宝","支付宝","已支付2.00元，余额18.00元","通知",1700);
        assertNotNull(t);assertEquals("",t.account);
        assertEquals("支付宝",Funding.resolve(new JSONObject(),t).account);
        assertEquals("unknown",Funding.resolve(cfg,t).source);
        JSONObject original=Book.json("account","支付宝","accountSource","default","n","书店","amt",200);
        t.account="银行卡";
        assertTrue(Funding.enrich(original,Funding.resolve(cfg,t)));
        assertEquals("银行卡",original.getString("account"));assertEquals("书店",original.getString("n"));
        t.account="余额";assertFalse(Funding.enrich(original,Funding.resolve(cfg,t)));
        Book.put(original,"account","微信","accountChosen",true,"accountSource","default");
        assertFalse(Funding.enrich(original,Funding.resolve(cfg,t)));
        cfg.put("accounts",new JSONArray().put(Book.json("role","支付宝","n","日用零钱")).put(Book.json("n","招商银行")));
        assertEquals("日用零钱",Funding.resolve(cfg,t).account);
        t.account="招商银行借记卡(8899)";assertEquals("招商银行",Funding.resolve(cfg,t).account);
    }
    @Test public void channelPaymentsKeepTheirRouteAcrossEvidenceAndRefunds(){
        JSONObject cfg=Book.json("aliAccount","支付宝","wxAccount","未知账户");
        Trade t=Trade.parse("支付宝","支付宝","已从银行卡扣款2.00元，用于缴纳水费","通知",1000);
        assertNotNull(t);assertEquals(200,t.amount);
        Funding.Choice choice=Funding.resolve(cfg,t);
        assertEquals("支付宝",choice.account);assertEquals("channel",choice.source);assertEquals("银行卡",choice.method);
        JSONObject row=Book.json("kind","out","account","支付宝","channel","支付宝","accountSource","channel");
        t.account="招商银行借记卡(8899)";
        assertTrue(Funding.enrich(row,Funding.resolve(cfg,t)));
        assertEquals("银行卡",row.optString("payMethod"));assertFalse(row.toString().contains("8899"));
        assertFalse(Funding.enrich(row,Funding.resolve(cfg,t)));
        Trade bank=new Trade();bank.bankNotice=true;bank.channel="银行卡";bank.account="银行卡";
        Funding.pairBank(cfg,row,bank);
        assertEquals("支付宝",row.optString("account"));assertEquals("支付宝",row.optString("channel"));
        JSONObject sms=Book.json("account","银行卡","accountSource","bank","bankNotice",true,"channel","银行卡");
        Funding.pairBank(cfg,sms,t);
        assertEquals("支付宝",sms.optString("account"));assertEquals("支付宝",sms.optString("channel"));
        Book.put(sms,"account","现金","accountChosen",true,"accountSource","chosen");
        Funding.pairBank(cfg,sms,t);assertEquals("现金",sms.optString("account"));
        t.kind="refund";assertEquals("支付宝",Funding.resolve(cfg,t).account);
        t.kind="move";assertEquals("银行卡",Funding.resolve(cfg,t).account);
        t.kind="in";assertEquals("银行卡",Funding.resolve(cfg,t).account);
        t.kind="out";t.channel="微信";t.account="零钱+银行卡";
        assertEquals("微信",Funding.resolve(cfg,t).account);
        bank.channel="支付宝";assertEquals("支付宝",Funding.resolve(cfg,bank).account);
        bank.channel="银行卡";assertEquals("银行卡",Funding.resolve(cfg,bank).account);
        Book.put(cfg,"accounts",new JSONArray().put(Book.json("role","支付宝","n","生活费")).put(Book.json("n","银行卡")));
        t.channel="支付宝";assertEquals("生活费",Funding.resolve(cfg,t).account);
        Book.put(cfg,"aliAccount","银行卡");assertEquals("银行卡",Funding.resolve(cfg,t).account);
        assertEquals("支付宝",row.optString("account"));
    }
    @Test public void selectedChannelRouteCanReplaceAnEarlierCardInference(){
        JSONObject cfg=Book.json("aliAccount","支付宝");
        Trade t=new Trade();t.channel="支付宝";t.kind="out";t.account="招商银行借记卡";
        JSONObject row=Book.json("kind","out","account","招商银行","accountSource","method","channel","支付宝");
        assertTrue(Funding.enrich(row,Funding.resolve(cfg,t)));
        assertEquals("支付宝",row.optString("account"));
        assertEquals("channel",row.optString("accountSource"));
    }
    @Test public void upgradeSeparatesGrantsCallbacksAndBoundedReconnection(){
        ServiceHealth notice=new ServiceHealth(),page=new ServiceHealth();
        assertTrue(ServiceHealth.granted(0,1,false));
        assertTrue(ServiceHealth.granted(1,-1,false));
        assertTrue(ServiceHealth.granted(0,-1,true));
        assertFalse(ServiceHealth.granted(0,0,false));
        assertEquals("checking",notice.observe(0,false,false,true,true));
        assertEquals("connecting",notice.observe(500,false,true,true,true));
        assertEquals("connected",page.observe(520,true,true,true,true));
        assertEquals(ServiceHealth.Request.BIND,notice.request(500,true,true,false,true,false));
        assertEquals(ServiceHealth.Request.NONE,notice.request(700,true,true,false,true,false));
        assertEquals(ServiceHealth.Request.RESET,notice.request(5100,true,true,false,true,false));
        assertEquals(ServiceHealth.Request.NONE,notice.request(5200,true,true,false,true,true));
        assertEquals("disconnected",notice.observe(7000,false,true,true,false));
        assertEquals("connected",notice.observe(7100,true,true,true,false));
        assertEquals(ServiceHealth.Request.NONE,notice.request(80000,true,true,true,true,true));
        assertEquals(ServiceHealth.Request.NONE,notice.request(80000,false,true,false,true,true));
        assertEquals(ServiceHealth.Request.NONE,notice.request(80000,true,false,false,true,true));
        assertEquals("unknown",page.observe(9200,false,false,false,false));
        assertEquals("off",page.observe(9600,false,false,true,false));
        assertEquals("connecting",page.observe(10200,false,true,true,false));
        assertEquals(ServiceHealth.Request.BIND,notice.request(81000,true,true,false,false,true));
    }
    @Test public void backgroundDebitsDoNotRequireAResultWindow(){
        for(String[] r:new String[][]{
                {"微信","微信支付","自来水公司自动扣费2.00元","自来水公司"},
                {"微信","微信支付分","扣费凭证\n扣费服务：共享饮水机\n扣费金额：¥2.00","共享饮水机"},
                {"微信","微信支付","你已通过免密支付扣款2.00元，商户：云帆出行","云帆出行"},
                {"微信","微信支付","滴滴出行\n通过零钱扣款¥2.00","滴滴出行"},
                {"支付宝","自动扣款成功","扣款金额：2.00元，扣款单位：青禾供电局","青禾供电局"},
                {"支付宝","支付宝","已从银行卡扣款2.00元，用于缴纳水费","支付宝支付"},
                {"支付宝","支付宝","自动扣款2.00元给云帆出行，余额128.67元","云帆出行"},
                {"支付宝","支付宝","免密支付扣款2.00元，交易对象：城北供水","城北供水"},
                {"微信","微信支付","已扣款2元，余额255.00元","微信支付"}}){
            Trade t=Trade.parse(r[0],r[1],r[2],"通知",1000);
            assertNotNull(r[2],t);assertEquals(r[2],200,t.amount);assertEquals(r[2],r[3],t.name);
            assertEquals("out",t.kind);assertTrue(t.backgroundDebit);assertFalse(t.pending);
        }
        for(String body:new String[]{"即将自动扣款2元","明日将自动扣款2元","自动扣费提醒：明天扣款2元",
                "扣费失败2元","自动扣款余额不足2元","自动扣款成功，账户余额200元","已开通免密支付2元",
                "自动扣款2元，自动扣款6元","免密支付签约成功，单笔限额2元","自动扣款2元，验证码123456"})
            assertNull(body,Trade.parse("微信","微信支付",body,"通知",1000));
        assertNull(Trade.parse("微信","普通联系人","自动扣费2.00元","通知",1000));
    }
    @Test public void bankAlertHasToBeAnActualDebit(){
        String msg="【示例银行】您尾号1234的卡12月18日17:00向支付宝-云帆出行支出2.00元，可用余额85.00元";
        Trade t=DebitNotice.bank("95588",msg,10000);
        assertNotNull(t);assertEquals("云帆出行",t.name);assertEquals(200,t.amount);assertEquals("支付宝",t.channel);
        assertTrue(t.bankNotice);assertEquals("银行卡",t.account);
        assertNull(DebitNotice.bank("朋友",msg,10000));
        for(String raw:new String[]{"您尾号1234卡余额2元","您尾号1234卡消费2元失败","您尾号1234卡消费2元验证码555444",
                "您尾号1234卡消费2元，消费3元","自动扣款2元","您尾号1234卡将于明日代扣2.00元"})
            assertNull(raw,DebitNotice.bank("95588",raw,10000));
        Trade card=DebitNotice.bank("示例银行","您尾号1234的借记卡消费人民币2.00元，余额90.00元。",10000);
        assertNotNull(card);assertEquals(200,card.amount);assertEquals("银行卡支付",card.name);
        JSONObject row=Book.json("src","通知","channel","支付宝","kind","out","n","支付宝支付","amt",200,"t",2000,"state","posted");
        assertEquals(Match.Decision.MERGE,Match.bankPair(row,t));
        assertEquals(Match.Decision.REVIEW,Match.bankPair(row,card));
        assertEquals(Match.Decision.DISTINCT,Match.bankPair(Book.put(row,"channel","微信"),t));
        assertEquals(Match.Decision.DISTINCT,Match.bankPair(Book.put(row,"channel","支付宝","amt",201),t));
        Trade wallet=Trade.parse("支付宝","支付宝","云帆出行自动扣费2.00元","通知",13000);
        assertEquals(Match.Decision.MERGE,Match.bankPair(Book.put(row,"bankNotice",true,"n","云帆出行","amt",200),wallet));
        assertEquals(Match.Decision.DISTINCT,Match.bankPair(Book.put(row,"bankPaired",true),wallet));
    }
    Trade parse(String s){return Trade.parse("微信","微信支付",s,"通知",1000);}
    @Test public void pay(){Trade t=parse("支付成功\n实付金额：￥6.00\n原价 10.00元\n优惠 4.00元\n商户名称：蜜雪冰城\n支付方式：零钱");assertEquals(600,t.amount);assertFalse(t.pending);assertEquals("蜜雪冰城",t.name);assertEquals("饮品",t.cat);}
    @Test public void ali(){Trade t=Trade.parse("支付宝","付款成功","你已支付1,268.00元，余额300.00元，商户：小店","通知",1);assertEquals(126800,t.amount);assertFalse(t.pending);}
    @Test public void income(){Trade t=parse("收款到账 88.88元");assertEquals("in",t.kind);assertEquals(8888,t.amount);assertFalse(t.pending);}
    @Test public void refund(){Trade t=parse("退款成功 12.30元，原价 100.00元");assertEquals("refund",t.kind);assertEquals(1230,t.amount);assertFalse(t.pending);}
    @Test public void personal(){assertNull(Trade.parse("微信","朋友","付款成功 500元","通知",1));}
    @Test public void failed(){for(String s:new String[]{"交易失败 3元","退款中 15元","验证码 102030，请勿泄露","交易关闭 支付成功 13元","待支付 6元","即将扣款 21元"})assertNull(s,parse(s));}
    @Test public void page(){Trade t=Trade.parse("支付宝","","支付成功\n¥29.90\n收款方\n小食堂\n完成","页面",1);assertEquals(2990,t.amount);assertEquals("小食堂",t.name);assertFalse(t.pending);}
    @Test public void details(){assertNull(Trade.parse("微信","","账单详情\n支付成功\n¥9.00\n完成","页面",1));}
    @Test public void partial(){assertTrue(parse("支付成功").pending);}
    @Test public void retained(){assertTrue(Backup.old("Piaojia-auto-"+LocalDate.now().minusDays(14)+".pjb",14));assertFalse(Backup.old("Piaojia-auto-"+LocalDate.now().minusDays(13)+".pjb",14));assertFalse(Backup.old("私人文件.pjb",14));}
    @Test public void crypt()throws Exception{
        JSONObject a=new JSONObject().put("cfg",new JSONObject().put("user","小满")).put("version",1).put("rows",new JSONArray());
        byte[] b=Vault.seal("test-example-123",a);assertEquals("小满",Vault.unpack("test-example-123",b).getJSONObject("cfg").getString("user"));
        try{Vault.unpack("wrong-password",b);fail();}catch(javax.crypto.AEADBadTagException ok){}
        b[b.length-1]^=1;try{Vault.unpack("test-example-123",b);fail();}catch(javax.crypto.AEADBadTagException ok){}
    }
    @Test public void monthly()throws Exception{
        JSONObject s=new JSONObject().put("start","2026-01-31").put("cycle","month");
        assertEquals(LocalDate.parse("2026-02-28"),Maintenance.next(s,LocalDate.parse("2026-02-01")));
        assertEquals(LocalDate.parse("2026-03-31"),Maintenance.next(s,LocalDate.parse("2026-03-01")));
    }

    @Test public void samePaymentTwoChannels(){
        assertEquals(Match.Decision.MERGE,Match.compare("","",true,false,true,false,true,6000));
        assertEquals(Match.Decision.REVIEW,Match.compare("","",true,false,false,false,true,5000));
    }
    @Test public void consecutivePayments(){
        assertEquals(Match.Decision.DISTINCT,Match.compare("123","456",true,false,true,false,true,2000));
        assertEquals(Match.Decision.REVIEW,Match.compare("","",true,true,true,false,true,2000));
        assertEquals(Match.Decision.DISTINCT,Match.compare("","",false,false,true,false,true,15000));
    }
    @Test public void payee(){Trade t=parse("向蜜雪冰城付款6.00元，付款成功");assertEquals("蜜雪冰城",t.name);assertEquals(600,t.amount);}
    @Test public void gifts(){Trade t=parse("已收到转账 12.00元");assertEquals("in",t.kind);assertFalse(t.pending);}

    @Test public void merchantAboveTheAmount(){
        Trade notice=parse("已支付¥1.00");
        Trade page=Trade.parse("微信","","支付成功\n示例深度求索\n￥1.00\n完成","页面",2500);
        assertEquals("微信支付",notice.name);assertEquals("示例深度求索",page.name);
        assertEquals("AI",page.cat);assertEquals(notice.amount,page.amount);
        assertEquals(Match.Decision.MERGE,Match.compare("","",true,false,false,true,true,page.time-notice.time));
    }
    @Test public void productIsNotMerchant(){
        assertEquals("青禾售货机",parse("已支付7.25元\n商品说明：先购后付\n扣费服务：青禾售货机").name);
        assertEquals("示例深度求索",parse("付款成功 1.00元，商品说明：充值，商户名称：示例深度求索").name);
    }
    @Test public void providersStaySeparate()throws Exception{
        JSONObject root=Providers.parse("{\"url\":\"https://example.org/v1\",\"key\":\"fake\",\"model\":\"test\"}");
        JSONObject legacy=Providers.active(root);
        assertFalse(Providers.describe(legacy).has("key"));
        assertTrue(Providers.bound(legacy,Providers.describe(legacy)));
        assertFalse(Providers.bound(legacy,Providers.describe(legacy).put("url","https://example.com/v1")));
        assertFalse(Providers.bound(legacy,Providers.describe(legacy).put("id","another")));
        java.util.Set<String> models=new java.util.LinkedHashSet<>();
        Providers.collect(new JSONObject("{\"models\":[{\"name\":\"models/chat\",\"supportedGenerationMethods\":[\"generateContent\"]},{\"name\":\"models/vec\",\"supportedGenerationMethods\":[\"embedContent\"]}]}"),models);
        Providers.collect(new JSONObject("{\"data\":[{\"id\":\"chat\"},{\"id\":\"a/b\"}]}"),models);
        assertArrayEquals(new String[]{"chat","a/b"},models.toArray(new String[0]));
    }
}
