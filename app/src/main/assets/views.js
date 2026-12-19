function nav(){
 const opts=[['receipt-text','概览'],['calendar-days','日历'],['chart-no-axes-column','报告'],['wallet','钱包']]
 if(cfg.skin==='jade')return jadeNav(opts)
 if(bar.dataset.layout!=='ticket'){bar.innerHTML='';bar.dataset.layout='ticket'}
 if(!bar.children.length)bar.innerHTML='<div class="rail"><span class="lens"></span>'+opts.map(([ic,n],i)=>'<button '+act('tab',i)+'>'+icon(ic,22)+'<span>'+n+'</span></button>').join('')+'</div>'+btn('search','search','搜索','','search')
 $$('.rail button').forEach((b,i)=>{b.classList.toggle('on',i===tab);b.setAttribute('aria-current',i===tab?'page':'false')})
 $('.lens').style.transform='translate3d('+(tab*100)+'%,0,0)'
}
let renderedTab=-1
const motionEnabled=()=>!!+cfg.motion&&!matchMedia('(prefers-reduced-motion: reduce)').matches
function draw(moving=false){
 resetPageMotion()
 const y=page.scrollTop,old=$('.screen',page),backwards=tab<renderedTab
 const animate=moving&&old&&motionEnabled()
 const lastBackground=animate?getComputedStyle(document.body,'::before').backgroundImage:''
 const markup=[overview,calendar,report,wallet][tab]()
 theme();nav();document.body.dataset.tab=tab
 const next=document.createElement('div');next.className='screen';next.innerHTML=markup
 const previous=document.getElementById('outgoing')
 if(previous)previous.remove()
 if(animate){
  const ghost=document.createElement('div')
  ghost.id='outgoing';ghost.setAttribute('aria-hidden','true');ghost.inert=true
  ghost.style.backgroundImage=lastBackground;ghost.style.backgroundSize='100% 100%'
  const rect=page.getBoundingClientRect()
  Object.assign(ghost.style,{left:rect.left+'px',width:rect.width+'px',height:rect.height+'px',top:rect.top+'px'})
  old.style.marginTop=-y+'px';old.getAnimations().forEach(a=>a.cancel());ghost.append(old)
  document.body.insertBefore(ghost,bar)
  const duration=clamp(280*Number(cfg.motion),190,340),sign=backwards?-1:1
  const exit=ghost.animate([{opacity:1,transform:'translate3d(0,0,0)'},{opacity:0,transform:'translate3d('+(-4*sign)+'px,'+(-6*sign)+'px,0)'}],{duration:duration*.78,easing:'cubic-bezier(.4,0,.25,1)',fill:'forwards'})
  exit.onfinish=()=>ghost.remove()
  next.animate([{opacity:0,transform:'translate3d('+(7*sign)+'px,'+(10*sign)+'px,0)'},{opacity:1,transform:'translate3d(0,0,0)'}],{duration,easing:'cubic-bezier(.18,.66,.25,1)'})
 }
 page.replaceChildren(next);page.scrollTop=moving?0:y;renderedTab=tab
 updateScrollHint()
 if(tab===0)bindTickets()
 $$('.amount',next).forEach(styleMoney)
}
function heading(title,buttons='',sub=''){
 if(cfg.skin==='jade'&&tab!==0)buttons+=btn('search','search','搜索','','round')
 return '<header class="head"><div><h1>'+h(title)+'</h1>'+(sub?'<div class="subtitle">'+h(sub)+'</div>':'')+'</div><div class="actions">'+buttons+'</div></header>'
}
function miniHead(n,r='',action='',v=''){return '<div class="minihead"><h3>'+h(n)+'</h3>'+(action?'<button '+act(action,v)+'>'+h(r)+icon('chevron-right',15)+'</button>':'<span>'+h(r)+'</span>')+'</div>'}
function empty(ic,t,b='',a=''){return '<div class="empty">'+icon(ic,33)+'<div>'+h(t)+'</div>'+(b?cap(a,b,'','text'):'')+'</div>'}
function bill(r,grouped=false,open='detail'){
 let action=r.future?'subscription':open, desc=[!r.future&&(grouped===true||cfg.skin==='jade'&&tab===1&&day(r.t)===selected)?billTime(r):short(r.t),r.future?planLabel(r):r.cat,paymentLabel(r)].filter(v=>v&&v!=='未知账户').join(' · ')
 return '<button class="bill '+(r.future?'future':'')+'" '+act(action,r.future?r.sub:r.id)+'><div class="stub-left">'+logo(r,41)+'<div class="copy"><strong>'+h(noMerchant(r)?'商户待补充':r.n)+'</strong><small>'+h(desc)+'</small></div></div><div class="stub-right '+(r.kind==='in'||r.kind==='refund'?'income':'')+'"><strong>'+h(r.future?planPrice(r):(['in','refund'].includes(r.kind)?'+':'')+cash(r.amt))+'</strong>'+(r.state==='review'?'<small class="warn">待确认</small>':r.future?'<small>待付</small>':r.orig?'<small>'+h(cfg.hide?'••••':r.currency+' '+r.orig)+'</small>':r.kind!=='out'?'<small>'+h(kinds[r.kind])+'</small>':'')+'</div></button>'
}
function list(rows){return rows.map(row=>bill(row)).join('')}
function historyDays(count,end=today()){
 const until=dateOf(end).setHours(24,0,0,0),start=+offset(until,-count),groups=new Map()
 for(const row of data){
  if(row.t<start)break
  if(row.t>=until||row.state==='review'||row.future||row.deleted)continue
  const key=day(row.t)
  if(!groups.has(key))groups.set(key,[])
  groups.get(key).push(row)
 }
 return groups
}
function historyList(count,end=today(),includeEmpty=false){
 const groups=historyDays(count,end)
 if(includeEmpty&&!groups.has(end))groups.set(end,[])
 const dates=[...groups.keys()].sort().reverse()
 if(!dates.length)return empty('receipt-text',data.length?'近 '+count+' 天没有账单':'还没有流水',data.length?'查看全部':'导入账单',data.length?'search':'import')
 return '<div class="history-days">'+dates.map(key=>{
  const rows=groups.get(key),date=dateOf(key)
  const label=key===today()?'今天':key===day(offset(Date.now(),-1))?'昨天':week(date)
  const out=sum(rows,spend),inc=sum(rows,earned)
  const summary=[out?'净支出 '+cash(out):'',inc?'收入 '+cash(inc):''].filter(Boolean).join(' · ')||rows.length+' 笔'
  return '<section class="history-day" data-day="'+key+'"><button class="history-head" '+act('dayReceipt',key)+' aria-label="'+short(date)+' '+label+'，'+h(summary)+'，查看当日小票"><b>'+short(date)+' '+label+'</b><span>'+h(summary)+'</span>'+icon('chevron-right',14)+'</button>'+(rows.length?rows.map(row=>bill(row,true)).join(''):cap('addDate','＋ 记一笔',key,'soft wide'))+'</section>'
 }).join('')+'</div>'
}
function meter(used,limit){
 if(!limit)return '<button class="budget-start" '+act('budget')+'>'+icon('target',19)+'<span>设置本月预算</span>'+icon('chevron-right',16)+'</button>'
 let left=limit-used
 return '<button class="meter '+(left<0?'excess':'')+'" '+act('budget')+'><i style="width:'+clamp(100*used/limit,0,100)+'%"></i><div><small>已用</small><strong>'+cash(used)+'</strong></div><div><small>'+(left<0?'超出':'剩余')+'</small><strong>'+cash(Math.abs(left))+'</strong></div></button>'
}
function accountAmount(a){const value=balance(a);return amount(value,value<0?'−':'')}
function accounts(all=false){
 return '<div class="account-grid">'+(all?cfg.accounts:cfg.accounts.slice(0,2)).map((a,i)=>'<button class="account c'+i%5+'" '+act('account',i)+'><div>'+(i<2&&/^(微信|支付宝)$/.test(a.n)?logo({n:a.n},24):icon(a.n==='现金'?'banknote':'credit-card',21))+'<span>'+h(a.n)+'</span></div>'+accountAmount(a)+'</button>').join('')+'</div>'
}
// A fresh ledger snapshot or a new day invalidates the ordered ticket stack.
let stackCache
function fanData(){
 const key=today()
 if(stackCache?.rows!==data||stackCache.prefs!==cfg||stackCache.day!==key){
  const paid=posted(),future=upcoming(366)
  const combined=[...paid,...future].sort((a,b)=>a.t-b.t)
  stackCache={day:key,rows:data,prefs:cfg,combined,latest:paid[0]||future[0],review:data.length-paid.length}
 }
 const {combined,latest,review}=stackCache
 const r=combined.find(row=>row.id===currentId)||latest
 currentId=r?.id||''
 return {r,combined,latest,review}
}
function weekMarkers(start,all){
 const first=new Date(start).setHours(0,0,0,0),until=+offset(first,7),days=new Set()
 for(let i=all.length-1;i>=0;i--){
  if(all[i].t<first)break
  if(all[i].t<until)days.add(day(all[i].t))
 }
 return days
}
function fan(r){
 const emptyCard=!r,seal=!r?'初见':r.future?'待付':r.kind==='in'?'收入':r.kind==='refund'?'已退':'已记' 
 const front=emptyCard?'<div class="first-mark"><span></span><span></span><span>'+icon('check',35)+'</span></div><strong>第一张小票</strong><small>从今天开始</small>':logo(r,62)+'<strong>'+h(noMerchant(r)?'商户待补充':r.n)+'</strong><small>'+h(r.future?short(r.t)+' '+week(r.t):[r.cat,paymentLabel(r)].filter(v=>v&&v!=='未知账户').join(' · '))+'</small>'
 const bottom=emptyCard?'<div class="add-first">'+icon('plus',17)+' 记一笔</div>':ticketAmount(r)+'<small>'+h(r.orig&&!cfg.hide?r.currency+' '+r.orig:r.future?planLabel(r):short(r.t)+'  '+billTime(r))+'</small>'
 return '<div class="stack" role="group" aria-label="票夹">'+[-22,22,-16,16,-10,10,-5,5].map((deg,i)=>'<div class="leaf l'+i+'" style="--deg:'+deg+'deg;--dy:'+(Math.abs(deg)*1.12)+'px;--dx:'+Math.sign(deg)*Math.abs(deg)*1.15+'px"><div></div></div>').join('')+'<button class="front" '+act(!r?'add':r.future?'subscription':'detail',r?.future?r.sub:r?.id)+'><div class="paper"><span class="serial">P J　·　'+(r?day(r.t).replaceAll('-','').slice(2):'000001')+'</span><section>'+front+'</section><div class="tear" data-seal="'+seal+'"><span class="seal-ink"><b>'+seal[0]+'</b><b>'+seal[1]+'</b></span></div><footer>'+bottom+'</footer></div></button></div>'
}
function ruler(t){
 return '<div class="ruler"><div class="marks">'+Array.from({length:13},(_,i)=>'<button '+act('scrub',day(offset(t,i-6)))+' class="'+(i===6?'here':'')+'"><i></i>'+offset(t,i-6).getDate()+'</button>').join('')+'</div><div class="needle"></div></div>'
}
function ticketTop(r,{combined,review,latest}){
 const t=r?.t||Date.now()
 if(cfg.skin==='jade')return jadeTop(r,t,combined,review)
 if(cfg.skin==='silk')return silkTop(r,t,combined,review)
 const actions=fortuneButton()+btn('capture','bot','自动记账中心','','round'+(review?' dot':''))+btn('add','plus','新增','','round')
 if(cfg.skin==='sketch')return sketchTop(r,t,combined,actions,latest)
 if(cfg.skin==='express')return expressTop(r,t,combined,actions,latest)
 const title='<button class="paper-date" '+act('jadeDate',day(t))+'><h1>'+relative(t)+'</h1><span class="subtitle">'+week(t)+' · '+short(t)+'</span></button>'
 return '<header class="head">'+homeDate(title,t)+'<div class="actions">'+actions+'</div></header><div class="deck">'+fan(r)+ruler(t)+'</div>'
}
function overview(){
 const stack=fanData(),{r,review}=stack,t=r?.t||Date.now(),m=month(t),rs=rowsFor(m),out=sum(rs,spend),inc=sum(rs,earned),subs=upcoming(90)
 const top='<div class="ticket-top">'+ticketTop(r,stack)+'</div>'
 let blocks={accounts:accounts(),recent:miniHead('最近账单 · 7 天','全部','search')+historyList(7),subs:miniHead('周期账单',subs.length?subs.length+' 笔':'管理','subs')+(subs.length?list(subs.slice(0,3)):cap('planTemplates','＋ 添加周期账单','','soft wide'))}
 if(cfg.skin==='sketch')return sketchOverview(r,m,out,inc,review,blocks,top)
 if(cfg.skin==='express')return expressOverview(r,m,out,inc,review,blocks,top)
 if(cfg.skin==='silk')return silkOverview(r,m,out,inc,review,blocks,top)
 if(cfg.skin==='jade')return jadeOverview(r,m,out,inc,review,blocks,top)
 return '<div class="home">'+top+'<article class="summary"><button class="handle" '+act('expand')+' aria-label="展开月报"></button>'+pet()+'<div class="monthly"><div><button '+act('toCalendar',m)+' class="eyebrow">'+Number(m.slice(5))+'月支出 '+icon('chevron-right',13)+'</button><div>'+amount(out,out<0?'−':'')+'</div></div><div class="income-caption">'+rs.length+' 笔'+(inc?'<small>收入 '+cash(inc)+'</small>':'')+'</div></div>'+meter(out,limitOf(m))+accessBanner()+(review?'<button class="review-note" '+act('review')+'>'+icon('circle-alert',18)+'<span>'+review+' 笔待确认</span>'+icon('chevron-right',15)+'</button>':'')+(!r?'<div class="first-tools">'+cap('capture','开启自动记账','','solid')+cap('import','导入账单','','soft')+'</div>':'')+cfg.order.map(x=>blocks[x]).join('')+'</article></div>'
}
function chooseTicket(r,dir=1,stack=fanData()){
 if(!r)return
 const top=$('.ticket-top',page)
 currentId=r.id
 if(top&&stack.r&&month(r.t)===month(stack.r.t)){
  resetPageMotion()
  top.innerHTML=ticketTop(r,stack)
  $$('.amount',top).forEach(styleMoney)
  bindTickets()
 }else draw()
 page.scrollTop=0
 if(cfg.skin==='jade'){jadeTurn(dir);return}
 if(cfg.skin==='silk'){silkTurn(dir);return}
 if(cfg.skin==='express'||cfg.skin==='sketch'){expressTurn(dir);return}
 if(motionEnabled())$('.front')?.animate([{transform:'translateX('+dir*45+'px) rotate('+dir*8+'deg) scale(.94)',opacity:.4},{transform:'translateX('+dir*-4+'px) rotate('+dir*-.9+'deg) scale(1.02)',offset:.7},{transform:'none',opacity:1}],{duration:360,easing:'cubic-bezier(.2,.75,.28,1)'})
}
function stepTicket(step,days=0){
 const stack=fanData(),{r,combined}=stack
 if(!r)return false
 const index=combined.indexOf(r)
 let next=combined[index+step]
 if(days){
  const target=+offset(r.t,days*step)
  let best=Infinity
  for(let i=index+step;combined[i];i+=step){
   const item=combined[i],gap=Math.abs(item.t-target)
   if(gap>best)break
   if(item.t!==r.t&&gap<best){next=item;best=gap}
  }
 }
 if(!next)return false
 chooseTicket(next,step,stack)
 return true
}
function calendarAnchor(key){
 const current=month(Date.now())
 if(key===current)return today()
 return key<current?day(new Date(Number(key.slice(0,4)),Number(key.slice(5)),0)):key+'-01'
}
function calendar(){
 let d=dateOf(selected),key=month(d),year=d.getFullYear(),mon=d.getMonth(),days=new Date(year,mon+1,0).getDate(),first=(new Date(year,mon,1).getDay()+6)%7
 let period=viewYear?String(year):key,from=viewYear?year+'-01-01':key+'-01'
 let all=posted(),rs=all.filter(r=>day(r.t).startsWith(period)),future=upcoming(viewYear?366:31,from<today()?today():from).filter(r=>day(r.t).startsWith(period)),since=sum(rs,spend),dayRows=[...rs,...future].filter(r=>day(r.t)===selected)
 const grouped=new Map();for(const r of [...rs,...future]){let k=day(r.t);if(!grouped.has(k))grouped.set(k,[]);grouped.get(k).push(r)}
 let cells=Array.from({length:days+first},(_,i)=>{
 if(i<first)return '<div></div>';let n=i-first+1,k=key+'-'+pad(n),rr=grouped.get(k)||[]
 if(cfg.skin==='jade')return glazedDay(n,k,rr)
 return '<button class="day '+(k===selected?'picked ':'')+(k===today()?'today ':'')+(rr.length?'has ':'')+(rr.length>1?'pile':'')+'" '+act('date',k)+' aria-label="'+n+'日 '+rr.length+'笔">'+(rr.length?logo(rr[0],35):n)+(rr.length?'<small>'+n+'</small>':'')+'</button>'
 }).join('')
 let grid=viewYear?'<div class="year-grid">'+Array.from({length:12},(_,i)=>'<button '+act('toCalendar',year+'-'+pad(i+1))+'><b>'+(i+1)+' 月</b><small>'+cash(sum(rs.filter(r=>new Date(r.t).getMonth()===i),spend))+'</small></button>').join('')+'</div>':'<div class="days">'+'一二三四五六日'.split('').map(x=>'<div class="dow">'+x+'</div>').join('')+cells+'</div>'
 const upcomingRows=viewYear?future:future.filter(row=>day(row.t)!==selected)
 const plans=upcomingRows.length?miniHead('周期账单',upcomingRows.length+' 笔','subs')+list(upcomingRows.slice(0,5)):''
 const monthLink=miniHead(selected===today()?'近 14 天':'截至 '+short(d)+' · 14 天',mon+1+'月流水','searchMonth')
 const scheduled=dayRows.filter(row=>row.future)
 const stream=viewYear?miniHead('全年流水',rs.length+' 笔','searchMonth')+(rs.length?list(rs.slice(0,35)):empty('calendar-days','这段时间没有账单')):
  selected>today()?miniHead(short(d)+' '+week(d),mon+1+'月流水','searchMonth')+(dayRows.length?list(dayRows):cap('addDate','＋ 记一笔',selected,'soft wide')):
  monthLink+list(scheduled)+historyList(14,selected,true)
 return '<div class="cal">'+heading(viewYear?year+' 年':mon+1+'月',btn('prev','chevron-left','上一期','','round low')+btn('next','chevron-right','下一期','','round low')+cap('year',viewYear?'月':'年','','round year'),viewYear?'':String(year))+'<div class="cal-total"><div><small>'+rs.length+' 笔</small>'+amount(since,since<0?'−':'')+'</div><span>'+(future.length?'预计 '+planTotal(future):'')+'</span></div><div class="calendar-box">'+grid+(viewYear?'':calendarSeason(selected))+'</div><div class="stream">'+stream+plans+'</div></div>'
}
function report(){
 const key=range==='year'?pivot.slice(0,4):pivot.slice(0,7),rs=rowsFor(key),out=sum(rs,spend),inc=sum(rs,earned),groups={}
 for(const r of rs)if(spend(r))groups[r.cat]=(groups[r.cat]||0)+spend(r)
 let ordered=Object.entries(groups).sort((a,b)=>b[1]-a[1]),d=dateOf(pivot),n=range==='year'?12:new Date(d.getFullYear(),d.getMonth()+1,0).getDate()
 const series=Array.from({length:n},(_,i)=>sum(rs.filter(r=>(range==='year'?new Date(r.t).getMonth():new Date(r.t).getDate()-1)===i),spend)),max=Math.max(...series,1)
 let stops=[],end=0,positive=sum(ordered,p=>Math.max(0,p[1]))
 for(let [cat,v] of ordered.filter(x=>x[1]>0)){let next=end+v*100/positive;stops.push(getCat(cat)[1]+' '+end+'% '+next+'%');end=next}
 return '<div class="plain reports">'+heading('报告',btn('period','chevron-left','上一期','-1','round')+cap('range',range==='year'?'年':'月','','round')+btn('period','chevron-right','下一期','1','round'),range==='year'?key+'年':key.slice(0,4)+'年 '+Number(key.slice(5))+'月')+'<article class="statement"><div class="kicker">净支出</div>'+amount(out,out<0?'−':'')+'<div class="twins"><div>收入 <b>'+cash(inc)+'</b></div><div>结余 <b>'+cash(inc-out)+'</b></div></div><div class="hist">'+series.map((v,i)=>'<button '+act('chartDay',i+1)+' style="--height:'+Math.max(3,100*v/max)+'%" aria-label="'+(i+1)+' '+cash(v)+'"><i></i></button>').join('')+'</div><div class="ticks"><span>1'+(n===12?'月':'日')+'</span><span>'+Math.floor(n/2)+'</span><span>'+n+(n===12?'月':'日')+'</span></div></article>'+miniHead('支出分布',rs.length+' 笔')+(ordered.length?'<div class="distribution"><div class="ring" style="background:conic-gradient('+(stops.join(',')||'var(--line),var(--line)')+')"><div>'+icon('chart-pie',24)+'<b>'+ordered.length+' 类</b></div></div><div class="legend">'+ordered.slice(0,4).map(([c,v])=>'<div><i style="background:'+getCat(c)[1]+'"></i>'+h(c)+'<b>'+Math.round(Math.max(v,0)*100/(positive||1))+'%</b></div>').join('')+'</div></div>'+ordered.map(([c,v])=>row('categoryReport',getCat(c)[0],c,cash(v),c,getCat(c)[1])).join(''):empty('chart-pie','还没有支出'))+shopSummary(rs)+miniHead('周期账单与预算')+row('subs','repeat-2','未来 30 天',planTotal(upcoming(29)))+row('budget','target','本月预算',cfg.budget?cash(cfg.budget):'设置')+row('aiReport','sparkles','AI 消费分析','按需生成')+'</div>'
}
function wallet(){
 let total=sum(cfg.accounts,balance)
 return '<div class="plain wallet">'+heading('钱包',btn('settings','settings','设置','','round'))+'<button class="identity" '+act('appearance')+'>'+(cfg.avatar?'<img src="media/avatar?v='+Number(cfg.avatar)+'">':'<span>'+icon('user-round',24)+'</span>')+'<div><b>'+h(cfg.user||'我的票夹')+'</b><small>'+cfg.accounts.length+' 个账户</small></div>'+icon('chevron-right',18)+'</button><div class="wealth"><div class="eyebrow">账本余额 '+btn('hide',cfg.hide?'eye-off':'eye','金额显隐')+'</div>'+amount(total,total<0?'−':'')+'</div>'+accounts(true)+walletRoutes()+'<div class="first-tools">'+cap('account','＋ 添加账户','','soft')+cap('move','账户互转','','soft')+'</div>'+miniHead('管理')+'<section class="rows">'+row('capture','bot','自动记账',data.filter(r=>r.state==='review').length+' 笔待确认')+row('import','scan-line','导入与识别','图片 · 账单')+row('subs','calendar-clock','周期账单',cfg.subs.filter(s=>!s.paused).length+' 项')+row('budget','piggy-bank','预算',cfg.budget?cash(cfg.budget):'未设置')+row('fortune','scroll-text','每日一签',hasDraw()?'查看今日签':'抽一签')+pigWallet()+row('categories','shapes','分类与规则','')+row('backup','archive','数据与备份','')+'</section></div>'
}
function row(action,ic,title,value='',v='',color=''){
 return '<button class="row" '+act(action,v)+'><span class="ric" '+(color?'style="color:'+h(color)+'"':'')+'>'+icon(ic,20)+'</span><span class="row-title">'+h(title)+'</span><span class="value">'+h(value)+'</span>'+icon('chevron-right',16,'arrow')+'</button>'
}


