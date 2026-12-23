const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict')
const ctx=vm.createContext({console,crypto:require('node:crypto').webcrypto,window:{},document:{querySelector:()=>null}})
for(const f of ['base','accounts','recognition','merchants','imports','settings'])vm.runInContext(fs.readFileSync('app/src/main/assets/'+f+'.js','utf8'),ctx)
const parse=doc=>{ctx.doc=doc;return JSON.parse(vm.runInContext('JSON.stringify(ocrRows(doc))',ctx))}
vm.runInContext("cfg={...cfg,rules:{'XX水利':{kind:'out',cat:'居家',match:'contains'}}}",ctx)
assert.equal(vm.runInContext("autoCat('XX水利有限公司','out')",ctx),'居家')
assert.equal(vm.runInContext("autoCat('XX水利有限公司营业部','out')",ctx),'居家')
const input=lines=>({type:'image',width:1080,lines:lines.map((s,i)=>({parts:Array.isArray(s)?s:[s],y:150+i*76,h:44}))})
const bills=rows=>rows.map(r=>[r.n,r.amt])
const card=input(['微信支付',['扣费服务','上笔商户'],'查看订单详情','昨天 10:41',['SUNNY','初夏茶坊丨南湖店'],'使用零钱支付','¥8.46',['交易状态','支付成功，对方已收款'],'昨天 10:43',['扣费服务','后笔商户']])
card.lines[4].boxes=[{x:84,w:65,h:37,p:99,min:99},{x:170,w:340,h:44,p:97,min:83}]
const tea=parse(card)
assert.deepEqual(bills(tea),[['初夏茶坊|南湖店',846]])
assert.equal(tea[0].scan.issues.length,0)
assert.deepEqual(bills(parse(input(['微信支付','先享后付服务使用通知',['服务商家','上笔商户'],'查看服务使用详情','通过零钱扣款','¥3.61',['服务商家','初夏零售'],['扣费内容','先购后付']]))),[['初夏零售',361]])
for(const file of process.argv.slice(2)){
 const doc=JSON.parse(fs.readFileSync(file,'utf8')),rows=parse(doc)
 console.log(file,rows.map(r=>[r.n,r.amt,r.problem,new Date(r.t).toLocaleTimeString()]))
 assert.ok(rows.length>0,'Expected at least one receipt')
}
const detail=parse(input(['账单详情','示例平台','海风网络有限公司','-10.18','交易成功',['支付时间','2026-12-1821:43:27'],'付款方式',['商品说明','AB123456789'],['支付奖励','立即领取10积分'],['收款方全称','海风网络有限公司'],'账单管理']))
assert.deepEqual(bills(detail),[['海风网络有限公司',1018]])
assert.equal(detail[0].t,+new Date(2026,11,18,21,43,27))
assert.equal(detail[0].scan.hasClock,true)
ctx.detail=detail
assert.equal(vm.runInContext(`data=[{id:'m',n:'支付宝支付',amt:1018,kind:'out',channel:'支付宝',t:detail[0].t+8000,src:'页面',state:'posted'}];incoming=detail;screenshotPlan().matches.length`,ctx),1)
let replay=parse(input(['微信支付',['m','青禾售货机'],'通过零钱扣款','¥9.79','¥7.25','按时支付，记入微信支付分记录','账单详情',['扣费服务','青禾售货机'],['扣费内容','先购后付'],'查看订单详情','12:07','海风烤腿','使用零钱支付',['￥','8.00'],'账单详情']))
assert.equal(replay.length,2);assert.equal(replay[0].checked,false)
assert.deepEqual(bills(parse(input(['微信支付','蜜雪冰城  -6.00','12月15日 15:18','肯德基  -28.00','12月15日 12:17']))),[['蜜雪冰城',600],['肯德基',2800]])
assert.deepEqual(bills(parse(input(['微信支付','昨天 12:03','便利店','使用零钱支付','¥6.00','账单详情','12:33','面馆','使用零钱支付','¥6.00','账单详情']))),[['便利店',600],['面馆',600]])
assert.deepEqual(bills(parse(input(['微信支付','支付成功','示例深度求索','￥1.00','完成']))),[['示例深度求索',100]])
assert.deepEqual(bills(parse(input(['支付宝','付款成功','¥13.00','商户名称：椰子咖啡','实付金额：¥10.00','优惠3.00元','2026年12月15日 11:26']))),[['椰子咖啡',1000]])
const bank='【示例银行】',account='您尾号0000的卡12月16日19:02向支付宝-'
const messages=parse(input(['残缺公司支出3.00元，余额42.00元',bank+account+'青禾信息技','术有限公司支出0.','10元，可用余','额41.90元',bank+account+'青禾信息技术有限公司支出0.04元，余额41.86元',bank+account+'花房支出2.00元失败，余额41.86元']))
assert.deepEqual(bills(messages),[['青禾信息技术有限公司',10],['青禾信息技术有限公司',4]])
assert.equal(messages[0].t,messages[1].t)
assert.equal(messages[1].scan.mismatch,false)
assert.deepEqual(bills(parse(input([account+'7号铺支出3.00元，余额9.00元'+bank,account+'青禾支出1.00元，余额8.00元'+bank]))),[['7号铺',300],['青禾',100]])
assert.equal(parse(input([bank+'您尾号0000可用余额18.96元'])).length,0)
const dated=parse(input(['微信支付','支付成功','青禾','¥7.00','12月16日19:02','完成']))[0]
assert.equal(dated.n,'青禾')
assert.equal(new Date(dated.t).getHours(),19)
for(const details of [['付款方式：零钱','收款方：风铃书店'],['风铃书店（**林）','付款方：示例用户']]){
 const rows=parse(input(['微信支付','支付成功',details[0],'¥4.00',details[1],'完成']))
 assert.deepEqual(bills(rows),[['风铃书店',400]])
}
for(const caption of [[],['商品说明','台灯'],['付款方式：储蓄卡'],['商户单号：A0002222'],['（** 林）']]){
 const entry=parse(input(['微信支付','支付成功',...caption,'¥4.00','完成']))[0]
 assert.equal(entry.n,'未识别商户');assert.ok(entry.scan.issues.includes('商户'))
}
const conflict=parse(input(['微信支付','支付成功','¥4.00','收款方：暖炉','商户名称：青禾','完成']))[0]
assert.deepEqual(conflict.scan.choices,['暖炉','青禾']);assert.equal(conflict.checked,false)
const split=parse(input(['微信支付','支付成功','云帆书社','（**林）','¥','4','.','06','完成']))[0]
assert.equal(split.n,'云帆书社');assert.equal(split.amt,406);assert.ok(split.scan.issues.includes('金额'))
const outcome=vm.runInContext("("+function(){
 const columns=['交易时间','交易类型','交易对方','商品','收/支','金额(元)','当前状态','交易单号']
 const original=['2026-12-18 09:24:10','商户消费','风铃书店','月卡','支出','4.00','支付成功','ABC0000001']
 const row={id:'A',n:'微信支付',src:'通知',channel:'微信',kind:'out',amt:400,state:'posted',t:parseDate(original[0])+5000}
 const match=(bills,rows)=>{
  data=bills;incoming=sheetRows([columns,...rows]);checkIncoming()
  return [statementMatches().matches.length,incoming.filter(r=>r.checked).length]
 }
 return [
  match([row],[original]),
  match([row,{...row,id:'B'}],[original]),
  match([row],[original,original]),
  match([{...row,ref:'OTHER00001'}],[original]),
  match([{...row,ref:original[7],t:row.t-150000}],[original]),
  match([{...row,manual:true}],[original]),
  match([{...row,manual:true,n:'我改过的店名'}],[original]),
  match([row],[[...original.slice(0,2),'',...original.slice(3)]]),
  match([row],[[...original.slice(0,6),'支付失败',original[7]]]),
  match([{...row,t:row.t-72000}],[original])
 ]
}.toString()+")()",ctx)
assert.deepEqual(JSON.parse(JSON.stringify(outcome)),[[1,0],[0,0],[0,0],[0,0],[1,0],[0,0],[0,0],[0,0],[0,0],[1,0]])
const plans=vm.runInContext("("+function(){
 const bill={id:'A',n:'微信支付',amt:200,kind:'out',channel:'微信',t:parseDate(today()+' 17:00:42'),src:'通知',state:'posted'}
 const scan={...bill,n:'青禾书屋',src:'截图',t:parseDate(today()+' 17:00'),scan:{hasClock:true,issues:[]}}
 const test=(bills,rows)=>{
  data=bills;incoming=rows
  const {matches,blocked}=screenshotPlan()
  return [matches.length,blocked.size]
 }
 return [
  test([bill],[scan]),
  test([bill],[{...scan,channel:''}]),
  test([bill,{...bill,id:'B'}],[scan]),
  test([bill],[scan,{...scan,n:'另一家商户'}]),
  test([bill],[{...scan,channel:'支付宝'}]),
  test([bill],[{...scan,kind:'in'}]),
  test([bill],[{...scan,t:+offset(scan.t,-1)}]),
  test([bill],[{...scan,scan:{hasClock:true,issues:['商户']}}]),
  test([{...bill,manual:true}],[scan]),
  test([{...bill,bankNotice:true,channel:'银行卡',n:'银行卡支付'}],[scan]),
  test([bill],[{...scan,scan:{hasClock:false,issues:[]}}])
 ]
}.toString()+")()",ctx)
assert.deepEqual(JSON.parse(JSON.stringify(plans)),[[1,1],[1,1],[0,1],[0,2],[0,0],[0,0],[0,0],[0,1],[0,1],[1,1],[0,0]])
console.log('识别样例通过')
