// Routing is resolved when a payment is recorded. Editing a rule never rewrites past balances.
const unknownAccount='未知账户'
const mapKey=channel=>channel==='微信'?'wxAccount':channel==='支付宝'?'aliAccount':''
const accountByName=name=>cfg.accounts.find(a=>a.n===name)
const accountByRole=role=>cfg.accounts.find(a=>a.role===role)||accountByName(role)
const accountNames=()=>[unknownAccount,...cfg.accounts.map(a=>a.n)]
function channelAccount(channel,kind='out'){
 const key=mapKey(channel)
 if(!key||!['out','refund'].includes(kind)||cfg[key]==='')return
 return accountByName(cfg[key])||accountByRole(channel)
}
function methodLabel(s){
 if(/组合|多种|\+|和银行卡|与银行卡|混合/.test(s))return '组合付款'
 if(/银行|信用卡|储蓄卡|借记卡|贷记卡|卡尾号|尾号\d{3,4}|^(工行|农行|中行|建行|交行|招行|邮储)\b/.test(s))return '银行卡'
 return s.match(/余额宝|零钱通|花呗|零钱|余额/)?.[0]||''
}
function accountDelta(a,r){
 if(!a||r.deleted||r.future||r.state==='review'||r.t<(a.asOf||0))return 0
 return (r.account===a.n?(r.kind==='out'||r.kind==='move'?-r.amt:r.amt):0)+(r.kind==='move'&&r.to===a.n?r.amt:0)
}
function balance(a){return (Number(a.initial)||0)+sum(data,r=>accountDelta(a,r))}
function paymentLabel(r){
 if(r.future)return ''
 const ch=r.channel,name=r.account
 if(!accountByName(name))return ch?ch+' · 账户待定':'账户待定'
 if(ch===name&&mapKey(ch)&&r.payMethod==='银行卡')return ch+' · 绑定银行卡'
 return ch&&name!==ch?ch+' / '+name:name
}
function fundingMethod(lines){
 const text=lines.join('\n').normalize('NFKC')
 const values=new Set()
 for(const m of text.matchAll(/(?:付款方式|支付方式|扣款方式|扣费方式|扣款账户|付款账户|收款账户|到账账户|退款去向|退回至|退回到)\s*:?\s*([^,。;\n|]{1,40})/g)){
  const value=m[1].split(/商户名称|商家名称|交易单号|订单号|支付时间|付款时间|商品说明|交易详情|查看详情|付款金额|支付金额|实际付款|支付成功|已扣款|实付|优惠|完成|[¥￥]/)[0].trim()
  if(value)values.add(value)
 }
 if(values.size>1)return '多种付款方式'
 return [...values][0]||text.match(/(?:已从|从|使用|通过|存入|退回|退至|由)\s*((?:支付宝|微信)?(?:账户余额|余额宝|余额|零钱通|零钱|花呗|银行卡|储蓄卡|信用卡|借记卡)|[一-龥]{2,9}银行(?:储蓄卡|借记卡|信用卡)?)(?=\s*(?:支付|扣款|扣费|代扣|付款|向|给|在|[(*,。\n]|$))/)?.[1]||''
}
function resolveFunding(channel,kind,method=''){
 const s=String(method||'').normalize('NFKC').replace(/\s+/g,'').replace(/(?:支付|扣款|付款)$/,'')
 const route=channelAccount(channel,kind),payMethod=methodLabel(s)
 const choice=(a,source)=>({account:a?.n||unknownAccount,accountSource:source,...(payMethod?{payMethod}:{})})
 if(route)return choice(route,'channel')
 if(!s||/^(微信|支付宝|自动扣费|免密)$/.test(s))return choice(null,'unknown')
 if(payMethod==='组合付款')return choice(null,'unmapped')
 let a
 const special=s.match(/余额宝|零钱通|花呗/)
 if(special)a=accountByRole(special[0])
 else if(payMethod==='银行卡'){
  const matches=cfg.accounts.filter(({n})=>n!=='银行卡'&&n.length>=2&&s.includes(n)&&/银行|信用卡|储蓄卡|借记卡|贷记卡|^(\d{4}|工行|农行|中行|建行|交行|招行|邮储)$/.test(n))
  a=matches.sort((l,r)=>r.n.length-l.n.length)[0]||accountByRole('银行卡')
 }else if(channel==='微信'&&/^(微信)?零钱$/.test(s))a=accountByRole('微信')
 else if(channel==='支付宝'&&/^(支付宝)?(账户)?余额$/.test(s))a=accountByRole('支付宝')
 else if(!/^(余额|零钱)$/.test(s))a=accountByName(s)
 return choice(a,a?'method':'unmapped')
}
function unassigned(){
 return data.filter(r=>!r.deleted&&!r.future&&r.state==='posted'&&r.kind!=='move'&&!accountByName(r.account))
}
function cardReviewTarget(r){
 if(r.deleted||r.future||r.state!=='posted'||r.kind!=='out'||r.manual||r.accountChosen||
    !['method','bank'].includes(r.accountSource)||!accountByName(r.account))return
 const target=channelAccount(r.channel)
 if(!target||target.n===r.account)return
 if(r.payMethod==='银行卡'||r.bankNotice||r.accountSource==='bank'||r.account===accountByRole('银行卡')?.n||
    methodLabel(r.account)==='银行卡'||/^支付方式 · .*银行/.test(r.note||''))return target
}
function walletRoutes(){
 const count=unassigned().length,cards=data.filter(cardReviewTarget).length
 return '<div class="rows wallet-routes">'+(count?row('unassigned','circle-alert','待分配账户',count+' 笔未计入余额'):'')+
  row('accountMap','arrow-left-right','扣款规则','微信 · 支付宝','wallet')+
  (cards?row('cardReview','history','核对绑卡支出',cards+' 笔可调整'):'')+'</div>'
}
function fundingSummary(r){
 if(r.state==='review')return '待确认，暂不计入余额'
 if(r.kind==='move')return ''
 const a=accountByName(r.account)
 if(!a)return r.accountSource==='unmapped'?'付款方式未匹配，未计入余额':'未分配账户，未计入余额'
 if(r.t<(a.asOf||0))return '早于余额校准，未重复计入'
 const delta=accountDelta(a,r)
 return (delta>0&&!cfg.hide?'＋':'')+cash(delta)
}
function fundingDetails(r){
 const source={channel:'按支付渠道',default:'原默认账户',method:'按付款方式',bank:'银行通知',chosen:'手动指定'}[r.accountSource]
 const card=r.payMethod==='银行卡'&&mapKey(r.channel)
 const channel=card?r.channel+' · 绑定银行卡':r.channel||'未指定'
 return kv('支付渠道',channel)+kv('付款方式',card?'':r.payMethod)+kv(r.kind==='move'?'转出账户':'记账账户',r.account||unknownAccount)+kv('转入账户',r.to)+
  kv('记账规则',source)+kv('余额变化',fundingSummary(r))
}
function fundingDetailAction(r){
 if(r.kind==='move'||r.state!=='posted')return ''
 const assigned=accountByName(r.account)
 const target=cardReviewTarget(r)
 return row('assignAccount','wallet',assigned?'更改记账账户':'分配记账账户',target?'可改到'+target.n:assigned?'只改本笔':'已计入收支',r.id)
}
let mapFromWallet=false
function accountMapping(wallet){
 mapFromWallet=wallet
 const label=channel=>{
  const key=mapKey(channel)
  const options=Object.fromEntries([...cfg.accounts.map(a=>[a.n,a.n]),['','按付款方式']])
  return pick(key,channel==='微信'?'微信支付':'支付宝',options,channelAccount(channel)?.n||'')
 }
 panel('accountMap','扣款规则',hint('每笔只扣一个账户。即使用了绑定的银行卡，也会记到下方选定的账户。',true)+
  pair(label('微信'),label('支付宝'))+'<div id="route-example" aria-live="polite"></div>'+
  hint('仅影响新支出和退款。选「按付款方式」时，按识别到的银行卡、零钱或余额等记账。'),
  cap('saveMap','保存'),false,'',wallet?'':'capture')
 const explain=()=>{
  $('#route-example',layer).innerHTML=['支付宝','微信'].map(channel=>{
   const name=val(mapKey(channel)),text=name?'从「'+name+'」扣款':'按卡片所属账户扣款'
   return '<div class="route-line">'+logo({n:channel},31)+'<span><b>'+channel+' · 绑定银行卡支付</b><small>'+h(text)+'</small></span></div>'
  }).join('')
 }
 form('aliAccount').onchange=form('wxAccount').onchange=explain
 explain()
}
function leaveAccountMap(){if(mapFromWallet)closePanel();else capture()}
function assignmentList(cards=false){
 const rows=cards?data.filter(cardReviewTarget):unassigned()
 panel(cards?'cardReview':'unassigned',cards?'核对绑卡支出':'待分配账户',
  hint(cards?'这些支出原来记在银行卡上。点开预览，保存后才会改到对应的支付账户。':'这些流水已计入收支。选好账户后，保存前可预览余额变化。')+
  (rows.length?'<div id="unassigned-list"></div>':empty('circle-check',cards?'绑卡支出已核对':'账户都已分配')),'',true)
 if(!rows.length)return
 const host=$('#unassigned-list',layer),scroll=$('.card-scroll',layer)
 let i=0
 const more=()=>{host.insertAdjacentHTML('beforeend',rows.slice(i,i+40).map(r=>bill(r,false,'assignAccount')).join(''));i+=40}
 more()
 scroll.onscroll=()=>{if(i<rows.length&&scroll.scrollHeight-scroll.scrollTop-scroll.clientHeight<300)more()}
}
let assignment=null
function assignAccount(id){
 const r=findRow(id)
 if(!r||r.state!=='posted'||r.kind==='move'||r.future)return toast('这笔账已变更')
 const from=['unassigned','cardReview'].includes(activeSheet)?activeSheet:'detail'
 assignment={row:{...r},from}
 const info='<div class="funding-brief">'+logo(r,40)+'<div><b>'+h(noMerchant(r)?'商户待补充':r.n)+'</b><small>'+
  h([short(r.t),billTime(r),r.channel,kinds[r.kind]].filter(Boolean).join(' · '))+'</small></div><strong>'+cash(r.amt)+'</strong></div>'
 panel('assignAccount','调整记账账户',info+pick('funding','记到哪个账户',accountNames(),cardReviewTarget(r)?.n||r.account||unknownAccount)+
  '<div id="account-preview" aria-live="polite"></div>'+hint('只更新这笔流水的账户，保留商户、分类、时间和金额。'),cap('confirmAccount','保存到原账'),false,'','returnAccount')
 const preview=()=>{
  const to=accountByName(val('funding')),old=accountByName(r.account)
  const show=(a,delta)=>'<div class="binding-effect"><b>'+h(a.n)+'</b><span>'+cash(balance(a))+icon('arrow-right',16)+cash(balance(a)+delta)+'</span></div>'+
   (r.t<(a.asOf||0)?hint('交易早于该账户最近一次余额校准，余额保持不变。'):'')
  const valid=to&&to!==old
  $('#account-preview',layer).innerHTML=valid?section('保存后的账本余额')+(old?show(old,-accountDelta(old,r)):'')+
   show(to,accountDelta(to,{...r,account:to.n})):''
  $('[data-a=confirmAccount]',layer).disabled=!valid
 }
 form('funding').onchange=preview
 preview()
}
function returnAccount(){
 const current=assignment;assignment=null
 if(current?.from==='unassigned'||current?.from==='cardReview')assignmentList(current.from==='cardReview')
 else if(current&&findRow(current.row.id))detail(current.row.id)
 else closePanel()
}
function confirmAccount(){
 if(!assignment||activeSheet!=='assignAccount')return
 const {row:r}=assignment,name=val('funding')
 if(!accountByName(name)||name===r.account)return
 const payload={id:r.id,t:r.t,amt:r.amt,kind:r.kind,previous:r.account||'',updated:r.updated||0,account:name}
 const saved=native?bridge('assignAccount',payload).saved:findRow(r.id)?.updated===r.updated&&commit([{...r,account:name,accountSource:'chosen',accountChosen:true}])
 load()
 if(!saved){returnAccount();return toast('原账已变更，请重新核对')}
 returnAccount()
 toast('已记到「'+name+'」')
}
function bindPaymentFields(r){
 const channel=form('channel'),account=form('account')
 const label=document.createElement('div')
 label.className='hint payment-hint'
 account.closest('.pair').after(label)
 let chosen=!!r.parent||!!r.accountChosen||r.accountSource==='chosen'||!!r.manual||
  !!r.account&&r.account!==unknownAccount&&!['channel','default','unknown','unmapped'].includes(r.accountSource)
 function explain(){
  const a=accountByName(account.value)
  label.textContent=!a?'未指定账户，这笔账不会改变余额。':formKind==='move'?'转出账户和转入账户会同时更新。':
   (channel.value&&channel.value!==a.n?'经'+channel.value+'，':'')+(formKind==='out'?'从「'+a.n+'」扣款。':'计入「'+a.n+'」。')
 }
 channel.onchange=()=>{
  if(!chosen){account.value=resolveFunding(channel.value,formKind,r.payMethod).account;syncPickers()}
  explain()
 }
 account.onchange=()=>{chosen=true;explain()}
 explain()
}
function recentAccountRows(a){
 const recent=posted().filter(r=>r.account===a.n||r.kind==='move'&&r.to===a.n).slice(0,6)
 return recent.length?list(recent):hint('还没有归到这个账户的流水。')
}
function refreshAccount(){
 const name=form('an')?.dataset.original,a=accountByName(name)
 if(!a)return
 const input=form('balance'),value=balance(a)
 if(value!==Number(input.dataset.original)){
  if(input.value!==input.defaultValue){
   $('#account-change',layer).textContent='流水有更新，当前账本余额 '+cash(value)+'。请重新打开后校准。'
  }else{
   input.dataset.original=String(value)
   input.defaultValue=input.value=cfg.hide?'':(value/100).toFixed(2)
   $('#account-change',layer).textContent=''
  }
 }
 $('#account-rows',layer).innerHTML=recentAccountRows(a)
}
function account(v){
 const i=v===''?-1:Number(v),a=cfg.accounts[i]
 const value=a?balance(a):0
 const input=cfg.hide?field('balance','账本余额（元）','','text','已隐藏，留空不修改','inputmode="decimal"'):num('balance','账本余额（元）',value)
 const roles=a?['微信','支付宝'].map(channel=>{
  const key=mapKey(channel),current=channelAccount(channel)?.n,isHere=current===a.n
  return toggle(key,channel+'支出和退款',isHere,isHere?'包括绑卡支付，只记本账户':current?'当前记到「'+current+'」':'当前按付款方式记账')
 }).join(''):''
 const stamp=a?.asOf?'上次校准于 '+day(a.asOf)+' '+clock(a.asOf)+'。':''
 const help='仅记录本地账本余额。校准后，从该时刻开始累计收支，先前的流水不重复计入。'
 panel('account',a?'账户详情':'添加账户',field('an','账户名称',a?.n,'text','例如 招商银行','maxlength="20"')+input+'<div id="account-change" role="status"></div>'+hint(stamp+help)+
  (a?section('记到这个账户')+'<div class="rows">'+roles+'</div>'+section('最近流水')+
  '<div id="account-rows">'+recentAccountRows(a)+'</div>':''),
  (a?cap('removeAccount','移除',i,'danger'):'')+cap('saveAccount','保存',i))
 form('balance').dataset.original=String(value)
 form('an').dataset.original=a?.n||''
 if(a)for(const channel of ['微信','支付宝']){
  const input=form(mapKey(channel)),desc=input.closest('label').querySelector('small'),before=desc.textContent
  input.onchange=()=>{desc.textContent=input.checked?'包括绑卡支付，只记本账户':channelAccount(channel)===a?'保存后改为按付款方式记账':before}
 }
}
function saveAccount(i){
 const name=val('an'),old=cfg.accounts[i],raw=val('balance')
 if((old?.n||'')!==form('an').dataset.original)return toast('账户已变更，请重新打开')
 if(!name||name===unknownAccount||cfg.accounts.some((a,j)=>j!==i&&(a.n===name||a.role===name)))return toast('请使用不同的账户名称')
 if(!(cfg.hide&&!raw)&&!/^-?\d{1,11}(\.\d{1,2})?$/.test(raw))return toast('请核对账户余额')
 const changed=raw!==''&&cents(raw)!==Number(form('balance').dataset.original)
 if(old&&changed&&balance(old)!==Number(form('balance').dataset.original))return toast('有新流水，请重新打开账户核对余额')
 const modified=[],next={...cfg,accounts:cfg.accounts.slice()}
 const result=old?{...old,n:name}:{n:name,initial:0}
 if(old&&old.n!==name){
  if(!result.role&&['支付宝','微信','银行卡','零钱通','余额宝','花呗'].includes(old.n))result.role=old.n
  for(const r of data){
   if(r.account!==old.n&&r.to!==old.n)continue
   const copy={...r}
   if(r.account===old.n)copy.account=name
   if(r.to===old.n)copy.to=name
   modified.push(copy)
  }
  next.subs=cfg.subs.map(s=>s.account===old.n?{...s,account:name}:s)
 }
 if(changed){
  result.asOf=Date.now()
  const calibrated=old&&{...old,asOf:result.asOf}
  result.initial=cents(raw)-(old?sum(data,r=>accountDelta(calibrated,r)):0)
 }
 if(old){
  for(const channel of ['微信','支付宝']){
   const k=mapKey(channel)
   next[k]=on(k)?name:channelAccount(channel)?.n===old.n?'':cfg[k]
  }
  next.accounts[i]=result
 }else next.accounts.push(result)
 const previous=cfg;cfg=next
 if(!commit(modified,true)){cfg=previous;return}
 closePanel()
 toast(changed?'已校准账本余额':'账户已保存')
}
