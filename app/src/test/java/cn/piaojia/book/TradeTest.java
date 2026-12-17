package cn.piaojia.book;
import org.junit.*;
import static org.junit.Assert.*;
import org.json.*;
import java.time.*;
public class TradeTest {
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
