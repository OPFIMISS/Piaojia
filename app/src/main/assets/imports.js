function readCSV(s){
 let cells=[],r=[],cell='',quoted=false
 for(let i=0;i<s.length;i++){
 const c=s[i]
 if(c==='"'){if(quoted&&s[i+1]==='"'){cell+='"';i++}else quoted=!quoted}
 else if(!quoted&&(c===','||c==='\n'||c==='\r')){
 r.push(cell.trim());cell='';if(c!==','){if(r.some(Boolean))cells.push(r);r=[];if(c==='\r'&&s[i+1]==='\n')i++}
 }else cell+=c
 }
 if(cell||r.length){r.push(cell.trim());cells.push(r)}return cells
}
function parseDate(s){
 s=String(s||'').trim()
 if(/^\d{5}(\.\d+)?$/.test(s)){let t=new Date(Math.round((Number(s)-25569)*86400000));return +t+t.getTimezoneOffset()*60000}
 s=s.replace(/年|月|\.|\//g,'-').replace(/日/g,' ').replace(/\s+/g,' ').trim()
 if(/^\d{1,2}-\d{1,2}($| )/.test(s))s=new Date().getFullYear()+'-'+s
 let m=s.match(/(\d{4})-(\d{1,2})-(\d{1,2})(?:[ T](\d{1,2}):(\d{2})(?::(\d{2}))?)?/)
 if(!m)return 0
 const d=new Date(+m[1],+m[2]-1,+m[3],+(m[4]||12),+(m[5]||0),+(m[6]||0))
 return d.getFullYear()===+m[1]&&d.getMonth()===+m[2]-1&&d.getDate()===+m[3]&&+(m[4]||0)<24&&+(m[5]||0)<60&&+(m[6]||0)<60?+d:0
}
function candidate(r){
 let kind=r.kind||'out',n=String(r.n||'').trim()||'未识别商户',channel=r.channel||'',t=r.t||Date.now()
 const {method,...fields}=r
 const funding=r.account?{account:r.account,accountSource:r.accountSource||'chosen'}:resolveFunding(channel,kind,method)
 let item={...fields,...funding,currency:r.currency||'CNY',kind,n,t,channel,cat:r.cat||autoCat(n,kind),state:'posted',id:uid(),amt:Math.abs(r.amt||0),checked:true}
 if(!r.t||!item.amt||!r.n||r.uncertain||r.kind==='move'&&(!r.to||r.account==='未知账户'))item.problem='请核对'
 if(r.skip)item.problem='已跳过'
 if(item.problem)item.checked=false
 return item
}
function sheetRows(cells){
 let first=cells.findIndex(a=>a&&a.some(c=>/交易时间|付款时间|入账时间/.test(c))&&a.some(c=>/金额/.test(c)))
 if(first<0)throw Error('没有找到交易表头，请选择解压后的微信或支付宝账单')
 const heads=cells[first].map(s=>String(s||'').replace(/\s+/g,'')),wx=heads.includes('交易类型')||heads.includes('当前状态'),ours=heads.includes('转入账户')
 let result=[]
 for(const cellsRow of cells.slice(first+1)){
 let get=regex=>String(cellsRow[heads.findIndex(s=>regex.test(s))]??'').trim().replace(/^\/$/,'')
 let rawTime=get(/交易时间|付款时间|入账时间/),t=parseDate(rawTime),type=get(/^交易类型$|交易分类/),state=get(/当前状态|交易状态|支付状态/),dir=get(/^收\/支|收支类型|^收支$/),note=get(/^备注/),n=get(/交易对方|对方名称|商户名称/),item=get(/^商品|交易说明/),pay=get(/支付方式|付款方式|收\/付款方式/),raw=get(/^金额|交易金额|实际金额/).replace(/[,¥￥\s元]/g,'')
 if(!t&&!n&&!raw)continue
 let refund=/退款|退还/.test(type+dir)||/退款成功/.test(state)&&dir!=='支出',move=/互转|转入余额宝|提现|零钱充值/.test(dir+type)
 let kind=refund?'refund':move?'move':dir.includes('收入')?'in':'out'
 let skip=/交易关闭|失败|已关闭|待支付|未付款|已撤销|已取消|退款中/.test(state)
 let uncertain=/待确认|待收款|处理中|部分退款/.test(state)||(!ours&&!state)||(!refund&&!move&&!/支出|收入/.test(dir))||(move&&!get(/^转入账户/))
 result.push(candidate({t,timeUnknown:ours&&!rawTime.includes(':'),n:n||item,amt:cents(raw),kind,ref:get(refund?/退款单号|交易单号|交易订单号/:/交易单号|交易订单号|交易号/),note:[note,item!==n?item:''].filter(Boolean).join(' · '),channel:ours?pay:wx?'微信':'支付宝',method:ours?'':pay,...(ours?{account:get(/^账户$/),payMethod:methodLabel(get(/^实际付款方式$/))}:{}),to:get(/^转入账户$/),cat:get(/^分类$/),subcat:get(/^子分类$/),tags:get(/^标签$/),orig:get(/^原币金额/),currency:get(/^原币$/),src:'账单',skip,uncertain}))
 const entry=result[result.length-1]
 if(!ours&&entry.kind==='out'&&t&&!skip){
  const clock=/\d{1,2}:\d{2}/.test(rawTime)||/^\d{5}\.\d+$/.test(rawTime)
  const valid=!!n&&n.length<=80&&!/^(?:未知|未识别|未识别商户|商户待补充|待补商户|微信|支付宝|微信支付|支付宝支付|未知商户|\(?\s*[*•]+\s*[A-Za-z一-龥]{0,3}\s*\)?)$/.test(n.normalize('NFKC'))&&
    dir==='支出'&&!uncertain&&!/退款|退还|转账|红包|提现|充值到零钱/.test(type+state)&&
    /^(?:支付成功|付款成功|已支付|交易成功|交易完成|已完成|已扣款|扣款成功|消费成功)$/.test(state)
  statementEvidence.set(entry,{clock,valid})
 }
 }
 return result
}
// Bank and wallet lists, and details without a payment heading.
function ledgerRows(doc){
 const normalize=s=>String(s||'').normalize('NFKC').replace(/[￥]/g,'¥').replace(/[—−–﹣]/g,'-')
   .replace(/(\d)\s*[。·]\s*(?=\d{2}(?:\D|$))/g,'$1.').replace(/(\d)\s*\.\s*(?=\d)/g,'$1.')
   .replace(/([¥+\-])\s+(?=[\d¥])/g,'$1').replace(/([\u3400-\u9fff])\s+(?=[\u3400-\u9fff])/g,'$1').trim()
 const rows=doc.lines.map((l,i)=>({y:l.y??i*52,h:l.h||0,parts:l.parts.map(normalize).filter(Boolean)}))
 for(let l of rows)l.s=l.parts.join('  ')
 const lines=rows.map(l=>l.s),whole=lines.join('\n')
 const channel=/微信|零钱|财付通|支付分记录/.test(whole)?'微信':/支付宝|余额宝|花呗/.test(whole)?'支付宝':''
 const dateRe=/(?:20\d{2}[年\/.\-]\d{1,2}[月\/.\-]\d{1,2}|\d{1,2}[月\/\-]\d{1,2})日?(?:\s+\d{1,2}:\d{2}(?::\d{2})?)?|(?:今天|昨天|前天)(?:\s*\d{1,2}:\d{2})?/
 const timeRe=/^(?:上午|下午|晚上|中午|凌晨)?\s*(\d{1,2}):(\d{2})(?::\d{2})?$/
 const paid=/(?:使用|通过|已从).{0,26}(?:支付|付款|扣款|扣费)|支付成功|付款成功|扣款成功|已支付|已付款|交易成功|收款成功|已收款|退款成功|已到账/
 const ignored=/本[月周年]|总额|合计|累计|账单统计|手续费|服务费|积分|原价|立减|抵扣|优惠|实付前|可用额度|余额(?!宝)|月支出|月收入|收支统计|共\s*\d+\s*笔|节省|应付金额|订单金额/
 const bad=/失败|已取消|交易关闭|已关闭|退款中|待支付|待付款|未付款|已撤销/
 const labels=scanLabel
 const actual=/(?:实际支付|实付(?:金额)?|实际付款|退款金额|到账金额|实收金额)[:：\s¥]*([\d,]+(?:\.\d{1,2})?)/
 const price=/(?:[+\-]?¥\s*[+\-]?|[+\-]\s*)\s*\d[\d,]*(?:\.\d{1,2})?(?![\d.])|(?:^|\s)\d[\d,]*\.\d{2}(?:元)?\s*$|\d+(?:\.\d{1,2})?元/
 const clean=s=>{
  let n=normalize(s).replace(/^[^\u3400-\u9fffA-Za-z0-9]+|[\s:>›»→]+$/g,'').replace(/^[a-zA-Z0-9]\s{2,}(?=[\u3400-\u9fff])/,'')
  if(n.length<2||n.length>56||!/[a-zA-Z\u3400-\u9fff]/.test(n)||dateRe.test(n)||timeRe.test(n)||paid.test(n)||bad.test(n)||ignored.test(n)||
     /^(?:微信支付|微信|支付宝|支付通知|交易提醒|账单|交易详情|详情|完成|返回|更多|全部|支付方式|付款方式|付款金额|交易金额|金额|转账时间|交易时间|支付时间|扣费内容|扣费时间|订单|支付服务|按时支付|先购后付|支付凭证|使用|通过|查看|小窗打开|我的账单|银行卡|零钱|花呗|余额宝|付款码|收支|收入|支出|分类|收款方|退款金额|实付|商户名称|优惠|支付分记录)|\d{1,2}:\d{2}|KB\/S|[¥￥]|银行.*\d{3}/i.test(n))return ''
  return n
 }
 let hits=[]
 for(let i=0;i<rows.length;i++){
  let s=lines[i].replace(dateRe,' ').trim(),explicit=s.match(actual)
  if(!s||timeRe.test(s)||bad.test(s)||/分类统计/.test(s)||(!explicit&&ignored.test(s)))continue
  if(!explicit&&(/^(?:额|可用余|余额|余款|剩余可用|额度)[:\s¥]*\d/.test(s)||
     /(?:可用余?|余额|剩余|可用额度)[:\s¥]*$/.test(lines[i-1]||'')&&/^(?:额|余额)?\s*[¥\d]/.test(s)))continue
  // An isolated currency symbol and the digits are often separate OCR boxes.
  s=s.replace(/([¥+\-])\s+(?=[+\-¥\d])/g,'$1').replace(/(\d)\s*\.\s*(?=\d)/g,'$1.')
  let raw=explicit?.[1]||s.match(price)?.[0]
  if(!raw&&/实付|支付金额|付款金额|交易金额/.test(s))raw=s.match(/\d[\d,]*(?:\.\d{1,2})?/)?.[0]
  if(!raw)continue
  let amt=cents(raw.replace(/[^\d.,]/g,''));if(!amt||amt>99999999999999)continue
  let own=clean(s.replace(explicit?.[0]||raw,'').replace(/^(?:实付|付款金额|支付金额|交易金额|支付成功|收款成功|付款成功|收款方|商家|商户|退款金额|支出|收入)\s*:?/,''))
  hits.push({i,raw,amt,own,explicit:!!explicit})
 }
 const cards=hits.map((a,j)=>{
  let prev=(hits[j-1]?.i??-1)+1,next=hits[j+1]?.i??lines.length,lo=prev,hi=next
  for(let k=a.i-1;k>=prev;k--){
   if(/查看订单详情|查看详情|账单详情|扣费内容|支付分记录|查看账单/.test(lines[k])||timeRe.test(lines[k])){lo=k+(timeRe.test(lines[k])?0:1);break}
  }
  for(let k=a.i+1;k<next;k++){
   if(paid.test(lines[k])&&k+1<lines.length&&hits[j+1]){hi=k;break}
   if(/查看订单详情|查看详情/.test(lines[k])){hi=k+1;break}
   if(hits[j+1]&&timeRe.test(lines[k])&&k+1<next){hi=k;break}
  }
  const card=lines.slice(lo,hi),context=card.join('\n')
  let labelled='',nearName=''
  for(let k=lo;k<hi;k++){
   let m=lines[k].match(labels)
   if(!m||!scanDirection(lines[k],/收款成功|已到账|已收款|收入/.test(context)||a.raw.startsWith('+'))||
     k>lo&&splitCaption.test(lines[k-1]))continue
   labelled=clean(m[1]||(k+1<hi?lines[k+1]:''))
   if(labelled)break
  }
  let prevPaid=lines.slice(Math.max(lo,a.i-3),a.i).some(x=>paid.test(x))
  const order=prevPaid?[-1,-2,-3,-4,-5,1,2]:[-1,1,-2,2,-3,3]
  for(let step of order){
   let k=a.i+step;if(k<lo||k>=hi)continue
   if(hits.length>1&&step>0&&k>=next-1&&next<lines.length)continue
   if(dateRe.test(lines[k])&&step<0&&k!==lo)break
   if(rows[k].parts.some(x=>labels.test(x))||scanOther.test(lines[k])||k>lo&&splitCaption.test(lines[k-1]))continue
   let pieces=rows[k].parts.filter(x=>!/^[a-z\d]$/i.test(x))
   nearName=clean(pieces.join(' '));if(nearName)break
  }
  let name=scanName(a.own)||scanName(labelled)||scanName(nearName)
  let localDate='',localClock='',uncertainDate=false
  for(let step of [0,1,-1,2,-2,3,-3,4,-4,5,-5]){
   let k=a.i+step;if(k<lo||k>=hi)continue
   let d=lines[k].match(dateRe);if(d&&!localDate)localDate=d[0]
   if(timeRe.test(lines[k])&&!localClock&&!(k===0||rows[k].y<.04*(doc.width||0)))localClock=lines[k]
  }
  if(!localDate&&hits.length===1)localDate=whole.match(dateRe)?.[0]||''
  if(!localDate){
   for(let k=a.i-1;k>=0;k--){let d=lines[k].match(dateRe);if(d&&!/:/.test(d[0])){localDate=d[0];break}}
  }
  let rel=localDate.match(/^(今天|昨天|前天)/)
  if(rel)localDate=localDate.replace(rel[0],day(offset(Date.now(),-['今天','昨天','前天'].indexOf(rel[0])))+' ')
  if(!localDate){uncertainDate=true;localDate=today()}
  if(localClock&&!localDate.includes(':')){
   let m=localClock.match(timeRe),hour=+m[1];if(/下午|晚上/.test(localClock)&&hour<12)hour+=12
   localDate+=' '+pad(hour)+':'+m[2]
  }
  const kind=/退款|退回/.test(lines[a.i]+name)||/退款成功/.test(lines[a.i-1]||'')?'refund':/\+/.test(a.raw)||/收款成功|已收款|收入|已到账/.test(lines[a.i]+' '+(a.own?'':lines[a.i-1]||''))?'in':'out'
  const skip=bad.test(lines[a.i])||(!a.own&&bad.test(lines.slice(Math.max(lo,a.i-2),Math.min(hi,a.i+2)).join('\n')))
  const uncertain=uncertainDate||!channel||!name||/已退款|退款中/.test(lines[a.i])||(!a.own&&!labelled&&!prevPaid&&!/[+\-]/.test(a.raw))
  let item=candidate({n:name,amt:a.amt,kind,method:hits.length===1?fundingMethod(lines):'',t:parseDate(localDate),timeUnknown:!localDate.includes(':'),channel,src:'截图',note:'',uncertain,skip,line:a.i})
  if(!skip&&(!name||uncertainDate))item.problem=!name&&uncertainDate?'核对商户和日期':!name?'核对商户':'核对日期'
  return item
 })
 // Only collapse repeated amount fields inside one detail form. Feed cards
 // always remain distinct, including two consecutive payments for the same sum.
 if(hits.length>1&&hits.some(a=>a.explicit)&&hits.filter(x=>x.own).length===0&&
    lines.filter(s=>paid.test(s)).length<=1&&lines.filter(s=>/账单详情/.test(s)).length<=1&&
    hits.every(x=>x.explicit||/原价|支付金额|交易金额|付款金额|^[¥\d]/.test(lines[x.i]))){
  const idx=hits.findIndex(x=>x.explicit),best=cards[idx]
  const name=cards.find(r=>r.n!=='未识别商户')?.n
  if(name&&best.n==='未识别商户'){best.n=name;best.cat=autoCat(name,best.kind)}
  best.checked=false;best.problem='请核对';return [best]
 }
 return cards
}
let importPage=0,scanToken='',fillTarget='',merchantPick=null
function clearScans(){
 incoming=[];scanToken='';fillTarget='';merchantPick=null;reconciliation=null;scanBlocked.clear()
 if(native)bridge('dropScans')
}
function requestEvidence(scan){
 scanToken=uid()
 const el=$('#scanEvidence')
 if(!el)return
 el.innerHTML='<small>正在读取原图…</small>'
 bridge('scanEvidence',{key:scan.key,token:scanToken,merchantY:scan.merchantY||0,amountY:scan.amountY,bank:!!scan.bank})
}
function showEvidence(result){
 const el=$('#scanEvidence');if(!el||result.token!==scanToken)return
 let parts=[['商户和交易金额',result.block],['商户',result.name],['金额',result.total]].filter(([,s])=>s?.startsWith('data:image/jpeg;base64,'))
 el.innerHTML=parts.map(([label,s])=>'<img alt="原图中的'+label+'" src="'+h(s)+'">').join('')||'<small>无法显示原图，请手动核对</small>'
}
function scanChannelMatches(b,r){
 return !r.channel||!b.channel||b.channel===r.channel||
  b.bankNotice&&b.channel==='银行卡'&&['微信','支付宝'].includes(r.channel)||
  r.scan?.bank&&r.channel==='银行卡'&&['微信','支付宝'].includes(b.channel)
}
// A screenshot can refine a receipt without becoming a second transaction.
// Compare local calendar minutes. A missing date is usable only for a unique match today.
function screenshotPlan(){
 const byClock=new Map(),hits=new Map(),blocked=new Set(),existing=new Set(),matches=[],corrections=[]
 const key=r=>[r.kind,r.amt,clock(r.t)].join('|')
 const add=(map,k,v)=>{if(!map.has(k))map.set(k,[]);map.get(k).push(v)}
 if(!incoming.some(r=>r.scan?.hasClock))return {matches,blocked,existing,corrections}
 for(const b of data){
  if(!b.deleted&&!b.future&&!b.timeUnknown&&b.amt&&b.t)add(byClock,key(b),b)
 }
 for(const r of incoming){
  if(!r.scan?.hasClock||r.skip||!r.amt||!r.t||r.timeUnknown)continue
  const issues=r.scan.issues||[],missing=issues.includes('日期')
  const possible=(byClock.get(key(r))||[]).filter(b=>
   (missing||day(b.t)===day(r.t))&&scanChannelMatches(b,r)&&
   (!r.ref||!b.ref||r.ref===b.ref))
  if(!possible.length)continue
  blocked.add(r)
  for(const b of possible)add(hits,b.id,{bill:b,source:r,unique:possible.length===1})
 }
 for(const list of hits.values()){
  if(list.length!==1||!list[0].unique)continue
  const {bill:b,source:r}=list[0],issues=r.scan.issues||[]
  if(issues.includes('日期')&&day(b.t)!==today()||issues.some(k=>!['日期','渠道'].includes(k))||
     r.scan.choices?.length>1||r.scan.mismatch||b.state!=='posted'||r.kind==='move'||!merchantName(r)||r.n.length>80)continue
  if(noMerchant(b))matches.push({bill:b,source:r})
  else if(merchantName(b)&&merchantName(b).toLowerCase()===merchantName(r).toLowerCase())existing.add(r)
  else if(!b.manual&&canCorrectMerchant(b)&&b.channel===r.channel&&!issues.length)corrections.push(b.id)
 }
 return {matches,blocked,existing,corrections}
}
let scanBlocked=new Set()
function applyScreenshots(target=''){
 if(!incoming.some(r=>r.scan?.hasClock))return false
 load()
 const {matches,existing,corrections}=screenshotPlan()
 if(!target&&incoming.length===1&&corrections.length===1){
  merchantPreview(corrections[0])
  return true
 }
 const exact=matches.filter(m=>!target||m.bill.id===target)
 if(target&&(exact.length!==1||incoming.length!==1))return false
 if(!exact.length&&!existing.size)return false
 const items=exact.map(({bill:b,source:s})=>({id:b.id,t:b.t,amt:b.amt,kind:b.kind,channel:b.channel,
  updated:b.updated||0,n:s.n,cat:b.categoryChosen||b.cat&&b.cat!=='未分类'?b.cat:autoCat(s.n,b.kind),
  scanAt:s.t,scanChannel:s.channel||'',scanBank:!!s.scan.bank}))
 if(items.length){
  const saved=native?bridge('saveMerchants',{items}).saved:
   commit(items.map(i=>({...findRow(i.id),n:i.n,cat:i.cat,manual:true})))
  if(!saved){load();checkIncoming();preview();toast('原账已变更，请重新核对');return true}
  load()
 }
 const used=new Set([...existing,...exact.map(m=>m.source)])
 incoming=incoming.filter(r=>!used.has(r))
 importPage=0
 const message=[items.length?'已补全 '+items.length+' 笔原账':'',existing.size?'跳过 '+existing.size+' 笔已有账单':''].filter(Boolean).join('，')
 if(incoming.length){checkIncoming();preview();toast(message+'，其余请核对');return true}
 const id=items.length===1?items[0].id:''
 clearScans();closePanel()
 if(id)currentId=id
 draw()
 toast(message+'，未新增账单',id?'detail':'',id?'查看':'',id,5000)
 return true
}
function checkIncoming(){
 const {blocked}=statementMatches()
 scanBlocked=screenshotPlan().blocked
 const refs=new Set(),keys=new Set(),days=new Set(),looseDays=new Set(),unnamedDays=new Set(),unnamedMinutes=new Set(),automatic=new Set()
 for(let r of [...data,...incoming]){
  if(r.skip||r.deleted)continue
  const base=[r.channel,r.kind,r.amt].join('|'),minute=Math.floor(r.t/60000),date=day(r.t)
  const prefix=base+'|'+String(r.n||'').trim().toLowerCase().replace(/[\s（）()·-]/g,''),key=prefix+'|'+minute,d=prefix+'|'+date
  let ref=r.ref?r.channel+'|'+r.kind+'|'+r.ref:''
  const floating=r.timeUnknown||r.scan&&!r.scan.hasClock
  if(r.checked!==undefined){
   if(r.problem==='疑似重复')r.problem=r.scan?.issues?.length?'核对'+r.scan.issues.join('、'):r.uncertain?'请核对':''
   const missingMatch=floating?unnamedDays.has(base+'|'+date):unnamedMinutes.has(base+'|'+minute)
   const crossSource=r.scan?.bank&&!floating&&[minute-1,minute,minute+1].some(k=>automatic.has(base+'|'+k))
   if(scanBlocked.has(r)||!r.scan?.issues?.includes('日期')&&(blocked.has(r)||(ref&&refs.has(ref))||keys.has(key)||floating&&days.has(d)||looseDays.has(d)||missingMatch||crossSource)){
    r.problem='疑似重复';r.checked=false
   }
  }else if(['通知','页面'].includes(r.src)){
   automatic.add(base+'|'+minute)
   if(!r.manual&&/^(微信|支付宝)(支付|收款|转账|退款|红包|互转)?$/.test(r.n)){
    unnamedDays.add(base+'|'+date);unnamedMinutes.add(base+'|'+minute)
   }
  }
  if(r.scan?.issues?.includes('日期'))continue
  if(ref)refs.add(ref);keys.add(key);days.add(d);if(floating)looseDays.add(d)
 }
}
function findMerchantTargets(r){
 if(!r?.scan||r.skip||!r.amt||!r.n||r.n==='未识别商户'||r.scan.issues.some(k=>['金额','商户','时间'].includes(k)))return []
 return data.filter(b=>noMerchant(b)&&b.amt===r.amt&&b.kind===r.kind&&scanChannelMatches(b,r)&&
   (r.scan.issues.includes('日期')||day(b.t)===day(r.t))&&
   (!r.scan.hasClock||Math.abs((new Date(b.t).getHours()*60+new Date(b.t).getMinutes())-(new Date(r.t).getHours()*60+new Date(r.t).getMinutes()))<=2))
}
function merchantChoice(key,label,note,merchant,selected){
 return '<button class="payee-option" '+act('selectPayee',key)+' role="radio" aria-checked="'+selected+'">'+logo(merchant,39)+'<span><b>'+h(label)+'</b><small>'+h(note)+'</small></span><i>'+icon('check',17)+'</i></button>'
}
function payeeFooter(add=''){
 return '<div class="payee-footer"><div class="payee-discard" hidden><span>商户尚未保存</span>'+cap('discardPayee','放弃修改','','text')+cap('keepPayee','继续核对','','text')+'</div><div class="payee-actions">'+add+cap('savePayee','保存到原账')+'</div></div>'
}
function selectPayee(key){
 if(!merchantPick)return
 const i=Number(key),item=merchantPick.items[i]
 if(!Number.isInteger(i)||!item)return
 merchantPick.index=i
 for(const b of $$('.payee-option',layer))b.setAttribute('aria-checked',b.dataset.v===String(i)?'true':'false')
 const f=form('payeeName')
 if(f&&merchantPick.mode!=='existing')f.value=item.n
 if(merchantPick.mode==='name'&&item.scan?.key&&native)requestEvidence(item.scan)
 const save=$('[data-a=savePayee]',layer);if(save)save.disabled=false
 const warning=$('.payee-discard',layer);if(warning)warning.hidden=true
}
function guardPayee(){
 if(!merchantPick||!['fillMerchant','matchMerchant'].includes(activeSheet))return false
 if(merchantPick.index<0&&!val('payeeName')&&(!merchantPick.items.length||merchantPick.mode==='quick'))return false
 const box=$('.payee-discard',layer)
 if(!box)return false
 form('payeeName')?.blur()
 box.hidden=false
 return true
}
function offerMerchant(index=0,fromPreview=false){
 const r=incoming[index],matches=findMerchantTargets(r)
 if(!matches.length)return false
 merchantPick={mode:'existing',source:index,fromPreview,index:matches.length===1?0:-1,items:matches}
 const links=matches.map((b,i)=>merchantChoice(i,day(b.t)+'  '+billTime(b),b.channel+' · '+cash(b.amt),b,i===merchantPick.index)).join('')
 panel('matchMerchant','补到已有账单？','<div class="receipt-detail">'+logo(r,50)+amount(r.amt)+'</div>'+
  field('payeeName','截图中的商户',r.n,'text','商户名称','maxlength="80"')+
  section('选择原账，保留原时间和金额')+'<div class="rows" role="radiogroup">'+links+'</div>',payeeFooter(cap('newImport',fromPreview||scanBlocked.has(r)?'返回预览':'作为新账单','','soft')))
 $('[data-a=savePayee]',layer).disabled=merchantPick.index<0
 form('payeeName').oninput=()=>{$('[data-a=savePayee]',layer).disabled=merchantPick.index<0||!val('payeeName')}
 return true
}
function readImport(payload){
 incoming=[];merchantPick=null;fillTarget="";let fail=payload.failed||0
 for(let doc of payload.docs||[]){
  try{let rows=doc.type==='image'?ocrRows(doc):sheetRows(doc.type==='csv'?readCSV(doc.text):doc.cells);if(!rows.length)fail++;incoming.push(...rows)}catch{fail++}
 }
 if(payload.target==='merchant-batch'){
  if(!incoming.length){clearScans();missingMerchants();return toast('未读到记录，请选择解压后的微信或支付宝账单')}
  reviewMatches()
  if(fail)toast(fail+' 个文件未识别')
  return
 }
 if(applyScreenshots(payload.target||'')){if(fail)toast(fail+' 个文件未识别，已处理其余截图');return}
 if(payload.target)return merchantPreview(payload.target)
 if(!incoming.length){clearScans();closePanel();return toast('未识别到账单，请检查截图或导出文件')}
 checkIncoming();importPage=0
 if(incoming.length===1&&offerMerchant())return
 preview()
 if(fail)toast(fail+' 个文件未识别，已保留其他结果')
}
function canCorrectMerchant(r){
 return !!r&&!r.deleted&&!r.future&&r.state==='posted'&&r.kind==='out'&&
  ['通知','页面'].includes(r.src)&&!!merchantName(r)&&!noMerchant(r)
}
function merchantPreview(id){
 const target=findRow(id);fillTarget=id
 const correction=canCorrectMerchant(target)
 if(!target||!noMerchant(target)&&!correction){clearScans();closePanel();return toast('这笔账已变更')}
 incoming=incoming.filter(r=>!r.skip&&r.amt===target.amt&&r.kind===target.kind&&scanChannelMatches(target,r)&&
  (!r.scan||r.scan.issues.includes('日期')||day(r.t)===day(target.t)||
   correction&&r.scan.relative&&r.scan.hasClock&&clock(r.t)===clock(target.t))&&!r.scan?.issues?.includes('金额')&&
  r.n&&r.n!=='未识别商户'&&!/^(微信|支付宝)(支付|收款)?$/.test(r.n))
 incoming=incoming.flatMap(r=>[...new Set([r.n,...(r.scan?.choices||[])])].map(n=>n===r.n?r:{...r,n,cat:autoCat(n,r.kind)}))
 const clean=incoming.length===1&&!incoming[0].scan?.issues?.some(k=>k==='商户'||k==='时间')&&
  (!incoming[0].scan?.hasClock||Math.abs(incoming[0].t-target.t)<180000||incoming[0].scan.issues.includes('日期'))
 const index=clean?0:-1
 merchantPick={mode:'name',index,items:incoming,target:{...target},correction}
 const choices=incoming.map((r,i)=>merchantChoice(i,r.n,[r.scan?.hasClock?clock(r.t):'',r.scan?.relative&&day(r.t)!==day(target.t)?'截图使用相对日期，请核对':r.scan?.issues?.includes('商户')?'请核对名称':r.cat].filter(Boolean).join(' · '),r,i===index)).join('')
 const header='<div class="payee-head"><span>'+icon('receipt-text',21)+h(target.channel)+' · '+h(day(target.t))+' '+h(billTime(target))+'</span><b>'+cash(target.amt)+'</b></div>'
 const current=clean?incoming[0].n:''
 const input=field('payeeName','商户名称',current,'text','选择候选或直接填写','maxlength="80"')
 panel('fillMerchant',correction?'纠正商户':'补充商户',header+
  (correction?hint('原商户「'+target.n+'」'):'')+
  (choices?section('同金额的商户')+'<div class="rows" role="radiogroup">'+choices+'</div>':hint('没有找到金额一致的商户，请手动填写或换一张截图。',true))+
  (native&&incoming.some(r=>r.scan?.key)?'<div id="scanEvidence" class="scan-evidence"></div>':'')+input+hint(correction?'确认后只改这笔的商户名称。':'仅更新这笔，保留原时间、金额和已选分类。')+
  '<div class="rows">'+row('fillPhoto','images','重新选择截图','',id)+'</div>',payeeFooter())
 const save=$('[data-a=savePayee]',layer)
 if(native&&clean&&incoming[0].scan?.key)requestEvidence(incoming[0].scan)
 save.disabled=!current
 form('payeeName').oninput=()=>{
  save.disabled=!val('payeeName')
  if(val('payeeName')!==incoming[merchantPick.index]?.n){
   merchantPick.index=-1
   for(const b of $$('.payee-option',layer))b.setAttribute('aria-checked','false')
  }
 }
}
function savePayee(){
 const state=merchantPick
 if(!state)return
 const isExisting=state.mode==='existing',picked=state.items[state.index]
 const target=isExisting?picked:state.target,r=isExisting?incoming[state.source]:state.mode==='quick'?null:picked
 const name=val('payeeName')
 if(!target||!name)return toast('请选择原账并填写商户名称')
 if(noMerchant({...target,n:name}))return toast('请填写具体商户名称')
 const resume=changed=>{
  if(returnToDayAfterPayee())return
  if(!state.fromPreview){clearScans();closePanel();return}
  merchantPick=null
  if(changed)incoming.splice(state.source,1)
  if(!incoming.length){clearScans();closePanel();return}
  importPage=Math.min(importPage,Math.ceil(incoming.length/45)-1)
  checkIncoming();preview()
 }
 load()
 const row=findRow(target.id)
 const correcting=state.correction&&state.mode==='name'
 if(!row||(correcting?!canCorrectMerchant(row)||row.n!==target.n||row.updated!==target.updated:!noMerchant(row))||
    row.amt!==target.amt||row.kind!==target.kind||row.channel!==target.channel||row.t!==target.t||
    (r&&(row.amt!==r.amt||row.kind!==r.kind||!scanChannelMatches(row,r)))||
    (isExisting&&!findMerchantTargets(r).some(x=>x.id===row.id))){
  resume(false);return toast('原账已变更，请重新核对')
 }
 if(correcting&&name===row.n)return toast('商户名称没有变化')
 const updated={...row,n:name,cat:correcting||row.categoryChosen||row.cat&&row.cat!=='未分类'?row.cat:autoCat(name,row.kind),manual:true,merchantInferred:false}
 if(native){
  const ack=bridge('saveMerchant',{id:row.id,updated:row.updated||0,amt:row.amt,channel:row.channel,t:row.t,kind:row.kind,n:name,cat:updated.cat,
    ...(correcting?{previousName:target.n}:{})})
  if(!ack.saved){load();resume(false);return toast('原账已变更，请重新核对')}
  load()
 }else if(!commit([updated]))return
 currentId=row.id;resume(true)
 if(activeSheet==='preview')toast('已补到原账，未新增支出')
 else toast('商户已保存','detail','查看',row.id)
}
function scanDates(value){
 let t=dateOf(value)
 if(!Number.isFinite(+t))return toast('请选择日期')
 for(const r of incoming){
  if(!r.scan?.issues?.includes('日期')||r.skip)continue
  let d=new Date(r.t);d.setFullYear(t.getFullYear(),t.getMonth(),t.getDate());r.t=+d
  r.scan.issues=r.scan.issues.filter(k=>k!=='日期')
  r.problem=r.scan.issues.length?'核对'+r.scan.issues.join('、'):''
  r.uncertain=!!r.problem
  r.checked=!r.problem
 }
 if(!applyScreenshots()){checkIncoming();preview()}
}
function preview(){
 let start=importPage*45,rows=incoming.slice(start,start+45),waiting=incoming.filter(r=>r.problem&&!['疑似重复','已跳过'].includes(r.problem)).length
 const dates=incoming.filter(r=>r.scan?.issues?.includes('日期')&&!r.skip).length
 const dateBox=dates?'<div class="scan-date"><div><strong>'+dates+' 笔缺少日期</strong><small>保留已识别的时间</small></div>'+cap('scanToday','今天','','pill')+cap('pickScanDate','选日期','','pill')+'</div>':''
 const summary='<div class="scan-summary"><span>共 '+incoming.length+' 笔</span><span>待核对 '+waiting+' 笔</span><span>疑似重复 '+incoming.filter(r=>r.problem==='疑似重复').length+' 笔</span></div>'
 const list=rows.map((r,i)=>{
  const missing=r.scan?.issues?.includes('日期')
  const canFill=r.problem==='疑似重复'&&r.scan&&findMerchantTargets(r).length
  const link=canFill?'<button class="match-link" '+act('matchIncoming',i+start)+'>'+icon('link-2',16)+'补到原账'+icon('chevron-right',15)+'</button>':''
  let description=[missing?'日期待补':day(r.t),r.scan?r.scan.hasClock?clock(r.t):'':r.timeUnknown?'':clock(r.t),r.scan?.bank?r.channel:r.cat].filter(Boolean).join(' · ')
  return '<div class="line-select scan-row"><label><input type="checkbox" aria-label="选择'+h(r.n)+'" class="check" data-index="'+(i+start)+'" '+(r.checked?'checked':'')+' '+(!r.amt||r.problem==='已跳过'||missing||scanBlocked.has(r)||r.scan?.issues.some(k=>k==='金额'||k==='商户')?'disabled':'')+'></label><button class="bill" '+act('editIncoming',i+start)+'><div class="stub-left">'+(r.scan?.bank?'<span class="bank-mark">'+icon('landmark',19)+'</span>':logo(r,34))+'<div class="copy"><strong>'+h(r.n)+'</strong><small>'+h(description)+'</small></div></div><div class="stub-right"><strong>'+(r.amt?cash(r.amt):'待核对')+'</strong><small class="'+(r.problem?'warn':'')+'">'+h(r.problem||kinds[r.kind])+'</small></div></button></div>'+link
 }).join('')
 const canMatch=statementMatches().matches.length
 const matchTool=canMatch?'<div class="rows">'+row('reviewMatches','link-2','补到已有账单',canMatch+' 笔商户')+'</div>':''
 panel('preview','导入预览',summary+matchTool+dateBox+'<div class="inline scan-actions">'+cap('selectSafe','选择可导入项','','pill')+cap('selectNone','全不选','','pill')+'</div>'+list+(incoming.length>45?'<div class="first-tools">'+cap('pageImport','上一页',-1,'soft')+cap('pageImport','下一页',1,'soft')+'</div>':''),cap('commitImport','导入'),true)
 const update=()=>{const count=incoming.filter(r=>r.checked).length,button=$('.foot button');button.textContent=count?'导入 '+count+' 笔'+(cfg.hide||new Set(incoming.filter(r=>r.checked).map(r=>r.kind)).size>1?'':'　'+cash(sum(incoming.filter(r=>r.checked),r=>r.amt))):dates?'请先补充日期':'请选择账单';button.disabled=!count}
 $$('.check',layer).forEach(x=>x.onchange=()=>{incoming[+x.dataset.index].checked=x.checked;update()});update()
}
function importAction(a,v,b){
 switch(a){
 case 'import':{let batches=[...new Set(data.map(r=>r.batch).filter(Boolean))];panel('import','导入与识别','<div class="rows">'+row('ocr','images','截图与长截图','离线识别')+row('files','file-spreadsheet','微信、支付宝账单','CSV / XLSX')+(data.some(r=>noMerchant(r)&&r.kind==='out')?row('matchFiles','store','从官方账单补商户','只补原账'):'')+'</div>'+hint('截图与唯一原账的时间、金额和收支方向一致时，直接补齐商户。其他记录先预览。官方账单请先解压。')+(batches.length?section('导入记录')+batches.slice(0,12).map(id=>row('undoImport','undo-2',day(+id)+' '+clock(+id),data.filter(r=>r.batch===id).length+' 笔 · 撤销',id)).join(''):''));break}
 case 'ocr':pickImage('ocr');break
 case 'files':if(!native)return toast('请在 Android 应用中选择文件');bridge('pick',{type:a});break
 case 'fillPhoto':pickImage('ocr',v);break
 case 'quickMerchant':quickMerchant(v);break
 case 'matchFiles':pickStatements();break
 case 'reviewMatches':reviewMatches(true);break
 case 'matchAll':case 'matchNone':updateMatches(a==='matchAll');break
 case 'saveMatches':saveMatches();break
 case 'leaveMatches':leaveMatches();break
 case 'fillManual':clearScans();edit(findRow(v)||{});break
 case 'newImport':merchantPick=null;preview();break
 case 'matchIncoming':if(!offerMerchant(+v,true)){checkIncoming();preview();toast('原账已变更，请重新核对')}break
 case 'selectPayee':selectPayee(v);break
 case 'discardPayee':if(returnToDayAfterPayee())break;if(merchantPick?.fromPreview){merchantPick=null;preview()}else{clearScans();closePanel()}break
 case 'keepPayee':$('.payee-discard',layer).hidden=true;break
 case 'savePayee':savePayee();break
 case 'scanToday':scanDates(today());break
 case 'pickScanDate':panel('scanDates','补充日期',field('scanDate','所有缺日期的截图账单',today(),'date'),cap('cancelScanDate','返回','','soft')+cap('setScanDate','使用这个日期'));break
 case 'cancelScanDate':preview();break
 case 'setScanDate':scanDates(val('scanDate'));break
 case 'editIncoming':edit(incoming[+v],+v);break
 case 'selectSafe':case 'selectNone':incoming.forEach(r=>r.checked=a==='selectSafe'&&!r.problem);preview();break
 case 'pageImport':importPage=clamp(importPage+Number(v),0,Math.ceil(incoming.length/45)-1);preview();break
 case 'commitImport':{
  if(incoming.some(r=>r.checked&&r.scan)){
   load()
   const collisions=screenshotPlan().blocked
   if(incoming.some(r=>r.checked&&collisions.has(r))){
    if(!applyScreenshots()){checkIncoming();preview();toast('已找到同时间同金额的原账，请核对')}
    return
   }
  }
  let batch=Date.now(),rows=incoming.filter(r=>r.checked&&r.amt>0&&!scanBlocked.has(r)).map(r=>{let {checked,problem,uncertain,skip,line,scan,remember,...other}=r;return {...other,batch,...(scan?{timeUnknown:!scan.hasClock}:{})}});if(!rows.length)return toast('请选择要导入的账单');if(rows.some(r=>r.kind==='move'&&(!r.to||r.account==='未知账户'||r.to===r.account)))return toast('请核对互转账户');for(let r of incoming)if(r.checked&&r.remember&&r.n&&!['constructor','__proto__','prototype'].includes(r.n))cfg.rules[r.n]={cat:r.cat,kind:r.kind};if(commit(rows,true)){clearScans();currentId='';closePanel();toast('已导入 '+rows.length+' 笔','undoImport','撤销',batch,6000)}break}
 case 'undoImport':{let arr=data.filter(r=>String(r.batch)===v);ask('撤销导入','将移除这一批的 '+arr.length+' 笔账单。',()=>removeRows(arr),'撤销导入');break}
 default:return false
 }return true
}
