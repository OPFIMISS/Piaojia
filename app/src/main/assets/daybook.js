// A day is a local calendar day. Pending and projected bills stay out of the totals.
function dayFigures(key){
 const rows=historyDays(1,key).get(key)||[]
 const paid=sum(rows,r=>r.kind==='out'?r.amt:0)
 const refunds=sum(rows,r=>r.kind==='refund'?r.amt:0)
 return {rows,paid,refunds,income:sum(rows,earned),net:paid-refunds}
}
function peekToday(){
 const {rows,net}=dayFigures(today())
 const text=rows.length?'今日净支出':'今天还没有流水'
 return icon('receipt-text',18)+'<span>'+text+'</span>'+
  (rows.length?'<strong>'+cash(net)+'</strong><small>'+rows.length+' 笔</small>':'')
}
function dayMerchantPrompt(rows){
 const missing=rows.filter(noMerchant),next=missing[0]
 if(!next)return ''
 const info=[billTime(next),cash(next.amt)].join(' · ')
 return '<button class="day-missing" '+act('quickMerchant',next.id)+'>'+
  icon('store',18)+'<span><b>'+missing.length+' 笔待补商户</b><small>'+h(info)+'</small></span>'+
  '补充'+icon('chevron-right',15)+'</button>'
}
function dayReceipt(key){
 const d=dateOf(key),now=today()
 if(!Number.isFinite(+d)||day(d)!==key||key>now)return
 const previous=activeSheet==='dayReceipt'?focusDay:''
 const back=$('.panel-top [data-a=dayReceipt]',layer)
 const y=previous===key?$('.card-scroll',layer).scrollTop:back?.dataset.v===key?Number(back.dataset.scroll||0):0
 const {rows,paid,refunds,income,net}=dayFigures(key)
 const turn=(delta,label,arrow)=>'<button '+act('dayReceipt',day(offset(d,delta)))+' aria-label="'+label+'"'+
  (delta>0&&key===now?' disabled':'')+'>'+icon(arrow,19)+'</button>'
 const date='<div class="day-nav">'+turn(-1,'前一天','chevron-left')+
  '<time datetime="'+key+'" aria-live="polite">'+key.replaceAll('-','.')+'　'+week(d)+'</time>'+turn(1,'后一天','chevron-right')+'</div>'
 const info=cfg.showLunar&&lunarInfo(d)
 const lunar=info?'<div class="receipt-lunar">'+[info.date,info.pillars,...info.events].join(' · ')+'</div>':''
 const item=(title,value)=>'<span>'+title+'<b>'+cash(value)+'</b></span>'
 const totals='<div class="day-totals"><div><small>净支出</small>'+amount(net,net<0?'−':'')+'</div>'+
  '<span class="day-count">'+icon('receipt-text',17)+rows.length+' 笔</span></div>'+
  '<div class="day-parts">'+item('支出',paid)+item('退款',refunds)+item('收入',income)+'</div>'
 const paper='<article class="day-paper">'+date+lunar+totals+dayMerchantPrompt(rows)+'<div class="day-items">'+
  (rows.length?'':empty('receipt','这天还没有入账的小票'))+'</div></article>'
 focusDay=key
 panel('dayReceipt',key===now?'今日小票':'当日小票',paper,
  cap('dayAdd',key===now?'＋ 记一笔':'＋ 补记这天',key),false,key===now?'':cap('dayReceipt','今天','','text'))
 $('.panel',layer).classList.add('day-sheet')
 const host=$('.day-items',layer),scroll=$('.card-scroll',layer)
 styleMoney($('.day-totals .amount',layer))
 let shown=0
 const more=()=>{
  host.insertAdjacentHTML('beforeend',rows.slice(shown,shown+50).map(r=>bill(r,true,'dayBill')).join(''))
  shown+=50
 }
 do{more()}while(shown<rows.length&&y>scroll.scrollHeight-scroll.clientHeight)
 if(rows.length>shown)scroll.onscroll=()=>{if(shown<rows.length&&scroll.scrollHeight-scroll.scrollTop-scroll.clientHeight<260)more()}
 scroll.scrollTop=y
 const sheet=$('.day-paper',layer)
 bindSwipe(sheet,[[sheet,dx=>'translateX('+clamp(dx*.32,-44,44)+'px)']],step=>{
  if(step>0&&key===today())return false
  dayReceipt(day(offset(d,step)))
  return true
 },'.day-nav button')
 if(previous&&previous!==key&&motionEnabled()){
  sheet.animate([{transform:'translateX('+(previous<key?15:-15)+'px)',opacity:.55},{transform:'none',opacity:1}],
   {duration:190*cfg.motion,easing:'ease-out'})
 }
}
function dayReturnButton(key,scroll=0){
 const back=$('.panel-top button',layer)
 if(!back)return
 back.outerHTML=btn('dayReceipt','chevron-left','返回当日小票',key,'round')
 $('.panel-top button',layer).dataset.scroll=scroll
}
function openDayBill(id){
 const bill=findRow(id)
 if(!bill||day(bill.t)!==focusDay)return dayReceipt(focusDay)
 const pos=$('.card-scroll',layer).scrollTop
 detail(id)
 dayReturnButton(focusDay,pos)
}

// Reuse the existing draft editor. Only posted expenses with a merchant qualify.
function repeatShortcuts(){
 const end=dateOf(today()).setHours(24,0,0,0),start=+offset(end,-30)
 const shops=new Map()
 for(const r of data){
  if(r.t<start)break
  if(r.t>=end||r.kind!=='out'||r.state!=='posted'||r.deleted||r.future||r.planId||!r.amt)continue
  const name=merchantName(r).toLowerCase()
  if(!name)continue
  if(!shops.has(name))shops.set(name,{r,count:0})
  shops.get(name).count++
 }
 const choices=[...shops.values()].sort((a,b)=>b.count-a.count||b.r.t-a.r.t).slice(0,3)
 if(!choices.length)return ''
 return section('再记一笔')+'<div class="repeat-shops">'+choices.map(({r})=>
  '<button '+act('repeatShop',r.id)+' aria-label="再记一笔，'+h(r.n)+'，上次 '+cash(r.amt)+'">'+
  logo({...r,id:''},34)+'<b>'+h(r.n)+'</b><small>'+cash(r.amt)+'</small></button>').join('')+'</div>'
}
