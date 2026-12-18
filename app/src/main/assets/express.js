// 晴海 · 以一张车票浏览收支。日期和月度收支都跟随当前车票。
function expressOverview(r,t,m,rs,out,inc,review,blocks,all){
 const position=all.findIndex(x=>x.id===r?.id),date=new Date(t)
 const recent=day(t)===today()?'今天':day(t)===day(offset(Date.now(),-1))?'昨天':day(t)===day(offset(Date.now(),1))?'明天':week(t)
 const calendar='<button class="journey-date" '+act('jadeDate',day(t))+'><small>'+date.getFullYear()+'　/　'+recent+'</small><strong>'+short(t)+icon('chevron-down',16)+'</strong></button>'
 const art='<header class="seascape"><div class="head">'+calendar+'<div class="actions">'+fortuneButton()+btn('capture','bot','自动记账中心','','round'+(review?' dot':''))+btn('add','plus','记一笔','','round')+'</div></div></header>'
 const move=(step,ok)=>'<button '+act('expressStep',step)+' aria-label="'+(step===-1?'上一笔':'下一笔')+'" '+(ok?'':'disabled')+'>'+icon(step===-1?'chevron-left':'chevron-right',17)+'</button>'
 const stub='<span class="pass-stub"><span>'+icon('train-front',19)+'</span><b>'+h(r?.future?'待付':kinds[r?.kind]||'初见')+'</b><i aria-hidden="true"></i><small>'+pad(date.getMonth()+1)+pad(date.getDate())+'</small></span>'
 const title=r?(noMerchant(r)?'补充商户':r.n):'记下第一笔'
 const subtitle=r?(r.future?[planLabel(r),short(r.t)]:[r.channel||r.account,r.cat,billTime(r)]).filter(x=>x&&x!=='未知账户').join('  ·  '):'轻触添加，或导入已有账单'
 const face='<span class="pass-body"><span class="pass-merchant">'+(r?logo(r,34):icon('plus',26))+'<strong>'+h(title)+'</strong></span>'+(r?ticketAmount(r):'<span class="pass-start">晴海号</span>')+'<small>'+h(subtitle)+'</small></span>'
 const action=r?r.future?'subscription':'detail':'add'
 const card='<div class="pass-deck"><div class="pass-back"></div><button class="pass-card" '+act(action,r?.future?r.sub:r?.id)+'>'+face+stub+'</button></div>'
 const pager=r?'<div class="pass-nav">'+move(-1,position>0)+'<button '+act('latest')+' aria-label="回到最近一笔">'+(r.id===posted()[0]?.id?'最近一笔':r.future?'待付账单':'回到最近')+'</button>'+move(1,position>=0&&position<all.length-1)+'</div>':''
 const limit=limitOf(m),balance=limit-out
 const total=(action,label,n)=>'<button '+act(action,m)+'><small>'+label+icon('chevron-right',13)+'</small><b>'+cash(n)+'</b></button>'
 const budget='<button class="line-budget '+(limit&&balance<0?'over':'')+'" '+act('budget')+'><span>'+(limit?(balance<0?'超预算 ':'预算剩余 ')+cash(Math.abs(balance)):'设置预算')+'</span><i><b style="width:'+(limit&&!cfg.hide?clamp(out/limit*100,0,100):0)+'%"></b></i>'+icon('chevron-right',14)+'</button>'
 const totals='<div class="journey-month"><div>'+total('toCalendar',Number(m.slice(-2))+' 月支出',out)+total('searchIncome','收入',inc)+pet()+'</div>'+budget+'</div>'
 const notices=accessBanner()+(review?'<button class="review-note" '+act('review')+'>'+icon('circle-alert',18)+'<span>'+review+' 笔待确认</span>'+icon('chevron-right',15)+'</button>':'')+(!r?'<div class="first-tools">'+cap('capture','开启自动记账')+cap('import','导入账单','','soft')+'</div>':'')
 const rest=cfg.order.map(k=>'<section class="rail-block rail-'+k+'">'+blocks[k]+'</section>').join('')
 return '<div class="home express-home">'+art+'<section class="journey">'+card+pager+totals+notices+rest+'</section></div>'
}
function expressTurn(dir){
 if(!motionEnabled())return
 $('.pass-card,.sketch-card',page)?.animate([{transform:'translateX('+dir*48+'px) rotate('+dir*2+'deg)',opacity:.3},{transform:'translateX('+(-dir*3)+'px)',opacity:1,offset:.78},{transform:'none'}],{duration:clamp(cfg.motion*310,170,430),easing:'cubic-bezier(.24,.76,.24,1)'})
}
function bindExpress(){
 const area=$('.pass-deck',page),pass=$('.pass-card,.sketch-card',area)
 let start=null,dx=0
 area.onpointerdown=e=>{
  if(e.isPrimary){start={x:e.clientX,y:e.clientY};dx=0}
 }
 area.onpointermove=e=>{
  if(!start||!e.isPrimary)return
  const distance=e.clientX-start.x
  if(!dx&&Math.abs(distance)<8)return
  if(!dx&&Math.abs(distance)<=Math.abs(e.clientY-start.y)){start=null;return}
  if(!dx)area.setPointerCapture(e.pointerId)
  dx=distance
  if(!motionEnabled())return
  pass.style.transition='none'
  pass.style.transform='translateX('+clamp(dx*.64,-112,112)+'px) rotate('+clamp(dx*.026,-5,5)+'deg)'
 }
 area.onpointerup=area.onpointercancel=e=>{
  if(!start||!e.isPrimary)return
  start=null
  if(!dx)return
  suppress=Date.now()+195
  if(e.type==='pointerup'&&Math.abs(dx)>32&&jadeStep(dx<0?1:-1))return
  pass.style.transition='';pass.style.transform=''
 }
}
