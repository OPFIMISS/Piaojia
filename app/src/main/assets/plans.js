// 账本按人民币分汇总。外币保留原始金额，不推算汇率。
function currencyFields(r){
 const code=r.currency||(r.id?'CNY':cfg.defaultCurrency)
 const codes=Object.keys(currencyNames)
 if(code&&!codes.includes(code)&&/^[A-Z]{3}$/.test(code))codes.push(code)
 return '<div class="currency-line">'+pick('currency','币种',codes,code)+field('orig','原币金额',r.orig,'text','可选','inputmode="decimal" maxlength="16"')+'</div>'
}
function bindCurrency(){
 const update=()=>{
  const cny=val('currency')==='CNY'
  form('orig').closest('.field').hidden=cny
  $('.currency-line').classList.toggle('local',cny)
  const label=$('.currency-line .field:nth-child(2)>span')
  label.textContent=val('currency')+' 原币金额'
 }
 form('currency').onchange=update
 update()
}
function chosenCurrency(){
 const currency=val('currency')||'CNY'
 return {currency,explicitCurrency:true,orig:currency==='CNY'?'':val('orig')}
}
const cycles={month:'每月',year:'每年',week:'每周',day:'每日',custom:'自定义'}
const planPresets=[
 {id:'chinatelecom',n:'中国电信',cat:'通讯',subcat:'话费',logo:'chinatelecom'},
 {id:'chinamobile',n:'中国移动',cat:'通讯',subcat:'话费',logo:'chinamobile'},
 {id:'chinaunicom',n:'中国联通',cat:'通讯',subcat:'话费',logo:'chinaunicom'},
 {id:'rent',n:'房租',cat:'居家',symbol:'house',lead:3},
 {id:'water',n:'水费',cat:'居家',symbol:'droplet',flex:true},
 {id:'electric',n:'电费',cat:'居家',symbol:'zap',flex:true},
 {id:'gas',n:'燃气费',cat:'居家',symbol:'flame',flex:true},
 {id:'network',n:'宽带',cat:'通讯',symbol:'wifi'},
 {id:'property',n:'物业费',cat:'居家',symbol:'landmark'},
 {id:'digital',n:'会员订阅',cat:'软件',symbol:'monitor-play',type:'subscription',blank:true},
 {id:'custom',n:'自定义',cat:'其他',symbol:'plus',blank:true}
]
function planTemplates(source){
 const items=planPresets.map(p=>({...p,label:p.n,note:p.subcat|| (p.flex?'金额可变':p.id==='digital'?'影音、软件、AI':'')}))
 openDrawer('选择周期账单',items,null,id=>subscription('',null,id),source)
}
function planIcon(r){
 return planPresets.find(x=>x.id===r.preset)?.symbol
}
function planLabel(s){
 return s.type==='life'?'生活缴费':s.renew===false?'订阅到期':'订阅续费'
}
function planPrice(r){return r.amt?(r.flex?'约 ':'')+cash(r.amt):'金额待定'}
function planTotal(rows){
 const count=rows.filter(x=>!x.amt).length
 return (count===rows.length&&count?'':cash(sum(rows,r=>r.amt||0)))+(count?(count===rows.length?'':' · ')+count+' 笔待定':'')
}
function ticketAmount(r){
 if(r.future&&!r.amt)return '<span class="amount unknown">金额待定</span>'
 return amount(r.amt,['in','refund'].includes(r.kind)?'+':'')
}
function planDate(s,index){
 const base=dateOf(s.start)
 if(s.cycle==='month'||s.cycle==='year'){
  const date=new Date(base)
  date.setDate(1);date.setMonth(date.getMonth()+index*(s.cycle==='year'?12:1))
  date.setDate(Math.min(base.getDate(),new Date(date.getFullYear(),date.getMonth()+1,0).getDate()))
  return date
 }
 return offset(base,index*(s.cycle==='week'?7:s.cycle==='day'?1:Math.max(1,+s.every||30)))
}
function firstIndex(s,from){
 const d=dateOf(s.start),now=dateOf(from)
 if(now<=d)return 0
 if(s.cycle==='month'||s.cycle==='year'){
  let months=(now.getFullYear()-d.getFullYear())*12+now.getMonth()-d.getMonth()
  return Math.floor(months/(s.cycle==='year'?12:1))
 }
 return Math.max(0,Math.floor(Math.round((now-d)/86400000)/(s.cycle==='week'?7:s.cycle==='day'?1:Math.max(1,+s.every||30))))
}
// Reserve one normal payment per matching due date. An explicit plan link takes priority.
function payments(){
 const linked=new Set(),ordinary=new Map()
 for(const r of data){
  if(r.kind!=='out'||r.state==='review'||r.deleted)continue
  if(r.planId||r.sub)linked.add((r.planId||r.sub)+'|'+(r.planDue||day(r.t)))
  else{
   const key=day(r.t)+'|'+r.amt+'|'+String(r.n||'').trim().toLowerCase()
   ordinary.set(key,(ordinary.get(key)||0)+1)
  }
 }
 return (s,d)=>{
  if(linked.has(s.id+'|'+d))return true
  const key=d+'|'+s.amt+'|'+String(s.n||'').trim().toLowerCase(),n=ordinary.get(key)
  if(!s.amt||!n)return false
  ordinary.set(key,n-1);return true
 }
}
function upcoming(windowDays=60,from=today(),firstOnly=false){
 if(!cfg.subs?.length)return []
 const result=[],end=offset(dateOf(from),windowDays),settled=payments()
 for(const s of cfg.subs){
  if(s.paused||!s.start||!Number.isFinite(+dateOf(s.start)))continue
  let i=firstIndex(s,from)
  for(let d=planDate(s,i);Number.isFinite(+d)&&(firstOnly||d<=end);d=planDate(s,++i)){
   const key=day(d)
   if(key<from||settled(s,key))continue
   result.push({...s,t:+d,id:'sub:'+s.id+':'+key,sub:s.id,kind:'out',future:true})
   if(firstOnly)break
  }
 }
 return result.sort((a,b)=>a.t-b.t)
}
function isSettled(id,due){return !upcoming(0,due).some(r=>r.sub===id)}
function linkPlan(button){
 const {planId:id,planDue:due}=editing
 const s=cfg.subs.find(x=>x.id===id)
 if(!s)return toast('周期账单已变更')
 const rows=posted().filter(r=>!r.planId&&!r.sub&&r.kind==='out'&&day(r.t)>=day(offset(Date.now(),-60)))
 const priority=r=>(s.n===r.n?8:0)+(s.amt===r.amt?4:0)+(s.cat===r.cat?2:0)+(day(r.t)===due?1:0)
 rows.sort((a,b)=>priority(b)-priority(a)||b.t-a.t)
 if(!rows.length)return toast('近 60 天没有可以关联的支出')
 const items=rows.map(r=>({id:r.id,label:r.n+'　'+cash(r.amt),note:day(r.t)+' · '+billTime(r)+' · '+r.cat,logo:r.logo,symbol:getCat(r.cat)[0]}))
 openDrawer('关联已有支出',items,'',rid=>{
  load()
  const row=findRow(rid)
  if(!row||row.planId||row.sub||row.state==='review'||row.kind!=='out'||isSettled(id,due))return toast('账单已变更，请重新核对')
  if(commit([{...row,planId:id,planDue:due}])){
   closePanel();subs();toast('已关联，没有新增支出','detail','查看',rid)
  }
 },button,true)
}
function detachPlan(rid){
 const r=findRow(rid)
 if(!r?.planId)return
 const updated={...r};delete updated.planId;delete updated.planDue
 if(commit([updated])){detail(rid);toast('已解除关联，支出仍保留')}
}
function nextPlans(){return upcoming(0,today(),true)}
function subs(){
 const year=upcoming(364),near=year.filter(x=>day(x.t)<=day(offset(Date.now(),29))),next=nextPlans(),paused=cfg.subs.filter(s=>s.paused)
 const top='<div class="plan-total"><div><small>未来 30 天 · '+near.length+' 笔</small><b>'+h(planTotal(near))+'</b>'+(year.length?'<small>未来一年预计 '+h(planTotal(year))+'</small>':'')+'</div>'+icon('calendar-clock',38)+'</div>'
 const quick='<div class="plan-quick">'+planPresets.slice(0,8).map(p=>'<button '+act('preset',p.id)+'>'+(p.logo?logo(p,38):'<i class="tool-'+p.id+'">'+icon(p.symbol,22)+'</i>')+'<span>'+p.n+'</span></button>').join('')+'</div>'
 const item=r=>{
  const id=r.sub||r.id
  let line=r.paused?'已暂停':short(r.t)+' · '+relative(r.t)
  return '<div class="plan-item"><button '+act('subscription',id)+'>'+logo(r,40)+'<span><b>'+h(r.n)+'</b><small>'+line+' · '+h(cycles[r.cycle])+'</small></span><strong>'+h(r.paused?'':planPrice(r))+'</strong>'+icon('chevron-right',15)+'</button>'+
   (r.paused?'':'<div><small>'+planLabel(r)+'</small>'+cap('logPlan','登记实付',id,'plan-log')+'</div>')+'</div>'
 }
 const content=top+section('常用缴费')+quick+(next.length?section('按下次日期排序')+next.map(item).join(''):'')+(paused.length?section('已暂停')+paused.map(item).join(''):'')
 panel('subs','周期账单',content+hint('预计金额不计入收支。同日、同名、同金额的支出会自动匹配。'),cap('planTemplates','＋ 添加周期账单'),true)
}
function logPlan(id){
 const s=nextPlans().find(x=>x.sub===id)
 if(!s)return subs()
 edit({n:s.n,cat:s.cat,subcat:s.subcat,logo:s.logo,preset:s.preset,
  kind:'out',t:Date.now(),planId:id,planDue:day(s.t),src:'周期账单',
  account:s.account||'未知账户',amt:s.flex?0:s.amt,orig:s.flex?'':s.orig,
  currency:s.currency||'CNY',explicitCurrency:true})
}
function subscription(id,bill,preset){
 let s=cfg.subs.find(x=>x.id===id)||{}
 if(bill)s={...bill,id:'',start:day(bill.t),type:['居家','通讯'].includes(bill.cat)?'life':'subscription',currency:bill.currency||'CNY'}
 if(preset){
  const p=planPresets.find(x=>x.id===preset)
  if(!p)return
  s={...p,id:'',n:p.blank?'':p.n,subcat:p.subcat||(!p.blank?p.n:''),preset,type:p.type||'life'}
 }
 editingSub=s;chosenLogo=s.logo||''
 const life=s.type==='life',next=id&&!s.paused?nextPlans().find(x=>x.sub===id):null
 const due=next?'<div class="plan-due">'+logo(next,40)+'<span>下期 '+day(next.t)+'<small>'+planPrice(next)+'</small></span>'+cap('logPlan','登记实付',id,'plan-log')+'</div>':''
 const kind=pick('planType','用途',{life:'生活缴费',subscription:'订阅续费'},life?'life':'subscription')
 const opts=[...new Set([s.cat,...cats()])].filter(Boolean)
 const amountPart=num('amt','人民币金额',s.amt||null)+currencyFields(s)+toggle('flex','每期金额不同',s.flex,'可留空，缴费后填写实付金额')
 const datePart=pair(field('start','首次日期',s.start||today(),'date'),pick('cycle','周期',cycles,s.cycle||'month'))+'<div id="interval">'+field('every','每隔多少天',s.every||30,'number','','min="1" max="3650"')+'</div>'
 const detail=pair(kind,pick('cat','分类',opts,s.cat||'其他'))+pair(pick('lead','提前提醒',{'0':'当天','1':'1 天','3':'3 天','7':'7 天','-1':'不提醒'},s.lead??1),pick('account','付款账户',['未知账户',...cfg.accounts.map(a=>a.n)],s.account||'未知账户'))
 const extra='<div id="renew-options">'+field('trial','试用到期',s.trial||'','date')+toggle('renew','自动续费',s.renew!==false)+'</div>'
 panel('subscription',s.id?'周期账单详情':'添加周期账单',due+field('n','名称',s.n,'text',life?'如 房租、话费':'如 视频会员','maxlength="80"')+amountPart+datePart+detail+extra+logoPicker()+(s.id?toggle('paused','暂停提醒和预计',!!s.paused):''),(s.id?cap('removeSub','删除',s.id,'danger'):'')+cap('saveSub','保存'),true,'','subs')
 bindCurrency()
 function updatePlan(){
  $('#interval').hidden=val('cycle')!=='custom'
  $('#renew-options').hidden=val('planType')==='life'
  form('amt').closest('label').querySelector('span').textContent=on('flex')?'预计金额（元）':'人民币金额'
  form('amt').placeholder=on('flex')?'可留空':'0.00'
 }
 for(const k of ['cycle','planType','flex'])form(k).onchange=updatePlan
 updatePlan()
}
function saveSub(){
 const type=val('planType'),cat=val('cat')
 const s={id:editingSub.id||uid(),n:val('n'),amt:cents(val('amt')),...chosenCurrency(),type,flex:on('flex'),start:val('start'),cycle:val('cycle'),every:val('cycle')==='custom'?Number(val('every')):30,cat,subcat:cat===editingSub.cat?editingSub.subcat:'',account:val('account'),lead:Number(val('lead')),trial:type==='life'?'':val('trial'),renew:type!=='life'&&on('renew'),paused:on('paused'),logo:chosenLogo,preset:editingSub.preset}
 if(!s.n)return toast('请填写名称')
 if((val('amt')||!s.flex)&&(!/^\d{1,11}(\.\d{1,2})?$/.test(val('amt'))||s.amt<=0))return toast('请填写正确的人民币金额')
 if(s.orig&&!/^\d+(\.\d{1,4})?$/.test(s.orig))return toast('请核对原币金额')
 if(!s.start||!Number.isFinite(+dateOf(s.start))||!Number.isInteger(s.every)||s.every<1||s.every>3650)return toast('请核对首次日期和周期')
 const items=editingSub.id?cfg.subs.map(x=>x.id===s.id?s:x):[...cfg.subs,s]
 if(setCfg({subs:items})){
  subs()
  if(native&&!s.paused&&s.lead>=0&&!status.post)toast('开启通知后才能收到提醒','goPermission','去开启','post',5000)
 }
}
