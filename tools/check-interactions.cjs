// Exercise actual touch routing in Chromium, including native scroll / pointercancel.
const assert=require('node:assert/strict')
const path=require('node:path'),fs=require('node:fs')
const pw=require(process.env.PLAYWRIGHT_CORE||'playwright-core')
;(async()=>{
 const browser=await pw.chromium.launch({executablePath:process.env.EDGE||'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'})
 try{
  const p=await browser.newPage({viewport:{width:375,height:812},locale:'zh-CN',isMobile:true,hasTouch:true})
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  await p.clock.setFixedTime(new Date(2027,0,3,15,0))
  await p.route('https://piaojia.local/**',route=>route.fulfill({path:path.join(__dirname,'../app/src/main/assets',new URL(route.request().url()).pathname)}))
  await p.goto('https://piaojia.local/index.html')
  const session=await p.context().newCDPSession(p)
  const touch=(type,x,y)=>session.send('Input.dispatchTouchEvent',{type,touchPoints:x==null?[]:[{x,y}]})
  const drag=async(x,y,dx,dy)=>{
   await touch('touchStart',x,y)
   for(let i=1;i<=8;i++)await touch('touchMove',x+dx*i/8,y+dy*i/8)
   await p.waitForTimeout(45)
  }
  const shot=async name=>{
   if(!process.argv.includes('--shots'))return
   fs.mkdirSync('build/ux391',{recursive:true})
   await p.screenshot({path:'build/ux391/'+name+'.png'})
  }
  await p.evaluate(()=>{
   const t=Date.now()
   const sample={n:'溪边书店',amt:1680,cat:'学习',account:'微信',channel:'微信',src:'通知',kind:'out',state:'posted'}
   const rows=Array.from({length:10},(_,i)=>({...sample,id:'b'+i,t:+offset(t,-i)}))
   rows.push({...sample,id:'refund',kind:'refund',amt:200,t:t-1000,parent:'b0'},
    {...sample,id:'in',kind:'in',n:'稿费',cat:'副业',amt:32000,t:t-2000},
    {...sample,id:'transfer',kind:'move',cat:'互转',n:'转入现金',to:'现金',amt:10000,t:t-3000},
    {...sample,id:'pending',n:'待确认商户',state:'review',amt:99999,t:t-4000})
   cfg.skin='sketch';cfg.theme='light';cfg.budget=100000
   commit(rows,true);draw()
  })
  const state=()=>p.evaluate(()=>[page.scrollTop,Math.round($('.home',page).getBoundingClientRect().top),activeSheet,currentId])
  const pull=async()=>{
   await drag(180,190,1,176)
   const result=await p.evaluate(()=>[$('#pull-tip').innerText,Math.round($('.home',page).getBoundingClientRect().top)])
   return result
  }
  const [text,y]=await pull()
  console.log('pull',text,y)
  assert.ok(text.includes('14.80')&&text.includes('4 笔')&&y>35&&y<92)
  await shot('pull')
  await touch('touchEnd');await p.waitForTimeout(410)
  assert.deepEqual(await state(),[0,0,'','b0'])
  await drag(97,203,130,4);await touch('touchEnd')
  assert.deepEqual(await state(),[0,0,'','refund'])
  await p.locator('.home .pet').tap({timeout:2500})
  assert.ok(await p.locator('#pet-talk').innerText())
  assert.equal(await p.locator('.home .pet').getAttribute('data-taps'),'1')
  await p.waitForTimeout(360);await shot('pet')
  await p.locator('.home .pet').tap()
  await p.locator('.home .pet').tap()
  assert.equal(await p.locator('.home .pet.delighted').count(),1)
  const box=await p.locator('.home .pet').boundingBox()
  await touch('touchStart',box.x+box.width/2,box.y+box.height/2)
  await p.waitForTimeout(560)
  await touch('touchEnd')
  await p.waitForTimeout(380)
  assert.equal(await p.evaluate(()=>activeSheet),'dayReceipt')
  await shot('receipt')
  assert.equal(await p.locator('.day-items .bill').count(),4)
  await p.locator('.day-items .bill').first().tap()
  await p.evaluate(()=>window.back())
  assert.equal(await p.evaluate(()=>activeSheet),'dayReceipt')
  await p.waitForTimeout(360)
  await drag(93,363,122,2);await touch('touchEnd')
  assert.equal(await p.evaluate(()=>focusDay),'2027-01-02')
  await p.locator('.day-nav button').last().tap()
  assert.equal(await p.evaluate(()=>focusDay),'2027-01-03')
  await p.locator('.day-nav button').first().tap()
  await p.locator('[data-a=dayAdd]').tap()
  assert.equal(await p.evaluate(()=>val('date')),'2027-01-02')
  await p.evaluate(()=>{window.back();closePanel();action('add')})
  await p.waitForTimeout(360);await shot('repeat')
  assert.equal(await p.locator('.repeat-shops button').count(),1)
  await p.locator('.repeat-shops button').first().tap()
  assert.deepEqual(await p.evaluate(()=>[val('n'),val('amt'),editing.id||'',data.length]),['溪边书店','16.80','',14])
  await p.evaluate(()=>{closePanel();setCfg({hide:true,theme:'dark'})})
  const [masked]=await pull()
  assert.ok(masked.includes('••••')&&!masked.includes('14.80'))
  await touch('touchCancel');await p.waitForTimeout(50)
  assert.deepEqual(await state(),[0,0,'','refund'])
  await p.evaluate(()=>dayReceipt(today()))
  assert.ok(!(await p.locator('.day-paper').innerText()).includes('16.80'))
  await p.waitForTimeout(360);await shot('night')
  await p.evaluate(()=>{closePanel();page.scrollTop=560})
  await p.locator('.rail .go-top').tap({timeout:2000})
  await p.waitForTimeout(620)
  assert.equal((await state())[0],0)
  for(const skin of ['ticket','letter','jade','silk','express','sketch']){
   await p.evaluate(skin=>{cfg.skin=skin;currentId='b0';draw()},skin)
   const face=await p.locator('.front,.porcelain,.silk-main,.pass-card,.sketch-entry').first().boundingBox()
   const list=await p.locator('.history-days').elementHandle()
   const x=face.x+face.width*.33,y=face.y+face.height*.49
   await drag(x,y,110,3);await touch('touchEnd')
   assert.equal((await state())[3],'refund',skin+' 横滑')
   assert.ok(await list.evaluate(el=>el.isConnected),skin+' 同月翻票保留流水')
   await drag(x,y,4,143)
   assert.equal(await p.locator('#pull-tip').isVisible(),true,skin+' 下拉')
   await touch('touchCancel')
   assert.equal((await state())[3],'refund',skin+' 下拉不翻页')
  }
  assert.equal(await p.evaluate(()=>{
   action('scrub','2026-12-31')
   const month=$('.journey-month [data-a=toCalendar]').dataset.v
   action('latest')
   stepTicket(-1)
   return month
  }),'2026-12')
  await p.emulateMedia({reducedMotion:'reduce'})
  await pull();await touch('touchEnd')
  assert.deepEqual(await state(),[0,0,'','refund'])
  assert.equal(await p.locator('#pull-tip').isVisible(),false)
  await p.evaluate(()=>{
   setCfg({theme:'light',hide:false})
   const row={...findRow('b0'),id:'unknown',n:'微信支付',amt:200,t:Date.now()-64000,cat:'未分类'}
   commit([row]);dayReceipt(today())
  })
  await shot('missing')
  await p.locator('.day-missing').tap()
  await p.locator('[name=payeeName]').fill('溪边小铺')
  await p.evaluate(()=>window.back())
  assert.equal(await p.locator('.payee-discard').isVisible(),true)
  await p.locator('[data-a=keepPayee]').tap()
  await p.locator('[data-a=savePayee]').tap()
  assert.deepEqual(await p.evaluate(()=>[activeSheet,findRow('unknown').n,data.length,dayFigures(today()).net,$('.day-missing')]),['dayReceipt','溪边小铺',15,1680,null])
  await p.evaluate(()=>{
   dayReceipt('2027-01-02');action('dayAdd',focusDay)
   form('amt').value='1.20';form('n').value='路口小店';saveBill()
  })
  assert.deepEqual(await p.evaluate(()=>[activeSheet,focusDay,dayFigures(focusDay).net]),['dayReceipt','2027-01-02',1800])
  await p.setViewportSize({width:812,height:375})
  await p.evaluate(()=>{dayReceipt(today());document.documentElement.style.fontSize='24px'})
  assert.equal(await p.evaluate(()=>$('.card-scroll').scrollWidth<=$('.card-scroll').clientWidth+1),true)
  assert.deepEqual(errors,[])
  console.log('六主题手势、当日小票、原账补商户、补记、再记一笔和金额隐藏通过')
 }finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1})
