// End-to-end in-memory ledger, without access to a personal Android database.
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path')
const pw=require(process.env.PLAYWRIGHT_CORE||'playwright-core')
;(async()=>{
 const browser=await pw.chromium.launch({executablePath:process.env.EDGE||'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'})
 try{
  const p=await browser.newPage({viewport:{width:375,height:812},locale:'zh-CN',isMobile:true,hasTouch:true})
  const errors=[]
  p.on('pageerror',e=>{errors.push(e.message);console.error(e.message)})
  await p.clock.setFixedTime(new Date(2026,11,19,16,2,17))
  await p.route('https://piaojia.local/**',route=>route.fulfill({path:path.join(__dirname,'../app/src/main/assets',new URL(route.request().url()).pathname)}))
  await p.goto('https://piaojia.local/index.html')
  const shot=async n=>{
   if(!process.argv.includes('--shots'))return
   fs.mkdirSync('build/ux4',{recursive:true})
   await p.screenshot({path:'build/ux4/'+n+'.png',animations:'disabled'})
  }
  const tap=selector=>p.locator(selector).first().tap({timeout:2400})
  await p.evaluate(()=>{
   const old={id:'old',n:'溪边书店',t:Date.now()-400000,src:'通知',amt:2600,cat:'学习',state:'posted',kind:'out',channel:'支付宝',account:'支付宝'}
   cfg.skin='sketch';cfg.theme='light';cfg.motion=0
   commit([old],true);draw()
  })
  assert.deepEqual(await p.evaluate(()=>['2026-12-19','2026-12-22','2027-01-01','2026-02-16','2026-02-17','2025-07-25'].map(d=>{
   const l=lunarInfo(dateOf(d));return [l.date,l.pillars,...l.events]
  }).map((v,i)=>!i?v:[v[0],...v.slice(2)])),[['冬月十一','庚子月 丁卯日'],['冬月十四','冬至'],['冬月廿四','元旦'],['腊月廿九','除夕'],['正月初一','春节'],['闰六月初一']])
  await tap('[data-a=account][data-v="1"]')
  await p.locator('[name=balance]').fill('20')
  await p.evaluate(()=>form('aliAccount').click())
  await shot('account')
  await tap('[data-a=saveAccount]')
  assert.deepEqual(await p.evaluate(()=>[balance(accountByName('支付宝')),cfg.aliAccount]),[2000,'支付宝'])
  const balances=await p.evaluate(()=>{
   const amounts=()=>['支付宝','银行卡'].map(n=>balance(accountByName(n)))
   const add=(id,method,t,extra={})=>{
    const r=candidate({n:'溪边小铺',amt:200,t,channel:'支付宝',method,src:'通知',...extra})
    r.id=id;commit([r]);return amounts()
   }
   account('1')
   const now=Date.now(),results=[add('debit','',now)]
   refresh()
   if(val('balance')!=='18.00')throw new Error('账户详情未刷新')
   closePanel()
   results.push(add('bank','招商银行储蓄卡(1234)',now+1),
    add('past','余额',now-900000),add('other','余额宝',now+2),
    add('refund','余额',now+3,{kind:'refund',amt:50}))
   commit([{...findRow('debit'),id:'review',state:'review'},
    {...findRow('debit'),id:'move',kind:'move',to:'银行卡',amt:100},
    {...findRow('debit'),id:'oldUnknown',t:now-455000,account:unknownAccount}])
   results.push(amounts())
   currentId='debit';draw()
   return results
  })
  assert.deepEqual(balances,[[1800,0],[1800,-200],[1800,-200],[1800,-200],[1850,-200],[1750,-100]])
  await p.evaluate(()=>{$('#toast').className=''})
  await shot('home')
  await tap('.lunar-line')
  assert.ok((await p.locator('.season-row').first().innerText()).includes('冬至'))
  await shot('almanac')
  await tap('.season-row')
  assert.equal(await p.evaluate(()=>selected),'2026-12-22')
  assert.ok((await p.locator('.calendar-season').innerText()).includes('冬至'))
  await shot('calendar')
  await p.evaluate(()=>window.back())
  await tap('.pig-stamp')
  assert.equal(await p.evaluate(()=>activeSheet),'dailyPig')
  await tap('[data-a=drawPig]')
  await p.evaluate(()=>closePanel())
  assert.equal(await p.locator('.pig-stamp.opened').count(),1)
  await tap('.rail [data-v="3"]')
  await shot('wallet')
  await tap('[data-a=unassigned]')
  assert.equal(await p.locator('#unassigned-list .bill').count(),2)
  await tap('[data-a=assignAccount][data-v="other"]')
  await p.evaluate(()=>{form('funding').value='银行卡';syncPickers();form('funding').onchange()})
  await shot('binding')
  await tap('[data-a=confirmAccount]')
  assert.deepEqual(await p.evaluate(()=>[balance(accountByName('银行卡')),unassigned().length,findRow('other').accountChosen,findRow('other').manual||false,data.length]),[-300,1,true,false,9])
  await p.evaluate(()=>{closePanel();action('accountMap','wallet');action('saveMap')})
  assert.equal(await p.evaluate(()=>activeSheet),'')
  await p.evaluate(()=>{edit({});form('channel').value='支付宝';form('channel').onchange()})
  assert.equal(await p.evaluate(()=>val('account')),'支付宝')
  await p.evaluate(()=>{form('account').value='银行卡';form('account').onchange();form('channel').value='微信';form('channel').onchange()})
  assert.equal(await p.evaluate(()=>val('account')),'银行卡')
  await p.evaluate(()=>{closePanel();setCfg({hide:true});detail('bank')})
  assert.ok(!(await p.locator('.receipt-detail').innerText()).includes('2.00'))
  await p.evaluate(()=>{closePanel();setCfg({hide:false});jump(0);currentId='debit'})
  for(const width of [375,320]){
   await p.setViewportSize({width,height:780})
   for(const skin of ['ticket','letter','jade','silk','express','sketch']){
    await p.evaluate(s=>{cfg.skin=s;draw()},skin)
    const overlap=await p.evaluate(()=>{
     const a=$('.home-date').getBoundingClientRect(),b=$('.home .actions').getBoundingClientRect()
     const edge=Math.max(...$$('.home-date button').map(button=>button.getBoundingClientRect().right))
     return a.right>b.left+1||edge>b.left+1||b.right>innerWidth+1
    })
    assert.ok(!overlap,skin+' '+width+'px header')
    if(width===320||skin==='silk')await shot(skin+'-'+width)
   }
  }
  assert.deepEqual(errors,[])
  console.log('4.0 日历、猪猪、六主题标题、余额校准、自动扣款、退款、互转与原账分配通过')
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
