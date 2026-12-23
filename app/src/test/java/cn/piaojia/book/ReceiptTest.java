package cn.piaojia.book;

import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONObject;
import java.util.*;
import java.time.*;
import org.json.JSONArray;

public class ReceiptTest {
    @Test public void onlyOfferAnUnpricedMerchantForConfirmation(){
        String name=PaymentPage.suggestion("支付成功\n海风书社(**林)\n完成").name;
        assertEquals("海风书社",name);
        assertEquals("青禾",PaymentPage.suggestion("支付成功\n收款方:青禾\n完成").name);
        for(String value:new String[]{"支付成功\n普通文案\n完成","账单详情\n支付成功\n收款方:青禾\n完成",
                "支付成功\n收款方:青禾\n¥5.00\n完成","支付成功\n收款方:青禾\n商家名称:青山\n完成"})
            assertEquals("",PaymentPage.suggestion(value).name);
        JSONObject row=Book.json("id","A","channel","微信","amt",400,"t",1000,"n","微信支付","state","posted","src","通知","kind","out");
        MerchantDraft.offer("A","微信",400,1000,name,2500);
        assertEquals("海风书社",MerchantDraft.forRow(row,3000));
        assertEquals("",MerchantDraft.forRow(Book.put(row,"amt",500),3100));
        assertEquals("",MerchantDraft.forRow(Book.put(row,"amt",400,"manual",true),3200));
        assertEquals("",MerchantDraft.forRow(Book.put(row,"manual",false),2500+MerchantDraft.LIFETIME));
    }
    @Test public void groupedTitleCannotTurnAnOrdinarySenderIntoAPayment(){
        assertEquals("微信支付",Trade.noticeTitle("微信","[2条]微信支付","","",""));
        assertEquals("微信支付",Trade.noticeTitle("微信","微信","微信支付","",""));
        assertEquals("微信支付",Trade.noticeTitle("微信","微信","","微信支付（2条消息）",""));
        assertEquals("班级群",Trade.noticeTitle("微信","班级群","微信支付","",""));
        assertEquals("微信",Trade.noticeTitle("微信","微信","普通用户","班级群",""));
        assertEquals("",Trade.unreadable("微信","班级群","已支付"));
        assertEquals("支付通知未提供可读正文",Trade.unreadable("微信","微信支付","通知内容已隐藏"));
        Trade debit=Trade.parse("微信","微信支付凭证","你已使用零钱向风铃书店付款4.00元","通知",2220);
        assertNotNull(debit);assertEquals("风铃书店",debit.name);assertEquals(400,debit.amount);
        assertFalse(debit.pending);
        assertFalse(Collections.disjoint(Arrays.asList(Match.noticeKeys("A",1100,1200,1050)),
                Arrays.asList(Match.noticeKeys("A",1300,1400,1050))));
        assertTrue(Collections.disjoint(Arrays.asList(Match.noticeKeys("A",1100,1200,1050)),
                Arrays.asList(Match.noticeKeys("A",1300,1400,1200))));
        assertNotNull(PaymentPage.beforeNotice("wx","支付成功\n风铃书店\n¥4.00",true,1000));
        assertNull(PaymentPage.beforeNotice("wx","支付成功\n风铃书店\n¥4.00",false,1000));
    }
    @Test public void paymentArrivesOneNodeAtATime(){
        PaymentPage.Fragments digits=new PaymentPage.Fragments();
        long tick=1000;
        for(String value:new String[]{"支付成功","商家头像","知夏商行","¥","4",".","0","6"})
            assertNull(value,digits.read("wx",12,value,true,tick+=100));
        PaymentPage.Hint resultWithCents=digits.read("wx",12,"完成",true,2000);
        assertNotNull(resultWithCents);assertEquals(406,resultWithCents.amount);assertEquals("知夏商行",resultWithCents.name);
        assertEquals("4元5分钟",PaymentPage.normalizeMoney("4元5分钟"));
        for(boolean known:new boolean[]{false,true}){
            PaymentPage.Fragments f=new PaymentPage.Fragments();
            assertNull(f.read("wx",17,"支付成功",known,1000));
            assertNull(f.read("wx",17,PaymentPage.canonical("海风书社（**林）"),known,1140));
            assertNull(f.read("wx",17,"¥4.00",known,1350));
            PaymentPage.Hint result=f.read("wx",17,"完成",known,1500);
            assertNotNull(result);
            assertEquals("海风书社",result.name);assertEquals(400,result.amount);
            assertTrue(result.matches("wx",400,1600,2000));
            assertFalse(result.matches("wx",401,1600,2000));
        }
        for(String[] parts:new String[][]{
                {"支付成功","商品说明","任意书名","¥4.00","完成"},
                {"支付成功","海风书社","云帆电台","¥4.00","完成"},
                {"支付成功","海风书社","已取消","¥4.00","完成"},
                {"支付成功","海风书社","聊天信息","¥4.00","完成"}}){
            PaymentPage.Fragments f=new PaymentPage.Fragments();
            long at=2000;
            for(String text:parts)assertNull(text,f.read("wx",17,text,true,at+=100));
        }
        assertEquals("海风书社",PaymentPage.counterparty("支付成功\n海风书社（**林）\n¥4.00",400,false));
        assertEquals("",PaymentPage.counterparty("账单详情\n支付成功\n海风书社（**林）\n¥4.00",400,false));
    }
    @Test public void aSeparateMaskNeverBecomesTheShop(){
        assertEquals("",Trade.cleanName("（**林）"));
        assertEquals("风铃书店2",Trade.cleanName("风铃书店2（**林）"));
        for(boolean known:new boolean[]{false,true}){
            for(String[] nodes:new String[][]{{"云帆书店","（**林）"},{"收款方","云帆书店"},
                    {"（**林）"},{"商品说明","云帆书店","（**林）"},{"付款方","云帆书店","（**林）"}}){
                PaymentPage.Fragments flow=new PaymentPage.Fragments();
                long now=1000;
                flow.read("wx",5,"支付成功",known,now);
                for(String value:nodes)flow.read("wx",5,value,known,now+=130);
                flow.read("wx",5,"¥4.00",known,now+=130);
                PaymentPage.Hint result=flow.read("wx",5,"完成",known,now+130);
                if(nodes.length==2){assertNotNull(result);assertEquals("云帆书店",result.name);}
                else assertNull(result);
            }
        }
    }
    @Test public void coldOcrCanOnlyFinishForAnAlreadyMatchingPayment(){
        PaymentPage.Hint picture=new PaymentPage.Hint("wx","海风书社",400,1000,true);
        assertFalse(picture.matches("wx",400,2000,6400));
        assertTrue(picture.finishesFor("wx",400,2000,6400));
        assertFalse(picture.finishesFor("ali",400,2000,6400));
        assertFalse(picture.finishesFor("wx",401,2000,6400));
        assertFalse(picture.finishesFor("wx",400,6000,6400));
        assertFalse(picture.finishesFor("wx",400,2000,17500));
        assertEquals(VisualReceipt.BLANK,VisualReceipt.analyze(Collections.emptyList(),1080,400,false).issue);
        assertEquals("图中金额与原账不符",VisualReceipt.analyze(List.of(line(380,740,320,90,"¥4.50")),1080,400,false).issue);
    }
    @Test public void spokenFractionIsNeverRoundedToWholeYuan(){
        for(String[] pair:new String[][]{{"4元00分","400"},{"4元5分","405"},{"4元5角","450"},{"4元6角9分","469"},{"4元35分","435"}}){
            String page="支付成功\n海风书社（**林）\n"+pair[0]+"\n完成";
            long amount=Long.parseLong(pair[1]);
            assertEquals(amount,Trade.parse("微信","",page,"页面",123).amount);
            assertEquals("海风书社",PaymentPage.counterparty(page,amount,false));
            assertEquals(amount,Trade.parse("微信","微信支付","已支付"+pair[0]+"给海风书社","通知",123).amount);
        }
    }
    @Test public void sameDebitInDifferentNotificationLayouts(){
        for(String[] notice:new String[][]{
                {"微信支付 · 晨风电台","已支付12.00元"},
                {"微信支付","晨风电台\n支付成功\n¥12.00"},
                {"微信支付","晨风电台，使用零钱支付12.00元"},
                {"微信支付","已支付12.00元\n收款方：晨风电台"},
                {"微信支付","晨风电台\n使用零钱支付¥12.00\n查看账单"}}){
            Trade trade=Trade.parse("微信",notice[0],notice[1],"通知",1000);
            assertNotNull(trade);assertEquals(1200,trade.amount);assertEquals("晨风电台",trade.name);assertFalse(trade.pending);
        }
        assertEquals("云帆书社",Trade.parse("支付宝","云帆书社","付款成功 ¥12.00","通知",1000).name);
        assertEquals("云帆书社",Payee.supplemental("微信支付","云帆书社",1200,true).name);
        assertEquals("",Payee.supplemental("微信支付","已支付25.00元给云帆书社",1200,false).name);
        for(String text:new String[]{"商品说明：演出会员","商户单号：A90001234","领取积分","收款方：青禾\n商户名称：云帆书社","商户名称：青禾…"}){
            assertEquals(text,"微信支付",Trade.parse("微信","微信支付","已支付12.00元\n"+text,"通知",1000).name);
        }
        assertNull(Trade.parse("微信","聊天联系人","已支付12.00元给云帆书社","通知",1000));
    }
    @Test public void methodAndProductDoNotSupplyPayee(){
        for(String caption:new String[]{"付款方式：零钱","付款方式：储蓄卡","收款方式：余额","付款方：示例用户","商品说明\n听歌会员","备注：向青禾支付"}){
            Trade missing=Trade.parse("微信","微信支付",caption+"\n已支付12.00元","通知",123);
            assertEquals(caption,"微信支付",missing.name);
            Trade named=Trade.parse("微信","微信支付",caption+"\n已支付12.00元\n收款方名称：晨风电台","通知",123);
            assertEquals(caption,"晨风电台",named.name);
        }
        assertEquals("晨风电台",PaymentPage.counterparty("支付成功\n商品说明\n月卡\n¥12.00\n收款方:晨风电台\n付款方式:零钱\n支付时间:13:30\n完成",1200,true));
        assertEquals("",PaymentPage.counterparty("账单详情\n支付成功\n商家:青禾\n¥12.00\n支付时间:13:30\n完成",1200,true));
        assertTrue(PaymentPage.merchantResource("test.app:id/pay_result_merchant_name"));
        assertFalse(PaymentPage.merchantResource("test.app:id/pay_result_product_name"));
        assertFalse(PaymentPage.merchantResource("test.app:id/merchant_order_no"));
    }
    @Test public void updatedNoticeNeedsAnExactOriginal(){
        for(String message:new String[]{"你已向晨风电台支付12.00元","使用零钱支付12.00元给晨风电台"}){
            Trade direct=Trade.parse("微信","微信支付",message,"通知",1000);
            assertNotNull(direct);assertEquals("晨风电台",direct.name);
            assertEquals(1200,direct.amount);assertFalse(direct.pending);
        }
        Trade trade=Trade.parse("微信","微信支付","已支付12.00元给晨风电台","通知",2500);
        trade.noticeKeys=Match.noticeKeys("notice",1000,2500);
        List<String> original=Arrays.asList(trade.noticeKeys);
        assertFalse(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("notice",1000,1100))));
        assertFalse(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("notice",2300,2500))));
        assertFalse(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("notice",0,2500))));
        assertTrue(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("notice",2500,2700))));
        assertTrue(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("another",1000,2500))));
        assertTrue(Collections.disjoint(original,Arrays.asList(Match.noticeKeys("notice",1000,18000))));
        JSONObject row=Book.json("t",1100,"channel","微信","amt",1200,"kind","out","ref","A00123");
        assertTrue(Match.noticeUpdate(row,trade));
        trade.ref="B00123";assertFalse(Match.noticeUpdate(row,trade));
        trade.ref="";trade.amount=1201;assertFalse(Match.noticeUpdate(row,trade));
        trade.amount=1200;trade.time=25000;assertFalse(Match.noticeUpdate(row,trade));
        Trade extra=Trade.supplement("微信","微信支付","收款方：青禾",3100);
        assertTrue(extra.supplementOnly);assertEquals(0,extra.amount);
        Book.put(row,"state","posted");
        assertFalse(Match.noticeUpdate(row,extra));
        extra.noticeKeys=trade.noticeKeys;
        assertTrue(Match.noticeUpdate(row,extra));
        assertFalse(Match.noticeUpdate(Book.put(row,"state","review"),extra));
        assertNull(Trade.supplement("微信","朋友","收款方：青禾",3100));
        assertNull(Trade.supplement("微信","微信支付","收款方：青禾\n退款成功",3100));
        assertNull(Trade.supplement("微信","微信支付","商品说明：会员月卡",3100));
    }
    @Test public void fragmentsRequireOneLiveSuccessfulWindow(){
        PaymentPage.Fragments parts=new PaymentPage.Fragments();
        assertNull(parts.read("wx",5,"支付成功\n商户名称:海风书社",true,1000));
        assertNull(parts.read("wx",5,"¥2.90",true,1200));
        PaymentPage.Hint paired=parts.read("wx",5,"完成",true,1350);
        assertNotNull(paired);assertEquals("海风书社",paired.name);assertEquals(290,paired.amount);
        for(String boundary:new String[]{"支付密码","聊天信息","退款成功","确认支付","¥9.90","收款方:其他商户"}){
            parts.reset();parts.read("wx",5,"支付成功\n收款方:海风书社\n¥2.90",true,1000);
            assertNull(parts.read("wx",5,boundary,true,1150));
            assertNull(parts.read("wx",5,"¥2.90\n完成",true,1300));
        }
        parts.read("wx",5,"支付成功\n收款方:海风书社",true,2000);
        assertNull(parts.read("wx",6,"¥2.90\n完成",true,2200));
        parts.read("wx",6,"支付成功\n收款方:海风书社",true,3000);
        assertNull(parts.read("ali",6,"¥2.90\n完成",true,3100));
        parts.read("wx",5,"支付成功\n收款方:海风书社",true,4000);
        assertNull(parts.read("wx",5,"¥2.90\n完成",true,6000));
    }
    @Test public void localDiagnosticsBoundedAndCopyOmitsIdentifiers(){
        JSONArray events=new JSONArray();
        for(int index=0;index<104;index++)RecognitionLog.append(events,"private-id-"+index,"微信","页面","未补全",1000+index);
        assertEquals(100,events.length());
        assertEquals("#1 微信 · 页面 · 未补全",RecognitionLog.report(events,"private-id-103"));
        assertEquals("",RecognitionLog.report(events,"private-id-0"));
        assertFalse(RecognitionLog.report(events,"").contains("private-id"));
    }
    @Test public void noticeNeedsOneClearMerchant(){
        assertEquals("青禾",Trade.parse("微信","微信支付","青禾\n使用零钱支付¥6.00\n查看账单","通知",123).name);
        assertEquals("微信支付",Trade.parse("微信","微信支付","青禾\n使用零钱支付¥6.00\n海风","通知",123).name);
        assertEquals("微信支付",Trade.parse("微信","微信支付","使用零钱支付¥6.00\n领取优惠","通知",123).name);
    }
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
    @Test public void separatePayeeAndRewardFromPayment(){
        String text="支付成功\n海风网络有限公司\n¥10.18\n花呗分期\n完成\n奖励金\n¥2.00";
        Trade trade=Trade.parse("支付宝","",text,"页面",1000);
        assertEquals(1018,trade.amount);assertFalse(trade.pending);
        assertEquals("海风网络有限公司",trade.name);
        String fields="\n收款方全称\n海风网络有限公司\n商户简称:海风书屋";
        assertEquals(trade.name,PaymentPage.counterparty(text+fields,1018,true));
        assertEquals("",PaymentPage.counterparty(text+fields+"\n收款方:另一家店",1018,true));
        List<LocalOcr.Line> rows=new ArrayList<>(List.of(line(400,160,260,54,"支付成功"),
                line(420,310,240,52,"海风书屋"),line(380,436,330,105,"¥10.18"),
                line(400,551,280,45,"花呗分期"),line(90,665,190,44,"收款方全称"),
                line(369,665,431,45,"海风网络有限公司"),line(98,825,145,46,"奖励金"),line(490,826,112,44,"¥2.00")));
        assertEquals(trade.name,VisualReceipt.visualName(rows,1080,1018));
        assertEquals("",VisualReceipt.visualName(rows,1080,200));
        rows.add(line(409,985,280,82,"¥6.60"));
        assertEquals("",VisualReceipt.visualName(rows,1080,1018));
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

    @Test public void cardTitleWinsOverWordmarkAndOtherCards(){
        assertTrue(Trade.paymentLine("使用零钱支付"));
        assertFalse(Trade.paymentLine("交易状态 支付成功，对方已收款"));
        Trade paid=Trade.parse("微信","微信支付","初夏茶坊 | 南湖店\n使用零钱支付\n¥8.46\n交易状态 支付成功，对方已收款","通知",1000);
        assertNotNull(paid);assertFalse(paid.pending);assertEquals("初夏茶坊|南湖店",paid.name);
        List<LocalOcr.Line> rows=new ArrayList<>(List.of(
                line(78,113,69,29,"SUNNY"),line(159,112,301,44,"初夏茶坊｜南湖店"),
                line(380,312,240,44,"使用零钱支付"),line(370,424,260,91,"¥8.46"),
                line(294,602,395,39,"支付成功，对方已收款")));
        assertEquals("初夏茶坊|南湖店",VisualReceipt.visualName(rows,1000,846));
        rows.get(1).disputed=true;
        assertEquals("",VisualReceipt.visualName(rows,1000,846));
        rows.remove(1);
        assertEquals("",VisualReceipt.visualName(rows,1000,846));
        rows.add(line(158,112,200,44,"North Cafe"));
        assertEquals("North Cafe",VisualReceipt.visualName(rows,1000,846));
        rows.add(line(406,87,165,32,"昨天 16:30"));
        assertEquals("",VisualReceipt.visualName(rows,1000,846));
    }
    @Test public void receiptFieldsMustBelongToThisCard(){
        List<LocalOcr.Line> rows=new ArrayList<>(List.of(
                line(80,138,170,44,"扣费服务"),line(320,138,190,44,"上笔商户"),
                line(150,282,217,44,"初夏零售"),line(383,482,234,44,"通过零钱扣款"),
                line(369,604,260,90,"¥3.61"),line(80,864,170,44,"扣费服务"),line(320,864,210,44,"初夏便利店")));
        assertEquals("初夏便利店",VisualReceipt.visualName(rows,1000,361));
        rows.add(line(80,938,170,44,"服务商家"));rows.add(line(320,938,210,44,"另一家店"));
        assertEquals("",VisualReceipt.visualName(rows,1000,361));
        assertEquals(Payee.branch("初夏茶坊丨南湖店"),Payee.branch("初夏茶坊 | 南湖店"));
        assertNotEquals(Payee.branch("初夏茶坊丨南湖店"),Payee.branch("初夏茶坊|北湖店"));
    }
    @Test public void serviceReceiptRejectsGoodsHistoryAndUnrelatedUpdates()throws Exception{
        String body="通过零钱扣款\n¥3.61\n扣费内容\n青柠汽水";
        Trade t=Trade.parse("微信","微信支付分",body,"通知",1000);
        assertNotNull(t);assertEquals("微信支付",t.name);
        assertEquals("微信支付",Trade.parse("微信","微信支付","已扣款3.61元\n青柠汽水","通知",1000).name);
        assertEquals("初夏零售",Trade.parse("微信","微信支付分","初夏零售\n"+body,"通知",1000).name);
        assertEquals("初夏零售",Trade.parse("微信","微信支付分",body+"\n服务商家：初夏零售","通知",1000).name);
        assertEquals("",Payee.withExtras(t,"微信支付","青柠汽水").name);
        assertEquals("初夏零售",Payee.withExtras(t,"微信支付","青柠汽水","扣费服务：初夏零售").name);
        assertNull(Trade.supplement("微信","微信支付分","服务使用通知\n服务商家：初夏零售",1200));
        assertNull(Trade.parse("微信","微信支付分","先享后付服务使用通知\n服务商家：初夏零售\n付款方式：优先从零钱自动支付","通知",1000));
        String receipt="微信支付分\n"+body+"\n扣费服务\n初夏零售";
        assertEquals("初夏零售",PaymentPage.debitRecipient(receipt,361,false));
        assertEquals("",PaymentPage.debitRecipient(receipt,362,false));
        assertEquals("",PaymentPage.debitRecipient("昨天 15:30\n"+receipt,361,true));
        assertEquals("",PaymentPage.debitRecipient(receipt+"\n聊天信息",361,true));
        Trade update=Trade.supplement("微信","微信支付分扣费通知","扣费服务:初夏零售\n金额:¥3.61",1200);
        assertNotNull(update);update.noticeKeys=Match.noticeKeys("key",1000,1200);
        org.json.JSONObject row=Book.json("n","旧标题","merchantInferred",true,"kind","out","t",1000,"channel","微信","state","posted","amt",361);
        assertTrue(Match.canRefine(row,update));
        assertFalse(Match.canRefine(row.put("amt",391),update));
        assertFalse(Match.canRefine(row.put("amt",361).put("manual",true),update));
        assertFalse(Match.canRefine(row.put("manual",false).put("merchantInferred",false),update));
    }
    @Test public void serviceBeforeChargeNeedsSharedOrderForAutomaticAssignment(){
        ServiceNotice.clear();
        String opening="「先享后付」服务使用通知\n服务商家：南湖零售\n先享服务：先选购后付款";
        String debit="通过零钱扣款¥3.61";
        String ref="\n服务订单号：AX11223344";
        assertFalse(ServiceNotice.remember("微信","普通联系人",opening,1000));
        assertTrue(ServiceNotice.remember("微信","微信支付分",opening+ref,1000));
        Trade charge=Trade.parse("微信","微信支付",debit+ref,"通知",2000);
        ServiceNotice.match(charge,"微信支付",debit+ref);
        assertTrue(charge.serviceMatched);assertEquals("南湖零售",charge.name);
        assertTrue(ServiceNotice.remember("微信","微信支付分",opening,3000));
        charge=Trade.parse("微信","微信支付",debit,"通知",4000);
        ServiceNotice.match(charge,"微信支付",debit);
        assertEquals("微信支付",charge.name);assertEquals("南湖零售",charge.serviceCandidate);
        assertTrue(ServiceNotice.remember("微信","微信支付分",opening+ref,5000));
        charge=Trade.parse("微信","微信支付",debit,"通知",6000);
        ServiceNotice.match(charge,"微信支付",debit+"\n服务订单号：AX11223345");
        assertEquals("",charge.serviceCandidate);assertEquals("微信支付",charge.name);
        charge.time+=ServiceNotice.TTL;ServiceNotice.match(charge,"微信支付",debit+ref);
        assertEquals("微信支付",charge.name);assertEquals("",charge.serviceCandidate);
        ServiceNotice.clear();
    }
    @Test public void customDrawnResultCardUsesAppTitleAfterEmptyAccessibility(){
        List<LocalOcr.Line> lines=new ArrayList<>(Arrays.asList(
                line(157,84,107,44,"拼多多"),
                line(386,281,222,40,"使用零钱支付"),
                line(361,399,266,94,"￥4.32"),
                line(412,519,170,39,"交易详情>"),
                line(158,719,324,33,"开启0元下单先用后付"),
                line(184,894,162,46,"我的账单")));
        VisualReceipt.Result result=VisualReceipt.read(lines,994,432,false);
        assertNotNull(result);
        assertEquals("拼多多",result.name);
        assertEquals(432,result.amount);
        assertTrue(PaymentPage.canReadWindow("",false,432));
    }
}
