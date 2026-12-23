const pw=require(process.env.PLAYWRIGHT_CORE||'playwright-core')
const assert=require('node:assert/strict')
const path=require('path'),{pathToFileURL}=require('url')
;(async()=>{
const b=await pw.chromium.launch({executablePath:process.env.EDGE || 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'})
const p=await b.newPage({viewport:{width:1080,height:860},locale:'zh-CN'})
const errors=[]
p.on('pageerror',err=>errors.push(err.message))
await p.clock.setFixedTime(new Date(2027,0,3,12,0))
await p.goto(pathToFileURL(path.resolve('交付/票夹-4.5.0-交互预览.html')).href)
await p.waitForTimeout(480)
console.log(await p.evaluate(()=>[document.querySelector('.sketch-card')?.innerText,document.querySelectorAll('.bill').length]))
const periods=await p.evaluate(()=>{
 cfg.motion=0
 const base=Date.now(),rows=Array.from({length:16},(_,index)=>({id:'history-'+index,t:+offset(base,-index),kind:'out',src:'通知',channel:'微信',n:'示例书社',amt:500,cat:'学习',state:'posted'}))
 for(let index=0;index<5;index++)rows.push({...rows[0],id:'same-'+index,t:base-index-1})
 rows.push({...rows[0],id:'review',state:'review'},{...rows[0],id:'future',t:+offset(base,1)})
 data=rows.sort((first,second)=>second.t-first.t);draw()
 const snapshot=()=>[$$('.history-day',page).length,$$('.history-day .bill',page).length,$$('.history-day',page).at(-1)?.dataset.day]
 const home=snapshot()
 jump(1)
 const calendar=snapshot()
 action('date','2026-12-31')
 const selected=snapshot()
 action('searchMonth')
 const dates=[val('from'),val('until')]
 closePanel();detail('history-0')
 $('[data-a=recognitionLog]',layer).click()
 const log=activeSheet
 window.back()
 return {home,calendar,selected,dates,log,back:activeSheet}
})
assert.deepEqual(periods,{home:[7,12,'2026-12-28'],calendar:[14,19,'2026-12-21'],selected:[13,13,'2026-12-19'],dates:['2026-12-01','2026-12-31'],log:'recognitionLog',back:'detail'})
await p.locator('button[data-demo="seed"]').click({timeout:2500})
const merged=await p.evaluate(()=>{
 const original={id:'debit',n:'微信支付',t:+new Date(2027,0,3,17,0,42),src:'通知',kind:'out',channel:'微信',amt:200,cat:'出行',categoryChosen:true,account:'银行卡',state:'posted',note:'保留备注'}
 const scan=(name,time)=>({type:'image',width:1080,lines:['微信支付','支付成功',name,'¥2.00',time,'完成'].map((value,i)=>({parts:[value],y:200+80*i,h:42}))})
 commit([original])
 const size=data.length
 readImport({docs:[scan('巷口粥铺','17:00')]})
 const saved=findRow(original.id)
 const unchanged=saved.t===original.t&&saved.amt===original.amt&&saved.account===original.account&&saved.note===original.note&&saved.cat===original.cat
 readImport({docs:[scan('巷口粥铺','支付时间：17.00')]})
 const skipped=data.length===size&&!incoming.length
 readImport({docs:[scan('另一家店','今天 17:00')]})
 const guarded=data.length===size&&findRow(original.id).n===saved.n&&!incoming[0]?.checked
 closePanel()
 return {name:saved.n,unchanged,skipped,guarded}
})
assert.deepEqual(merged,{name:'巷口粥铺',unchanged:true,skipped:true,guarded:true})
const correction=await p.evaluate(()=>{
 const original={id:'service',n:'旧标题',t:+new Date(2027,0,2,20,10),src:'通知',kind:'out',channel:'微信',account:'微信',
  amt:361,cat:'饮品',note:'保留备注',categoryChosen:true,backgroundDebit:true,state:'posted',merchantInferred:true}
 commit([original])
 const before=balance(accountByName('微信')),count=data.length
 const doc={type:'image',width:1080,lines:['微信支付','初夏零售','通过零钱扣款','¥3.61','扣费服务：初夏零售','扣费内容：先购后付'].map((s,i)=>({parts:[s],y:180+i*84,h:44}))}
 detail(original.id)
 const link=!!$('[data-a=fillPhoto]',layer)
 readImport({target:original.id,docs:[doc]})
 const waiting=activeSheet==='fillMerchant'&&findRow(original.id).n===original.n&&val('payeeName')==='初夏零售'
 savePayee()
 const after=findRow(original.id)
 commit([{...original,id:'other',t:+new Date(2027,0,3,9,15),n:'OTHER'}])
 readImport({docs:[{...doc,lines:[{parts:['今天 09:15'],y:110,h:44},...doc.lines]}]})
 const offered=activeSheet==='fillMerchant'&&merchantPick?.target?.id==='other'&&findRow('other').n==='OTHER'
 clearScans();closePanel()
 commit([{...findRow('other'),deleted:true}])
 return {link,waiting,offered,name:after.n,kept:after.manual&&after.cat===original.cat&&after.t===original.t&&after.amt===original.amt&&
  after.note===original.note&&data.length===count&&balance(accountByName('微信'))===before}
})
assert.deepEqual(correction,{link:true,waiting:true,offered:true,name:'初夏零售',kept:true})
await p.locator('button[data-demo="pig"]').click({timeout:2500})
const diary=await p.evaluate(()=>{
 const before=JSON.stringify(data)
 drawPig()
 const first=pigToday()
 drawPig()
 const same=first===pigToday()
 pigTickets(first)
 const id=$('[data-a=stampBill]',layer).dataset.v
 stampBill(id)
 const marked=cfg.pigStamps[id]===first&&!!$('[data-a=unstampBill]',layer)
 stampBill(id,true)
 const clean=cfg.pigStamps[id]===undefined&&JSON.stringify(data)===before
 closePanel()
 return {same,marked,clean,found:pigFound().length}
})
assert.deepEqual(diary,{same:true,marked:true,clean:true,found:1})
const pigCopy=await p.evaluate(async()=>{
 const picks=Object.fromEntries(piglets.filter(p=>['猪打lol','群友变成死猪了'].includes(p[0])).map(p=>[p[0],p.slice(1)]))
 cfg.pigDiary={days:{[today()]:0},found:{0:today()}}
 dailyPig()
 const card=await pigCardData(0)
 return {lol:picks['猪打lol'][0],group:picks['群友变成死猪了'][0],save:!!$('[data-a=pigSave]',layer),share:!!$('[data-a=pigShare]',layer),png:card.startsWith('data:image/png;base64,')}
})
assert.deepEqual(pigCopy,{lol:'这一局打完，先让眼睛歇一会儿。',group:'今天群里很安静，大家都睡着啦。',save:true,share:true,png:true})
const collection=await p.evaluate(async()=>{
 const names=['微信支付-ＱＱ 音乐会员','PayPal','拼多多','支付宝-淘宝','京东商城','铁路 12306','订单812306789','腾讯视频']
 const matched=names.map(name=>merchantLogo(name)?.[0]||'')
 await Promise.all([...pigPhotos,...Object.values(brandURL)].map(src=>{const img=new Image();img.src=src;return img.decode()}))
 const original=cfg.pigDiary
 cfg.pigDiary={days:{},found:{0:'2026-10-01',23:'2026-10-02',127:'2026-10-03'}}
 dailyPig();pigBook()
 const found=$$('.pig-shelf button',layer).map(button=>+button.dataset.v)
 action('pigBookFilter','all');action('pigPage','3')
 const last=+$('.pig-shelf button',layer).dataset.v
 viewPig(last);window.back()
 const restored=pigBookPage
 cfg.pigDiary=original;closePanel()
 return {matched,manual:merchantLogo('QQ音乐','taobao')[0],photos:new Set(pigPhotos).size,unique:new Set(piglets.map(entry=>entry[0])).size,found,last,restored}
})
assert.deepEqual(collection,{matched:['qqmusic','paypal','pinduoduo','taobao','jingdong','railway12306','','tencentvideo'],manual:'taobao',photos:346,unique:346,found:[127,23,0],last:127,restored:3})
await p.locator('button[data-demo="shops"]').click({timeout:2500})
assert.ok(await p.locator('#shop-results .shop-row').count()>0)
await p.evaluate(()=>closePanel())
await p.locator('button[data-demo="letter"]').click({timeout:2500})
await p.waitForTimeout(300)
console.log(await p.evaluate(()=>document.body.dataset.skin))
await p.locator('button[data-a="tab"][data-v="1"]').click({timeout:2500})
console.log(await p.locator('.day').count())
await p.locator('button[data-a="tab"][data-v="3"]').click({timeout:2500})
await p.locator('button[data-a="settings"]').click({timeout:2500})
await p.locator('#layer button[data-a="appearance"]').click({timeout:2500})
console.log(await p.locator('h2').innerText())
assert.deepEqual(errors,[])
await b.close()
})().catch(e=>{console.error(e);process.exit(1)})

