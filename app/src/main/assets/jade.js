// 青瓷 · 双鱼。瓷盘与文字独立运动，所有交易和日期仍来自当前账本。
function jadeNav(opts){
 if(bar.dataset.layout!=='jade'){
  bar.dataset.layout='jade'
  const tabs=opts.map(([ic,n],i)=>'<button '+act('tab',i)+'>'+icon(ic,21)+'<span>'+n+'</span></button>')
  tabs.splice(2,0,btn('add','plus','记一笔','','jade-add'))
  bar.innerHTML='<div class="rail jade-rail"><span class="lens"></span>'+tabs.join('')+'</div>'
 }
 $$('.jade-rail [data-a=tab]').forEach((b,i)=>{b.classList.toggle('on',i===tab);b.setAttribute('aria-current',i===tab?'page':'false')})
 $('.lens').style.transform='translate3d('+([0,1,3,4][tab]*100)+'%,0,0)'
}
function jadeDays(t){
 const d=new Date(t),start=offset(d,-((d.getDay()+6)%7))
 const days=new Set([...posted(),...upcoming(14,day(start))].map(x=>day(x.t)))
 return '<div class="water-week">'+Array.from({length:7},(_,i)=>{
  const date=offset(start,i),k=day(date),on=k===day(t)
  return '<button class="'+(on?'here ':'')+(days.has(k)?'marked':'')+'" aria-label="'+h(short(date)+' '+week(date))+'" aria-pressed="'+on+'" '+act('scrub',k)+'><small>'+'一二三四五六日'[i]+'</small><span>'+date.getDate()+'</span></button>'
 }).join('')+'</div>'
}
function jadeFace(r){
 if(!r)return '<div class="jade-words first">'+icon('plus',31)+'<strong>记下第一笔</strong></div>'
 const desc=[r.future?planLabel(r):r.cat,r.future?short(r.t):r.channel||r.account,r.future?'':billTime(r)].filter(x=>x&&x!=='未知账户')
 return '<div class="jade-words">'+logo(r,40)+'<strong>'+h(noMerchant(r)?'补充商户':r.n)+'</strong>'+ticketAmount(r)+'<span>'+h(desc.join(' · '))+'</span></div>'
}
function jadeOverview(r,t,m,rs,out,inc,review,blocks){
 const all=fanData().combined,idx=all.findIndex(x=>x.id===r?.id),limit=limitOf(m)
 const arrows=(step,can)=>'<button class="glide" '+act('jadeStep',step)+' aria-label="'+(step<0?'上一笔':'下一笔')+'" '+(can?'':'disabled')+'>'+icon(step<0?'chevron-left':'chevron-right',22)+'</button>'
 const actions=fortuneButton()+btn('capture','bot','自动记账中心','','round'+(review?' dot':''))+btn('search','search','搜索','','round')
 const title='<button class="jade-date" '+act('jadeDate',day(t))+'><strong>'+short(t)+icon('chevron-down',16)+'</strong><small>'+new Date(t).getFullYear()+' 年　'+week(t)+(Math.abs(+dateOf(day(t))-+dateOf(today()))<86400000*3?' · '+relative(t):'')+'</small></button>'
 const browse='<div class="jade-browse">'+arrows(-1,idx>0)+'<div class="turntable"><button class="porcelain" '+act(!r?'add':r.future?'subscription':'detail',r?.future?r.sub:r?.id)+'><span class="dish" aria-hidden="true"></span>'+jadeFace(r)+'</button></div>'+arrows(1,idx>=0&&idx<all.length-1)+'</div>'
 const head='<section class="pond"><header class="head">'+title+'<div class="actions">'+actions+'</div></header>'+browse+jadeDays(t)+'</section>'
 const net=limit-out,pct=limit?Math.max(0,Math.round(out/limit*100)):0
 const budget=limit?'<button class="jade-budget '+(net<0?'over':'')+'" '+act('budget')+'><span class="budget-track"><i style="width:'+clamp(pct,0,100)+'%"></i></span><span><small>预算已用 '+(cfg.hide?'••':pct+'%')+'</small><small>'+(net<0?'超出 ':'剩余 ')+cash(Math.abs(net))+'</small></span></button>':cap('budget','设置本月预算','','jade-budget start')
 const stats='<div class="jade-totals"><button '+act('toCalendar',m)+'><small>'+parseInt(m.slice(-2))+' 月支出 '+icon('chevron-right',14)+'</small>'+amount(out,out<0?'−':'')+'</button><button '+act('searchIncome',m)+'><small>收入</small>'+amount(inc)+'</button></div>'
 const reviewLink=review?'<button class="review-note" '+act('review')+'>'+icon('circle-alert',18)+'<span>'+review+' 笔待确认</span>'+icon('chevron-right',15)+'</button>':''
 const tools=!r?'<div class="first-tools">'+cap('capture','开启自动记账','','solid')+cap('import','导入账单','','soft')+'</div>':''
 return '<div class="home jade-home">'+head+'<article class="glaze">'+pet()+stats+budget+accessBanner()+reviewLink+tools+cfg.order.map(k=>blocks[k]).join('')+'</article></div>'
}
function jadeStep(step){
 const {r,combined}=fanData(),i=combined.findIndex(x=>x.id===r?.id)
 if(i>=0&&combined[i+step]){chooseTicket(combined[i+step],step);return true}
 return false
}
function jadeTurn(dir){
 if(!motionEnabled())return
 const dt=clamp(440*Number(cfg.motion),260,520)
 $('.dish')?.animate([{transform:'rotate('+(-dir*32)+'deg)'},{transform:'rotate('+(dir*2.6)+'deg)',offset:.72},{transform:'rotate(0deg)'}],{duration:dt,easing:'cubic-bezier(.17,.76,.3,1)'})
 $('.jade-words')?.animate([{transform:'translateX('+(dir*12)+'px) scale(.96)',opacity:.15},{transform:'translateX(0) scale(1)',opacity:1}],{duration:dt*.72,easing:'cubic-bezier(.2,.72,.28,1)'})
}
function bindJade(){
 const zone=$('.jade-browse',page),dish=$('.dish',page),words=$('.jade-words',page)
 if(!zone||!dish||!words)return
 let x=0,y=0,drag=0,down=false
 zone.onpointerdown=e=>{
  if(e.target.closest('.glide'))return
  x=e.clientX;y=e.clientY;drag=0;down=true
 }
 zone.onpointermove=e=>{
  if(!down)return
  const dx=e.clientX-x,dy=e.clientY-y
  if(!drag&&Math.max(Math.abs(dx),Math.abs(dy))<8)return
  if(!drag&&Math.abs(dy)>Math.abs(dx)){down=false;return}
  if(!drag){zone.setPointerCapture(e.pointerId);dish.getAnimations().forEach(a=>a.cancel())}
  drag=dx
  if(motionEnabled()){
   dish.style.transform='rotate('+clamp(dx*.24,-34,34)+'deg)'
   words.style.transform='translateX('+clamp(dx*.13,-13,13)+'px)'
  }
 }
 function stop(cancel){
  if(!down)return
  down=false
  if(!drag)return
  suppress=Date.now()+230
  if(!cancel&&Math.abs(drag)>26&&jadeStep(drag>0?-1:1))return
  if(motionEnabled())dish.animate([{transform:dish.style.transform||'none'},{transform:'rotate(0deg)'}],{duration:310,easing:'cubic-bezier(.2,1.4,.4,1)'})
  dish.style.transform='';words.style.transform=''
 }
 zone.onpointerup=()=>stop(false);zone.onpointercancel=()=>stop(true)
}
function glazedDay(n,k,rows){
 let spent=sum(rows.filter(x=>!x.future),spend),future=rows.some(x=>x.future)
 return '<button class="day jade-day '+(k===selected?'picked ':'')+(k===today()?'today ':'')+(rows.length?'filled ':'')+(future?'due':'')+'" '+act('date',k)+' aria-label="'+n+'日 '+rows.length+'笔 '+cash(spent)+'"><b>'+n+'</b>'+(rows.length?'<i></i>':'')+'</button>'
}

