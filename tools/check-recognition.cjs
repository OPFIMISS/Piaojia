const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict')
const ctx=vm.createContext({console,crypto:require('node:crypto').webcrypto,window:{},document:{querySelector:()=>null}})
for(const f of ['base','recognition','imports'])vm.runInContext(fs.readFileSync('app/src/main/assets/'+f+'.js','utf8'),ctx)
const parse=doc=>{ctx.doc=doc;return JSON.parse(vm.runInContext('JSON.stringify(ocrRows(doc))',ctx))}
const input=lines=>({type:'image',width:1080,lines:lines.map((s,i)=>({parts:Array.isArray(s)?s:[s],y:150+i*76,h:44}))})
const bills=rows=>rows.map(r=>[r.n,r.amt])
for(const file of process.argv.slice(2)){
 const doc=JSON.parse(fs.readFileSync(file,'utf8')),rows=parse(doc)
 console.log(file,rows.map(r=>[r.n,r.amt,r.problem,new Date(r.t).toLocaleTimeString()]))
 assert.ok(rows.length>0,'Expected at least one receipt')
}
let replay=parse(input(['微信支付',['m','青禾售货机'],'通过零钱扣款','¥9.79','¥7.25','按时支付，记入微信支付分记录','账单详情',['扣费服务','青禾售货机'],['扣费内容','先购后付'],'查看订单详情','12:07','海风烤腿','使用零钱支付',['￥','8.00'],'账单详情']))
assert.equal(replay.length,2);assert.equal(replay[0].checked,false)
assert.deepEqual(bills(parse(input(['微信支付','蜜雪冰城  -6.00','12月15日 15:18','肯德基  -28.00','12月15日 12:17']))),[['蜜雪冰城',600],['肯德基',2800]])
assert.deepEqual(bills(parse(input(['微信支付','昨天 12:03','便利店','使用零钱支付','¥6.00','账单详情','12:33','面馆','使用零钱支付','¥6.00','账单详情']))),[['便利店',600],['面馆',600]])
assert.deepEqual(bills(parse(input(['微信支付','支付成功','示例深度求索','￥1.00','完成']))),[['示例深度求索',100]])
assert.deepEqual(bills(parse(input(['支付宝','付款成功','¥13.00','商户名称：椰子咖啡','实付金额：¥10.00','优惠3.00元','2026年12月15日 11:26']))),[['椰子咖啡',1000]])
console.log('识别样例通过')
