// 云锦把账页和绢画分层。切换小票时山水不动。
function silkWeek(t,all){
 const start=offset(t,-((new Date(t).getDay()+6)%7)),days=new Set(all.map(x=>day(x.t)))
 return '<div class="silk-week">'+Array.from({length:7},(_,i)=>{
  const date=offset(start,i),k=day(date),on=k===day(t),has=days.has(k)
  return '<button '+act('scrub',k)+' aria-pressed="'+on+'" class="'+(has?'ink-dot ':'')+(k===today()?'now':'')+'" aria-label="'+short(date)+' '+week(date)+(has?'，有账单':'')+'"><small>'+(k===today()?'今':'一二三四五六日'[i])+'</small><b>'+date.getDate()+'</b></button>'
 }).join('')+'</div>'
}
function silkHeading(t,review){
 const near=Math.abs(+dateOf(day(t))-+dateOf(today()))<86400000*2
 const title=near?relative(t):short(t)
 const subtitle=near?week(t)+'　'+short(t):new Date(t).getFullYear()+' 年　'+week(t)
 return '<header class="head silk-heading"><button '+act('jadeDate',day(t))+'><h1 class="'+(near?'':'dated')+'">'+title+'<i>票夹</i></h1><small>'+subtitle+'</small></button><div class="actions">'+fortuneButton()+btn('capture','bot','自动记账中心','','round'+(review?' dot':''))+btn('add','plus','记一笔','','round')+'</div></header>'
}
function silkEntry(r,all){
 if(!r)return '<div class="silk-entry first"><button '+act('add')+'><span>记下第一笔</span><small>轻触此处开始</small></button></div>'
 const i=all.findIndex(x=>x.id===r.id)
 const details=r.future?[planLabel(r),short(r.t)]:[r.cat,r.channel||r.account,billTime(r)].filter(x=>x&&x!=='未知账户')
 const move=(dir,can)=>'<button '+act('silkStep',dir)+' aria-label="'+(dir===-1?'上一笔':'下一笔')+'" '+(can?'':'disabled')+'>'+icon(dir===-1?'chevron-left':'chevron-right',16)+'</button>'
 const name=noMerchant(r)?'补充商户':r.n
 const browse='<div class="silk-step">'+move(-1,i>0)+'<button class="silk-step-title" '+act('latest')+' aria-label="回到最近一笔">'+(r.future?'待付':r.kind==='in'?'收入':r.kind==='refund'?'退款':r.kind==='move'?'互转':'支出')+'</button>'+move(1,i<all.length-1)+'</div>'
 return '<div class="silk-entry"><button class="silk-main" '+act(r.future?'subscription':'detail',r.future?r.sub:r.id)+'><span class="silk-merchant">'+logo(r,32)+'<strong>'+h(name)+'</strong></span>'+ticketAmount(r)+'<small>'+h(details.join(' · '))+'</small></button>'+browse+'</div>'
}
function silkOverview(r,t,m,rs,out,inc,review,blocks,all){
 const monthName=Number(m.slice(-2))+'月'
 const painting='<section class="silk-picture">'+silkHeading(t,review)+silkEntry(r,all)+'<span class="gold-rod"></span></section>'
 const sumEntry=(action,key,title,n)=>'<button '+act(action,key)+'><small>'+title+icon('chevron-right',13)+'</small>'+amount(n,n<0?'−':'')+'</button>'
 const totals='<div class="silk-totals">'+sumEntry('toCalendar',m,monthName+'支出',out)+'<i></i>'+sumEntry('searchIncome',m,monthName+'收入',inc)+'</div>'
 const reviewLink=review?'<button class="review-note" '+act('review')+'>'+icon('circle-alert',18)+'<span>'+review+' 笔待确认</span>'+icon('chevron-right',15)+'</button>':''
 const tools=!r?'<div class="first-tools">'+cap('capture','开启自动记账','','solid')+cap('import','导入账单','','soft')+'</div>':''
 return '<div class="home silk-home">'+painting+silkWeek(t,all)+'<article class="silk-ledger">'+pet()+totals+meter(out,limitOf(m))+accessBanner()+reviewLink+tools+cfg.order.map(k=>blocks[k]).join('')+'</article></div>'
}
function silkTurn(dir){
 if(!motionEnabled())return
 $('.silk-entry')?.animate([{opacity:0,transform:'translateX('+dir*21+'px)'},{opacity:1,transform:'translateX(0)'}],{duration:clamp(320*cfg.motion,200,460),easing:'cubic-bezier(.21,.8,.21,1)'})
}
function bindSilk(){
 const target=$('.silk-picture',page)
 if(!target)return
 const card=$('.silk-entry',target)
 let start=null,dx=0
 target.onpointerdown=e=>{
  if(!e.isPrimary||e.target.closest('.head,.silk-step'))return
  start=[e.clientX,e.clientY];dx=0
 }
 target.onpointermove=e=>{
  if(!start||!e.isPrimary)return
  const delta=e.clientX-start[0]
  if(!dx&&Math.abs(delta)<9)return
  if(!dx&&Math.abs(e.clientY-start[1])>Math.abs(delta)){start=null;return}
  if(!dx)target.setPointerCapture(e.pointerId)
  dx=delta
  if(motionEnabled()){card.style.transform='translateX('+clamp(dx*.26,-27,27)+'px)';card.style.opacity=String(clamp(1-Math.abs(dx)/380,.46,1))}
 }
 target.onpointerup=target.onpointercancel=e=>{
  if(!start||!e.isPrimary)return
  start=null
  if(dx)suppress=Date.now()+190
  if(e.type==='pointerup'&&Math.abs(dx)>=33&&jadeStep(dx<0?1:-1))return
  card.style.transform='';card.style.opacity=''
 }
}
