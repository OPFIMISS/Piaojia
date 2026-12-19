// Evidence belongs to an import preview. It is never persisted with a bill.
const statementEvidence=new WeakMap()
let reconciliation=null
function merchantReadiness(){
 if(!native)return ''
 let link='recognitionLog',key='',title='通知和无障碍已连接',hint='可在本机核对支付结果',iconName='circle-check'
 if(!cfg.access||!status.page){
  link='permit';key='page';iconName='scan-text'
  title=!cfg.access?'无障碍记账已暂停':status.pageEnabled?'无障碍已授权，服务未连接':'无障碍记账未开启'
  hint='通知没写店名时，支付页可以补充'
 }else if(!cfg.listen||!status.notice){
  link='permit';key='notice';iconName='bell-ring'
  title=!cfg.listen?'通知记账已暂停':status.noticeEnabled?'支付通知服务未连接':'通知记账未开启'
  hint='支付页关闭后，通知仍能补充交易信息'
 }else if(status.api>=34&&!status.windowOcr){
  link='windowOcr';iconName='scan-eye';title='已接通文字识别，窗口识图未开启';hint='店名只显示在图片里时，需要单独授权'
 }else if(status.api>=34&&!status.windowEarly){
  link='windowOcr';iconName='scan-eye';title='入账后识图已开启';hint='支付页关得快？可提前识别成功页'
 }else if(status.api>=34){
  title='支付窗口识图已开启';hint=status.windowPage?'通知和页面记下的支出都可补全':'仅补全有通知的支出'
 }else hint='当前系统可读取支付页文字，无法单独识别窗口图像'
 return '<button class="merchant-ready" '+act(link,key)+'>'+icon(iconName,21)+'<span><b>'+h(title)+'</b><small>'+h(hint)+'</small></span>'+icon('chevron-right',16)+'</button>'
}
function merchantOutcome(id){
 if(!native)return ''
 const draft=bridge('merchantDraft',{id}).n
 const events=draft?[]:readLog().events.filter(e=>e.id===id)
 if(!draft&&!events.length)return ''
 const reason=draft?'支付页读到一个商户，金额未能核对':events[events.length-1].reason
 return '<button class="merchant-outcome" '+act(draft?'quickMerchant':'recognitionLog',id)+'><span>'+
  h(reason)+'</span><b>'+(draft?'核对':'看日志')+icon('chevron-right',14)+'</b></button>'
}
function missingMerchants(){
 const rows=data.filter(noMerchant)
 const out=rows.filter(r=>r.kind==='out').length
 const tools=out?'<div class="rows">'+row('matchFiles','file-spreadsheet','从官方账单补商户','只补原账')+'</div>':''
 panel('missing','待补商户',tools+(rows.length?section(rows.length+' 笔待补充')+list(rows):empty('check','商户已补齐')),'',true,'','capture')
}
function quickNames(target){
 const result=[],seen=new Set()
 const add=(n,reason)=>{
  if(!n||seen.has(n)||n.length>80||noMerchant({...target,n}))return
  seen.add(n);result.push({n,reason,cat:autoCat(n,target.kind),kind:target.kind})
 }
 if(native){
  const name=bridge('merchantDraft',{id:target.id}).n
  if(name)add(name,'支付页候选 · 未读到页面金额，请核对')
 }
 const recent=data.filter(b=>!b.deleted&&!b.future&&b.state!=='review'&&b.t<target.t&&target.t-b.t<120*86400000&&
  b.kind===target.kind&&b.channel===target.channel&&merchantName(b))
 for(const same of [true,false])for(const r of recent){
  if(result.length>=4)return result
  if((r.amt===target.amt)===same)add(r.n,(same?'曾付同一金额':'最近交易')+' · '+short(r.t))
 }
 return result
}
function returnToDayAfterPayee(){
 if(activeSheet!=='fillMerchant'||!merchantPick?.fromDay)return false
 const key=merchantPick.fromDay
 merchantPick=null
 dayReceipt(key)
 return true
}
function quickMerchant(id){
 const target=findRow(id)
 if(!target||!noMerchant(target))return toast('这笔账已变更')
 const names=quickNames(target)
 const fromDay=activeSheet==='dayReceipt'?focusDay:''
 if(fromDay&&day(target.t)!==fromDay)return dayReceipt(fromDay)
 merchantPick={mode:'quick',index:-1,items:names,target:{...target},fromDay}
 const options=names.map((r,i)=>merchantChoice(i,r.n,r.reason,r,false)).join('')
 const header='<div class="payee-head"><span>'+icon('receipt-text',21)+h(target.channel)+' · '+h(day(target.t))+' '+h(billTime(target))+'</span><b>'+cash(target.amt)+'</b></div>'
 panel('fillMerchant','补充商户',header+field('payeeName','商户名称','','text','输入商户名称','maxlength="80"')+
  (options?section('选择候选后核对')+'<div class="rows" role="radiogroup">'+options+'</div>':'')+
  hint('只补这笔，保留原时间、金额和已选分类。'),payeeFooter(),false,'',fromDay?'close':'')
 const save=$('[data-a=savePayee]',layer)
 save.disabled=true
 form('payeeName').oninput=()=>{
  save.disabled=!val('payeeName')
  if(names[merchantPick.index]?.n!==val('payeeName')){
   merchantPick.index=-1
   for(const el of $$('.payee-option',layer))el.setAttribute('aria-checked','false')
  }
 }
 if(!names.length)form('payeeName').focus()
}
function statementMatches(){
 const refs=new Map(),times=new Map(),hits=new Map(),blocked=new Set(),ambiguous=new Set()
 const add=(map,k,v)=>{if(!map.has(k))map.set(k,[]);map.get(k).push(v)}
 const base=r=>[r.channel,r.kind,r.amt].join('|')
 const minute=r=>Math.floor(r.t/60000)
 for(const bill of data){
  if(bill.deleted||bill.future||bill.kind!=='out'||!bill.amt)continue
  if(bill.ref)add(refs,bill.channel+'|'+bill.ref,bill)
  if(!bill.timeUnknown)add(times,base(bill)+'|'+minute(bill),bill)
 }
 for(const source of incoming){
  const proof=statementEvidence.get(source)
  if(!proof||source.skip||source.kind!=='out'||!source.amt)continue
  const exact=source.ref?refs.get(source.channel+'|'+source.ref)||[]:[]
  const pool=exact.length?exact:[-2,-1,0,1,2].flatMap(delta=>times.get(base(source)+'|'+(minute(source)+delta))||[])
  const possible=pool.filter(b=>b.amt===source.amt&&b.kind===source.kind&&b.channel===source.channel&&
   (!source.ref||!b.ref||source.ref===b.ref)&&(exact.length||proof.clock&&Math.abs(source.t-b.t)<=90000))
  // An automatic entry may already have a corrected or shortened name.
  if(possible.some(b=>['通知','页面'].includes(b.src)))blocked.add(source)
  if(!possible.some(noMerchant))continue
  blocked.add(source)
  for(const bill of possible){
   if(!noMerchant(bill))continue
   if(possible.length!==1||!proof.valid){
    ambiguous.add(bill.id)
    continue
   }
   add(hits,bill.id,{bill,source,byRef:!!exact.length,checked:true})
  }
 }
 const matches=[]
 for(const [id,links] of hits){
  if(links.length===1&&!ambiguous.has(id))matches.push(links[0])
  else ambiguous.add(id)
 }
 matches.sort((a,b)=>b.bill.t-a.bill.t)
 return {matches,blocked,skipped:ambiguous.size}
}
function pickStatements(){
 if(!native)return toast('请在 Android 应用中选择解压后的账单')
 bridge('pick',{type:'files',target:'merchant-batch'})
}
function reviewMatches(fromImport=false,recheck=false){
 const {matches,skipped}=statementMatches()
 reconciliation={matches,fromImport}
 const intro=matches.length?'只更新勾选的商户，保留金额、时间和已选分类。':'没有可安全匹配的待补账单。请检查微信或支付宝账单的日期范围。'
 const content=matches.map(({bill,source,byRef},i)=>{
  const gap=Math.round(Math.abs(bill.t-source.t)/1000)
  const tag=byRef?'交易号一致':gap?'相差 '+gap+' 秒':'时间一致'
  return '<label class="match-record">'+logo(source,37)+'<span><b>'+h(source.n)+'</b><small>'+
   h(short(bill.t)+' '+billTime(bill)+' · '+bill.channel)+'</small><small>'+h(tag)+'</small></span><strong>'+h(cash(bill.amt))+
   '</strong><input class="check" type="checkbox" data-match="'+i+'" checked aria-label="补充为'+h(source.n)+'"></label>'
 }).join('')
 const tools=matches.length?'<div class="inline match-tools">'+cap('matchAll','全选','','pill')+cap('matchNone','全不选','','pill')+'</div>':''
 panel('reconcile','核对商户',hint(intro,true)+(skipped?hint(skipped+' 笔有多个候选或信息不全，已跳过。'):'')+
  tools+(content?'<div class="rows">'+content+'</div>':''),
  matches.length?cap('saveMatches','补到原账'):cap('leaveMatches',fromImport?'返回导入预览':'返回待补商户'),true,'','leaveMatches')
 for(const box of $$('[data-match]',layer))box.onchange=()=>updateMatches()
 updateMatches(recheck?false:undefined)
}
function updateMatches(checked){
 if(!reconciliation)return
 for(const box of $$('[data-match]',layer)){
  if(checked!==undefined)box.checked=checked
  reconciliation.matches[+box.dataset.match].checked=box.checked
 }
 const button=$('[data-a=saveMatches]',layer),count=reconciliation.matches.filter(m=>m.checked).length
 if(button){button.disabled=!count;button.textContent=count?'补全 '+count+' 笔商户':'请选择账单'}
}
function leaveMatches(){
 const fromImport=reconciliation?.fromImport
 reconciliation=null
 if(fromImport&&incoming.length){checkIncoming();preview()}
 else{clearScans();missingMerchants()}
}
function saveMatches(){
 if(!reconciliation)return
 const chosen=reconciliation.matches.filter(m=>m.checked)
 if(!chosen.length)return
 load()
 const fresh=new Map(statementMatches().matches.map(m=>[m.bill.id,m]))
 if(chosen.some(m=>{
  const n=fresh.get(m.bill.id)
  return !n||n.source!==m.source||n.bill.updated!==m.bill.updated||n.bill.t!==m.bill.t||n.bill.amt!==m.bill.amt
 })){
  reviewMatches(reconciliation.fromImport,true);return toast('账单已变更，请重新勾选')
 }
 const items=chosen.map(({bill,source})=>({id:bill.id,t:bill.t,amt:bill.amt,kind:bill.kind,channel:bill.channel,
  updated:bill.updated||0,n:source.n,cat:bill.categoryChosen||bill.cat&&bill.cat!=='未分类'?bill.cat:autoCat(source.n,bill.kind)}))
 if(native){
  if(!bridge('saveMerchants',{items}).saved){load();reviewMatches(reconciliation.fromImport,true);return toast('原账已变更，未写入本批')}
  load()
 }else if(!commit(items.map(item=>({...findRow(item.id),n:item.n,cat:item.cat,manual:true}))))return
 const used=new Set(chosen.map(m=>m.source))
 incoming=incoming.filter(row=>!used.has(row))
 importPage=0;leaveMatches();draw()
 toast('已补全 '+items.length+' 笔商户，未新增账单')
}

// Aggregate exact merchant names. Refunds follow the original shop when linked.
function merchantName(r){
 const n=String(r?.n||'').normalize('NFKC').trim()
 return !n||n===r.cat||/^(?:(?:微信|支付宝)(?:支付|收款|转账|退款|红包|互转)?|银行卡支付|未识别|未知商户|未识别商户|商户待补充|待补商户|个人收款码|未分类)$/.test(n)?'':n
}
function merchantGroups(rows){
 const groups=new Map(),byId=new Map()
 for(const r of data)if(!r.deleted&&r.state!=='review'&&r.kind==='out')byId.set(r.id,r)
 for(const r of rows){
  if(r.future||r.deleted||r.state==='review'||!['out','refund'].includes(r.kind))continue
  const root=r.kind==='refund'&&r.parent?byId.get(r.parent):null
  const n=merchantName(root||r)
  if(!n)continue
  const key=n.toLowerCase()
  if(!groups.has(key))groups.set(key,{n,key,first:root||r,count:0,gross:0,refund:0,days:new Set(),items:[]})
  const group=groups.get(key)
  group.items.push(r)
  if(r.kind==='out'){
   if(!group.count)group.first=r
   group.days.add(day(r.t));group.count++;group.gross+=r.amt
  }else group.refund+=r.amt
  group.net=group.gross-group.refund
 }
 return [...groups.values()].sort((a,b)=>b.count-a.count||b.net-a.net||b.items[0].t-a.items[0].t)
}
function shopRow(g){
 const tag=g.count?g.count+' 笔付款'+(g.days.size>1?' · '+g.days.size+' 天':''):'本期仅退款'
 return '<button class="row shop-row" '+act('shopOpen',g.key)+'>'+logo({...g.first,id:'',n:g.n},38)+
  '<span><b>'+h(g.n)+'</b><small>'+tag+'</small></span><strong>'+h(cash(g.net))+'</strong>'+icon('chevron-right',15,'arrow')+'</button>'
}
function shopSummary(rows){
 const groups=merchantGroups(rows)
 if(!groups.length)return ''
 return miniHead('商户排行','全部 '+groups.length+' 家','shopList')+'<div class="rows shop-rows">'+groups.slice(0,3).map(shopRow).join('')+'</div>'
}
let shopMode='count',shopQuery='',shopContext=null
function reportPeriod(){return pivot.slice(0,range==='year'?4:7)}
function shopList(reset=false){
 if(reset){shopMode='count';shopQuery=''}
 const period=reportPeriod(),groups=merchantGroups(rowsFor(period))
 panel('shopList','商户排行','<div class="find">'+icon('search',19)+'<input type="search" name="shopQuery" autocomplete="off" placeholder="搜索商户" value="'+h(shopQuery)+'"></div>'+
  seg('shopMode',{count:'付款次数',net:'净支出'},shopMode)+'<div id="shop-results"></div>','',true)
 const paint=()=>{
  const selected=groups.filter(g=>g.key.includes(shopQuery.trim().toLowerCase()))
  if(shopMode==='net')selected.sort((a,b)=>b.net-a.net||b.count-a.count)
  const host=$('#shop-results',layer)
  host.innerHTML=miniHead(period,selected.length+' 家')+(selected.length?'<div class="rows shop-rows"></div>':empty('store','没有匹配的商户'))
  const list=$('.shop-rows',host),scroll=$('.card-scroll',layer)
  let shown=0
  const more=()=>{
   if(shown>=selected.length)return
   list.insertAdjacentHTML('beforeend',selected.slice(shown,shown+60).map(shopRow).join(''));shown+=60
  }
  more()
  scroll.onscroll=()=>{if(scroll.scrollHeight-scroll.scrollTop-scroll.clientHeight<250)more()}
 }
 form('shopQuery').oninput=e=>{shopQuery=e.target.value;paint()}
 paint()
}
function shopOpen(key,from='report',source=''){
 const period=from==='bill'?'':reportPeriod()
 shopContext={key,from,source,period,all:!period}
 showShop()
}
function showShop(){
 const c=shopContext
 if(!c)return
 const records=c.all?posted():rowsFor(c.period)
 const group=merchantGroups(records).find(g=>g.key===c.key)
 if(!group)return toast('商户记录已变更')
 const rangeButton=c.period?cap('shopRange',c.all?'看本期':'看全部','','text'):''
 const label=c.all?'全部账期':c.period
 const totals='<div class="shop-totals">'+logo({...group.first,n:group.n,id:''},51)+'<h3>'+h(group.n)+'</h3><small>'+label+' · 净支出</small><b>'+h(cash(group.net))+
  '</b><div><span>付款<strong>'+group.count+' 笔</strong></span><span>平均付款<strong>'+h(group.count?cash(Math.round(group.gross/group.count)):'—')+
  '</strong></span><span>退款<strong>'+h(cash(group.refund))+'</strong></span></div></div>'
 const repeat=group.count?cap('repeatShop','再记一笔',group.first.id):''
 panel('shopDetail','商户小票',totals+miniHead('交易记录',group.days.size+' 天有付款')+'<div id="shop-bills"></div>',repeat,true,rangeButton,c.from==='report'?'':'shopReturn')
 const host=$('#shop-bills',layer),scroll=$('.card-scroll',layer)
 let shown=0
 const more=()=>{
  if(shown>=group.items.length)return
  host.insertAdjacentHTML('beforeend',group.items.slice(shown,shown+60).map(r=>bill(r).replace('data-a="detail"','data-a="shopBill"')).join(''))
  shown+=60
 }
 more()
 scroll.onscroll=()=>{if(scroll.scrollHeight-scroll.scrollTop-scroll.clientHeight<250)more()}
}
function merchantAction(a,v){
 switch(a){
 case 'shopList':shopList(true);break
 case 'shopMode':shopMode=v;shopList();break
 case 'shopOpen':shopOpen(v,activeSheet==='shopList'?'list':'report');break
 case 'shopForBill':{const row=findRow(v);if(row)shopOpen(merchantName(row).toLowerCase(),'bill',v);break}
 case 'shopRange':if(shopContext){shopContext.all=!shopContext.all;showShop()}break
 case 'shopReturn':if(shopContext?.from==='list')shopList();else if(shopContext?.from==='bill')detail(shopContext.source);else closePanel();break
 case 'shopBill':{
  if(!findRow(v))return toast('账单已变更')
  detail(v)
  const back=$('.panel-top button',layer)
  if(back)back.outerHTML=btn('showShop','chevron-left','返回商户小票','','round')
  break
 }
 case 'showShop':showShop();break
 case 'repeatShop':{
  const r=findRow(v)
  if(!r||r.kind!=='out'||r.state==='review'||r.future||r.deleted||!merchantName(r))return toast('原账已变更')
  const {n,amt,account,channel,logo,currency,orig}=r
  const cat=merchantRule(n,'out')?.cat||r.cat
  edit({n,cat,subcat:cat===r.cat?r.subcat:'',amt,account,channel,logo,currency:currency||'CNY',orig,kind:'out',src:'手记'})
  break
 }
 default:return false
 }
 return true
}
