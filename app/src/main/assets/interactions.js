// Vertical drags use passive touch events. WebView cancels pointer events when
// native scrolling begins, including at the very top of an overflow container.
const pullTip=$('#pull-tip'),petTalk=$('#pet-talk')
let pull=null,returning=null,paintFrame=0,lastScroll=0,coastingUntil=0
let petPress=null,talkTimer=0,topTab=null,suppress=0
let cancelSwipe=null,quickTap=null
function scrollPage(top){
 coastingUntil=0
 page.scrollTo({top,behavior:motionEnabled()?'smooth':'auto'})
}
function updateScrollHint(){
 const current=page.scrollTop>Math.max(180,Math.min(350,innerHeight*.4))?$('.rail [aria-current=page]',bar):null
 if(current===topTab)return
 if(topTab){
  topTab.classList.remove('go-top')
  topTab.removeAttribute('aria-label')
  $('.up-symbol',topTab)?.remove()
 }
 topTab=current
 if(current){
  current.setAttribute('aria-label',current.textContent+'，回到顶部')
  current.insertAdjacentHTML('afterbegin',icon('arrow-up-from-line',21,'up-symbol'))
  current.classList.add('go-top')
 }
}
function hideTalk(){
 clearTimeout(talkTimer)
 petTalk.textContent=''
}
function stopPress(){
 if(!petPress)return
 clearTimeout(petPress.timer)
 petPress.button.classList.remove('pressed','held')
 if(petPress.held)hideTalk()
 petPress=null
}
function clearPull(){
 cancelAnimationFrame(paintFrame);paintFrame=0
 if(pull)pull.home.style.transform=''
 pull=null
 returning?.cancel();returning=null
 pullTip.hidden=true;pullTip.textContent=''
}
function resetPageMotion(){
 coastingUntil=0
 cancelSwipe?.();quickTap=null
 stopPress();hideTalk();clearPull()
}
function beginPull(point,id){
 if(tab!==0||activeSheet||drawer||!motionEnabled()||point.target?.closest('input,textarea,select,a'))return
 const home=$('.home',page)
 if(!home)return
 clearPull()
 pull={home,id,x:point.clientX,y:point.clientY,distance:0,locked:false}
}
function movePull(point,id){
 if(!pull||pull.id!==id)return
 if(page.scrollTop>1){
  if(pull.locked)return clearPull()
  pull.y=point.clientY;pull.x=point.clientX
  return
 }
 const dy=point.clientY-pull.y,dx=Math.abs(point.clientX-pull.x)
 if(!pull.locked){
  if(Math.max(Math.abs(dy),dx)<8)return
  if(dy<=dx)return clearPull()
  pull.locked=true
  stopPress();hideTalk()
  if(id!=='touch')page.setPointerCapture(id)
  pullTip.innerHTML=peekToday()
 }
 // Friction rises continuously, with no sudden stop on a long drag.
 pull.distance=88*(1-Math.exp(-Math.max(0,dy-7)/139))
 if(paintFrame)return
 paintFrame=requestAnimationFrame(()=>{
  paintFrame=0
  if(!pull)return
  const y=pull.distance
  pull.home.style.transform='translate3d(0,'+y+'px,0)'
  pullTip.hidden=y<22
  pullTip.style.opacity=clamp((y-22)/28,0,1)
  pullTip.style.transform='translate3d(-50%,'+Math.min(0,(y-55)*.55)+'px,0)'
 })
}
function springHome(home,y,fling=false){
 if(!home||!motionEnabled()||y<1)return
 const move=d=>'translate3d(0,'+d+'px,0)'
 const frames=fling?[{transform:move(0)},{transform:move(y),offset:.27,easing:'ease-out'}]:[{transform:move(y)}]
 frames.push({transform:move(-y*.043),offset:.66,easing:'ease-in-out'},{transform:move(0)})
 returning=home.animate(frames,{duration:(fling?265:335)*cfg.motion,easing:'cubic-bezier(.21,.77,.34,1)'})
 returning.onfinish=()=>{returning=null}
}
function endPull(id,cancel=false){
 if(!pull||pull.id!==id)return
 const {home,locked,distance}=pull
 clearPull()
 if(locked){
  suppress=Date.now()+320
  if(!cancel)springHome(home,distance)
 }else if(!cancel&&id==='touch'&&page.scrollTop>0)coastingUntil=performance.now()+1100
}
function showTalk(button,text){
 hideTalk()
 petTalk.textContent=text
 const box=button.getBoundingClientRect(),w=petTalk.offsetWidth
 const center=box.left+box.width/2,left=clamp(center-w/2,10,innerWidth-w-10)
 petTalk.style.left=left+'px'
 petTalk.style.top=Math.max(8,box.top-13)+'px'
 petTalk.style.setProperty('--tail',clamp(center-left,15,w-15)+'px')
 talkTimer=setTimeout(hideTalk,1850)
}
function hopPet(button,taps=1){
 if(!button||!motionEnabled())return
 const blob=$('i',button)
 if(!blob)return
 blob.hop?.cancel()
 const high=taps>=3?23:14,tilt=taps%2?7:-7
 blob.hop=blob.animate([
  {transform:'scale(1.1,.82)'},{transform:'scale(1.16,.71)',offset:.1},
  {transform:'translateY(-'+high+'px) scale(.91,1.12) rotate('+tilt+'deg)',offset:.43},
  {transform:'scale(1.11,.86)',offset:.76},{transform:'scale(.98,1.03)',offset:.9},{transform:'none'}
 ],{duration:(taps>=3?460:365)*cfg.motion,easing:'ease-out'})
}
function playPet(button){
 const taps=Number(button.dataset.taps||0)+1
 clearTimeout(button.rest)
 button.dataset.taps=taps
 if(taps===5&&!activeSheet){
  button.dataset.taps=0;button.classList.remove('delighted');dailyPig();return
 }
 button.classList.toggle('delighted',taps>=3)
 hopPet(button,taps)
 if(!activeSheet){
  const hour=new Date().getHours()
  const greeting=hour<6?'嘘，星星还没睡。':hour<11?'早呀，今天也在。':hour<14?'午饭吃了什么？':hour<18?'伸个懒腰吧。':'晚上好，辛苦啦。'
  const voices={mint:'薄荷叶长高了一点！',peach:'今天是桃子味的。',pudding:'晃一晃，别洒啦！',star:'接住一颗星。',aqua:'咕噜，冒个泡。',ash:'我醒着呢……'}
  const voice=Object.keys(voices).find(k=>button.classList.contains(k))
  const seasonal={'冬至':'饺子还是汤圆？我都想吃。','除夕':'最后一张小票，收好啦。','春节':'过年好，接住这份福气！','元旦':'新年第一跳！','立春':'小芽冒头啦。','中秋节':'月亮和我，谁更圆？','端午节':'粽叶里藏着什么？','夏至':'今天的阳光好长呀。','元宵节':'我可不是小汤圆。'}
  const occasion=cfg.showLunar&&lunarInfo(Date.now())?.events.find(s=>seasonal[s])
  showTalk(button,[seasonal[occasion]||greeting,'长按我，看今日小票',voices[voice]||'再跳一下！','再戳一下，猜谁来？'][taps-1])
 }
 button.rest=setTimeout(()=>{button.dataset.taps=0;button.classList.remove('delighted')},1500)
}
// Lock one axis per gesture. Keep vertical scrolling native, even over a ticket.
function bindSwipe(zone,parts,change,skip=''){
 let start=null
 const stop=commit=>{
  if(!start)return
  const {locked,dx,origin}=start
  start=null
  cancelSwipe=null
  if(!locked)return
  suppress=Date.now()+280
  const advance=commit&&Math.abs(dx)>=31
  for(const [node] of parts){
   const from=node.style.transform
   node.style.transform=''
   node.style.transition=''
   if(from&&motionEnabled()&&!advance)settle(node,from)
  }
  if(advance&&!change(dx>0?-1:1,dx,origin)&&motionEnabled()){
   for(const [node,transform] of parts)settle(node,transform(dx))
  }
 }
 const settle=(node,from)=>node.animate([{transform:from},{transform:'none'}],
  {duration:245*cfg.motion,easing:'cubic-bezier(.22,1.17,.38,1)'})
 zone.onpointerdown=e=>{
  if(!e.isPrimary||e.button!==0||skip&&e.target.closest(skip))return
  cancelSwipe?.()
  start={id:e.pointerId,x:e.clientX,y:e.clientY,origin:e.target,dx:0,locked:false}
  cancelSwipe=()=>stop(false)
 }
 zone.onpointermove=e=>{
  if(start?.id!==e.pointerId)return
  const dx=e.clientX-start.x,dy=e.clientY-start.y
  if(!start.locked){
   if(Math.max(Math.abs(dx),Math.abs(dy))<8)return
   if(Math.abs(dx)<Math.abs(dy))return stop(false)
   start.locked=true
   clearPull();hideTalk()
   zone.setPointerCapture(e.pointerId)
   if(motionEnabled())for(const [node] of parts){
    node.getAnimations().forEach(a=>a.cancel())
    node.style.transition='none'
   }
  }
  start.dx=dx
  if(motionEnabled())for(const [node,transform] of parts)node.style.transform=transform(dx)
 }
 zone.onpointerup=zone.onpointercancel=zone.onlostpointercapture=e=>{
  if(e.type==='lostpointercapture'&&e.target!==zone)return
  if(start?.id===e.pointerId)stop(e.type==='pointerup')
 }
 zone.onpointerleave=e=>{if(start?.id===e.pointerId&&!start.locked)stop(false)}
}
function bindTickets(){
 const zone=$('.deck,.pass-deck,.silk-picture,.jade-browse',page)
 if(!zone)return
 const translate=(dx,ratio,limit)=>'translateX('+clamp(dx*ratio,-limit,limit)+'px)'
 const rotate=(dx,ratio,limit)=>' rotate('+clamp(dx*ratio,-limit,limit)+'deg)'
 let parts
 if(cfg.skin==='jade')parts=[
  [$('.dish',zone),dx=>rotate(dx,.24,34)],
  [$('.jade-words',zone),dx=>translate(dx,.13,13)]
 ]
 else if(cfg.skin==='silk')parts=[[$('.silk-entry',zone),dx=>translate(dx,.26,27)]]
 else if(cfg.skin==='express'||cfg.skin==='sketch')parts=[
  [$('.pass-card,.sketch-card',zone),dx=>translate(dx,.64,112)+rotate(dx,.026,5)]
 ]
 else parts=[
  [$('.front',zone),dx=>translate(dx,.54,114)+rotate(dx,.075,16)],
  [$('.marks',zone),dx=>translate(dx,.68,92)]
 ]
 bindSwipe(zone,parts,(step,dx,origin)=>{
  const days=origin.closest('.ruler')?Math.max(1,Math.round(Math.abs(dx)/39)):0
  if(stepTicket(step,days))return true
  if(currentId)toast(step>0?'已经是最后一张':'已经是第一张')
  return false
 },'.glide,.head,.silk-step')
}
// The title is the only drag handle. Scrolling content and title buttons remain independent.
function bindPanelDrag(sheet){
 const handle=$('.panel-top',sheet)
 let start=null,dy=0
 handle.onpointerdown=e=>{
  if(!e.isPrimary||e.button!==0||e.target.closest('button'))return
  start=e.clientY;dy=0
  handle.setPointerCapture(e.pointerId)
 }
 handle.onpointermove=e=>{
  if(start===null||!e.isPrimary)return
  dy=Math.max(0,e.clientY-start-5)
  if(!motionEnabled())return
  sheet.classList.add('steady')
  sheet.style.transform='translate3d(0,'+dy*.8+'px,0)'
 }
 handle.onpointerup=handle.onpointercancel=handle.onlostpointercapture=e=>{
  if(start===null||!e.isPrimary||e.type==='lostpointercapture'&&e.target!==handle)return
  start=null
  if(dy>65&&e.type==='pointerup')window.back()
  if(!sheet.isConnected)return
  if(dy&&motionEnabled())sheet.animate([{transform:sheet.style.transform},{transform:'none'}],
   {duration:220*cfg.motion,easing:'cubic-bezier(.2,1.2,.32,1)'})
  sheet.style.transform=''
 }
}
function bindPageMotion(){
 // A WebView can omit click on the first tap after a swipe. Resolve short
 // presses on the paging controls once, leaving mouse and keyboard clicks native.
 document.addEventListener('pointerdown',e=>{
  quickTap=null
  if(!e.isPrimary)return resetPageMotion()
  suppress=0
  if(e.pointerType!=='touch')return
  const button=e.target.closest('.day-nav button,.pass-nav button,.glide,.silk-step button,.marks button,.water-week button,.silk-week button')
  if(button&&!button.disabled)quickTap={button,id:e.pointerId,x:e.clientX,y:e.clientY}
 },{capture:true,passive:true})
 document.addEventListener('pointermove',e=>{
  if(quickTap?.id===e.pointerId&&Math.hypot(e.clientX-quickTap.x,e.clientY-quickTap.y)>8)quickTap=null
 },{capture:true,passive:true})
 document.addEventListener('pointercancel',()=>{quickTap=null},true)
 document.addEventListener('pointerup',e=>{
  if(quickTap?.id!==e.pointerId)return
  const {button}=quickTap
  quickTap=null
  if(button.isConnected&&button.contains(e.target)){
   suppress=Date.now()+320
   activateButton(button)
  }
 },true)
 page.addEventListener('pointerdown',e=>{
  if(!e.isPrimary||e.button!==0||activeSheet||drawer)return
  coastingUntil=0
  if(e.pointerType!=='touch')beginPull(e,e.pointerId)
  const button=e.target.closest('.home [data-a=pet]')
  if(!button)return
  stopPress()
  const press=petPress={button,id:e.pointerId,x:e.clientX,y:e.clientY}
  $('i',button)?.hop?.cancel()
  button.setPointerCapture(e.pointerId)
  button.classList.add('pressed')
  press.timer=setTimeout(()=>{
   if(!button.isConnected||activeSheet||drawer||petPress!==press)return
   press.held=true;button.classList.add('held')
   showTalk(button,'松开看今日小票')
   if(native&&cfg.haptic)bridge('tap',{level:cfg.haptic})
  },480)
 })
 page.addEventListener('contextmenu',e=>{if(e.target.closest('[data-a=pet]'))e.preventDefault()})
 page.addEventListener('pointermove',e=>{
  if(petPress?.id===e.pointerId&&Math.hypot(e.clientX-petPress.x,e.clientY-petPress.y)>10){
   suppress=Date.now()+320;stopPress()
  }
  if(e.pointerType!=='touch')movePull(e,e.pointerId)
 },{passive:true})
 const finish=e=>{
  const cancelled=e.type!=='pointerup'
  if(e.pointerType!=='touch')endPull(e.pointerId,cancelled)
  if(petPress?.id!==e.pointerId)return
  const {held,button}=petPress
  stopPress()
  if(cancelled)return
  // Some WebViews omit the synthetic click immediately after a swipe.
  if(held||e.pointerType==='touch'){
   suppress=Date.now()+420
   if(held)dayReceipt(today())
   else activateButton(button)
  }
 }
 page.addEventListener('pointerup',finish)
 page.addEventListener('pointercancel',finish)
 page.addEventListener('lostpointercapture',e=>{if(e.target===page||e.target===petPress?.button)finish(e)})
 page.addEventListener('touchstart',e=>{
  if(e.touches.length===1)beginPull(e.touches[0],'touch')
  else resetPageMotion()
 },{passive:true})
 page.addEventListener('touchmove',e=>{if(e.touches.length===1)movePull(e.touches[0],'touch')},{passive:true})
 page.addEventListener('touchend',()=>endPull('touch'),{passive:true})
 page.addEventListener('touchcancel',()=>endPull('touch',true),{passive:true})
 page.addEventListener('scroll',()=>{
  const y=page.scrollTop
  if(tab===0&&y<=0&&lastScroll>3&&coastingUntil>performance.now()&&!activeSheet&&!pull&&!returning){
   coastingUntil=0
   springHome($('.home',page),clamp(lastScroll*.22,5,15),true)
  }
  lastScroll=y
  if(petTalk.textContent)hideTalk()
  updateScrollHint()
 },{passive:true})
 window.addEventListener('resize',()=>{resetPageMotion();updateScrollHint()})
 window.addEventListener('blur',resetPageMotion)
 document.addEventListener('visibilitychange',resetPageMotion)
 matchMedia('(prefers-reduced-motion: reduce)').addEventListener?.('change',resetPageMotion)
}
