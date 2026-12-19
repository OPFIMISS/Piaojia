// Exercise the WebView bridge with synthetic grants. No Android permission changes.
const assert=require('node:assert/strict'),path=require('node:path'),fs=require('node:fs')
const pw=require(process.env.PLAYWRIGHT_CORE||'playwright-core')
;(async()=>{
 const browser=await pw.chromium.launch({executablePath:process.env.EDGE||'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'})
 try{
  const p=await browser.newPage({viewport:{width:360,height:790},locale:'zh-CN',isMobile:true,hasTouch:true})
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  await p.addInitScript(()=>{
   const state={api:36,afterUpdate:true,notice:false,page:false,noticeState:'checking',pageState:'checking',accessAt:Date.now()}
   const cfg={skin:'sketch',motion:0}
   window.calls=[]
   window.Pocket={call(op,args){
    calls.push([op,JSON.parse(args)])
    if(op==='read')return JSON.stringify({rows:[],cfg,status:state})
    if(op==='checkAccess')return JSON.stringify(state)
    if(op==='ackUpdate')state.afterUpdate=false
    if(op==='update')Object.assign(cfg,JSON.parse(args).cfg)
    if(op==='copyAccess')return '{"copied":true}'
    return '{}'
   }}
   window.changeState=fields=>{Object.assign(state,fields);window.receive('access',state)}
  })
  await p.route('https://piaojia.local/**',route=>route.fulfill({path:path.join(__dirname,'../app/src/main/assets',new URL(route.request().url()).pathname)}))
  await p.goto('https://piaojia.local/index.html')
  const shot=async name=>{
   if(!process.argv.includes('--shots'))return
   fs.mkdirSync('build/ux4',{recursive:true})
   await p.screenshot({path:'build/ux4/'+name+'.png',animations:'disabled'})
  }
  const tap=s=>p.locator(s).first().tap({timeout:2300})
  const labels=()=>p.locator('.service-line strong').allTextContents()
  assert.match(await p.locator('.upgrade-status').innerText(),/核对授权/)
  await tap('.upgrade-status button')
  assert.deepEqual(await labels(),['正在核对授权','正在核对授权'])
  await p.evaluate(()=>changeState({noticeEnabled:true,pageEnabled:true,noticeState:'connecting',pageState:'connecting'}))
  assert.deepEqual(await labels(),['已授权 · 连接中','已授权 · 连接中'])
  await p.evaluate(()=>changeState({page:true,pageState:'connected',pageConnectedAt:Date.now(),noticeState:'disconnected'}))
  assert.deepEqual(await labels(),['已授权 · 未连接','已连接'])
  await shot('access-repair')
  assert.equal(await p.locator('.access-repair [data-a=copyAccess]').count(),1)
  await tap('[data-a=checkAccess]')
  assert.equal(await p.evaluate(()=>calls.filter(([op])=>op==='checkAccess').at(-1)[1].repair),true)
  await p.evaluate(()=>{changeState({notice:true,noticeState:'connected',noticeConnectedAt:Date.now()});$('#toast').className=''})
  assert.deepEqual(await labels(),['已连接','已连接'])
  assert.equal(await p.locator('.access-repair').count(),0)
  await shot('access-ready')
  await p.evaluate(()=>changeState({page:false,pageState:'disconnected'}))
  assert.deepEqual(await labels(),['已连接','已授权 · 未连接'])
  await p.setViewportSize({width:320,height:700})
  assert.equal(await p.evaluate(()=>$('.service-check').scrollWidth<=$('.service-check').clientWidth+1),true)
  await p.evaluate(()=>changeState({pageState:'unknown',pageEnabled:false,notice:false,noticeState:'off',noticeEnabled:false}))
  assert.deepEqual(await labels(),['去授权','授权待核实'])
  await tap('[data-a=copyAccess]')
  assert.equal(await p.evaluate(()=>calls.some(([op])=>op==='copyAccess')),true)
  assert.equal(await p.evaluate(()=>calls.some(([op])=>op==='permission'||op==='update')),false)
  assert.deepEqual(errors,[])
  console.log('升级等待、双服务分时连接、断线重试、授权待核实、独立连接诊断通过')
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
