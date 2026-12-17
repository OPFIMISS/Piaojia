package cn.piaojia.book;

import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONObject;
import java.util.*;
import java.time.*;
import org.json.JSONArray;

public class ReceiptTest {
    @Test public void partialPageNeedsAnExistingNotification(){
        String page="微信支付\n示例深度求索\n￥\n1\n.\n00\n完成";
        assertNull(Trade.parse("微信","",page,"页面",123));
        assertEquals("示例深度求索",PaymentPage.counterparty(page,100,false));
        assertEquals("",PaymentPage.counterparty(page,200,false));
        assertEquals("示例深度求索",PaymentPage.counterparty("示例深度求索\n1.00\n完成",100,false));
    }
    @Test public void mergedDescriptionsAndDetailButtons(){
        for(String body:new String[]{
                "支付成功，示例深度求索，¥1.00，完成",
                "微信支付\n支付成功\n示例深度求索\n￥1.00\n查看账单详情\n完成",
                "支付成功\n收款方名称：示例深度求索\n1.00元\n返回商家",
                "支付成功\n示例深度求索\n¥1.00\n账单详情\n完成"}){
            Trade t=Trade.parse("微信","",body,"页面",1000);
            assertNotNull(body,t);assertEquals(body,"示例深度求索",t.name);
            assertEquals(100,t.amount);assertEquals("AI",t.cat);
        }
    }
    @Test public void noGuessOrHistoricalPayment(){
        for(String s:new String[]{"支付成功\n¥1.00\n完成","账单详情\n示例深度求索\n¥1.00\n完成",
                "我家小店\n¥1.00\n支付密码\n完成","示例深度求索\n¥1.00\n¥6.00\n完成",
                "示例深度求索\n¥1.00\n付款失败\n完成","普通聊天\n¥1.00",
                "微信支付\n已支付¥1.00\n小窗打开\n完成","微信支付\n商户单号:888888888\n¥1.00\n完成"}){
            assertEquals(s,"",PaymentPage.counterparty(s,100,false));
        }
    }
    @Test public void optInWindowGate(){
        assertTrue(PaymentPage.resultClass("com.tencent.mm.plugin.wallet_core.ui.WalletOrderInfoNewUI"));
        assertFalse(PaymentPage.resultClass("com.tencent.mm.ui.LauncherUI"));
        assertFalse(PaymentPage.canReadWindow("我的聊天\n1.00",false,100));
        assertFalse(PaymentPage.canReadWindow("请输入支付密码",true,100));
        assertFalse(PaymentPage.canReadWindow("支付成功\n¥2.00\n完成",true,100));
        assertTrue(PaymentPage.canReadWindow("支付成功\n¥1.00\n完成",false,100));
        assertTrue(PaymentPage.canReadWindow("微信支付\n¥1.00\n完成",false,100));
        assertFalse(PaymentPage.canReadWindow("微信支付\n聊天信息\n¥1.00\n完成",false,100));
        assertFalse(PaymentPage.canReadWindow("微信支付\n小窗打开\n¥1.00\n完成",false,100));
    }
    @Test public void resultBeforeNotification(){
        String s="微信支付\n示例深度求索\n¥1.00\n完成";
        PaymentPage.Hint early=PaymentPage.beforeNotice("wx",s,false,5000);
        assertNotNull(early);
        assertEquals("示例深度求索",early.name);
        assertTrue(early.matches("wx",100,6100,6200));
        assertFalse(early.matches("ali",100,6100,6200));
        assertFalse(early.matches("wx",200,6100,6200));
        assertFalse(early.matches("wx",100,9100,9200));
        assertNull(PaymentPage.beforeNotice("wx","聊天内容\n¥1.00\n完成",false,5000));
        assertNull(PaymentPage.beforeNotice("wx",s+"\n¥2.00",true,5000));
        assertNull(PaymentPage.beforeNotice("wx","账单详情\n"+s,true,5000));
    }
    @Test public void preserveCorrections()throws Exception{
        JSONObject row=new JSONObject().put("n","微信支付").put("channel","微信").put("amt",100).put("t",10000)
          .put("kind","out").put("src","通知").put("state","posted");
        assertTrue(Match.canFill(row,"微信",100,"示例深度求索",13000));
        assertFalse(Match.canFill(row,"微信",100,"示例深度求索",27000));
        assertFalse(Match.canFill(row,"微信",200,"示例深度求索",13000));
        assertFalse(Match.canFill(row.put("manual",true),"微信",100,"示例深度求索",13000));
        assertFalse(Match.canFill(row.put("manual",false).put("deleted",true),"微信",100,"示例深度求索",13000));
    }
    @Test public void paidEarlyAndVariablePlansSkipOnlyTheirPeriod(){
        LocalDate today=LocalDate.of(2026,2,28);
        JSONObject plan=Book.json("id","water","start","2026-01-31","cycle","month","amt",0,"n","水费");
        JSONObject bill=Book.json("kind","out","t",0,"amt",4180,"planId","water","planDue","2026-02-28");
        JSONArray rows=new JSONArray().put(bill);
        assertEquals(LocalDate.of(2026,3,31),new Maintenance.Payments(rows).nextDue(plan,today));
        Book.put(bill,"state","review");
        assertEquals(today,new Maintenance.Payments(rows).nextDue(plan,today));
    }
    @Test public void samePaymentCannotSettleTwoPlans(){
        LocalDate today=LocalDate.of(2026,8,22);
        JSONObject plan=Book.json("id","A","start",today.toString(),"cycle","month","amt",5900,"n","中国电信");
        JSONObject bill=Book.json("kind","out","t",today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),"amt",5900,"n","中国电信");
        Maintenance.Payments payments=new Maintenance.Payments(new JSONArray().put(bill));
        assertEquals(today.plusMonths(1),payments.nextDue(plan,today));
        assertEquals(today,payments.nextDue(Book.put(plan,"id","B"),today));
    }
    @Test public void maskedShopAndPaymentWindow(){
        String page="支付成功\n早餐粥铺（**林）\n￥\n4\n.\n00\n完成";
        Trade row=Trade.parse("微信","",page,"页面",1000);
        assertNotNull(row);
        assertEquals("早餐粥铺",row.name);assertEquals(400,row.amount);assertEquals("餐饮",row.cat);
        assertEquals("早餐粥铺",PaymentPage.counterparty(page,400,false));
        assertEquals("早餐粥铺(滨江店)",Trade.cleanName("早餐粥铺(滨江店)"));
        assertEquals("",Trade.cleanName("**林"));
        assertEquals("早餐粥铺",Trade.parse("微信","微信支付","已支付4.00元给早餐粥铺（**林）","通知",1200).name);
        assertEquals("早餐粥铺",Trade.parse("微信","微信支付","早餐粥铺（**林）\n已支付4.00元","通知",1200).name);
        assertTrue(PaymentPage.canReadWindow("支付成功\n完成",false,400));
        assertFalse(PaymentPage.canReadWindow("支付成功\n完成",false,0));
        assertFalse(PaymentPage.canReadWindow("支付成功\n聊天信息\n完成",false,400));
        assertFalse(PaymentPage.canReadWindow("支付成功\n¥4.01\n完成",true,400));
        assertFalse(PaymentPage.canReadWindow("完成",false,400));
        assertTrue(PaymentPage.successPanel("支付成功\n完成"));
    }
    private static LocalOcr.Line line(int x,int y,int w,int h,String s){
        LocalOcr.Line l=new LocalOcr.Line(x,y-h/2,x+w,y+h/2);l.score=.96f;l.min=.8f;l.text=s;return l;
    }
    @Test public void statusSpeedAndSplitGlyphsAreNotAnotherPayment(){
        List<LocalOcr.Line> visible=new ArrayList<>(Arrays.asList(
            line(611,37,41,23,"0.27"),line(613,54,38,19,"KB/s"),line(495,166,177,47,"支付成功"),
            line(369,615,182,45,"早餐粥铺"),line(561,616,137,44,"（**林）"),
            line(365,802,55,83,"￥"),line(440,803,268,123,"4.00")));
        assertEquals("早餐粥铺",VisualReceipt.visualName(visible,1080,400));
        assertEquals("",VisualReceipt.visualName(visible,1080,401));
        visible.add(line(356,948,331,95,"¥8.00"));
        assertEquals("",VisualReceipt.visualName(visible,1080,400));
    }

    @Test public void earlyHintsRequireACompleteRecentDebit(){
        String panel="支付成功\n海风网络科技\n¥7.92\n完成";
        assertTrue(PaymentPage.canReadAhead(panel,false));
        assertFalse(PaymentPage.canReadAhead("支付成功\n完成",false));
        assertTrue(PaymentPage.canReadAhead("支付成功\n完成",true));
        assertTrue(PaymentPage.canReadAhead("完成",true));
        assertFalse(PaymentPage.canReadAhead("完成",false));
        assertTrue(PaymentPage.resultResource("com.example:id/wallet_pay_result_content"));
        assertFalse(PaymentPage.resultResource("com.example:id/chat_message"));
        for(String raw:new String[]{"支付成功\n¥7.92","已收款\n¥7.92\n完成",panel+"\n¥6.00",panel+"\n聊天信息",panel+"\n等待付款",panel+"\n退款成功"})
            assertFalse(raw,PaymentPage.canReadAhead(raw,true));
        PaymentPage.Hint hint=PaymentPage.beforeNotice("wx",panel,false,1000);
        assertNotNull(hint);assertEquals("海风网络科技",hint.name);
        assertTrue(hint.matches("wx",792,1010,1050));
        assertFalse(hint.matches("ali",792,1010,1050));
        assertFalse(hint.matches("wx",792,1010,5300));
        assertEquals(hint.name,Trade.parse("微信","微信支付","海风网络科技\n已支付7.92元","通知",1000).name);
    }
    @Test public void visualHintCannotCreateAChargeOrGuessTheAmount(){
        List<LocalOcr.Line> lines=new ArrayList<>(Arrays.asList(
            line(620,35,54,20,"2.14"),line(445,166,190,48,"支付成功"),
            line(396,423,288,48,"海风网络科技"),line(385,558,310,99,"¥7.92")));
        assertNull(VisualReceipt.read(lines,1080,0,false));
        VisualReceipt.Result hint=VisualReceipt.read(lines,1080,0,true);
        assertNotNull(hint);assertEquals("海风网络科技",hint.name);assertEquals(792,hint.amount);
        assertNull(VisualReceipt.read(lines,1080,793,true));
        lines.get(1).text="确认订单";assertNull(VisualReceipt.read(lines,1080,0,true));lines.get(1).text="支付成功";
        lines.get(3).disputed=true;assertNull(VisualReceipt.read(lines,1080,0,true));
        lines.get(3).disputed=false;
        lines.add(line(396,729,306,98,"¥8.60"));
        assertNull(VisualReceipt.read(lines,1080,0,true));
    }
}
