// Screen coordinates are in the original image. A receipt is anchored to its payment
// heading, never to each decimal string on the screen.
const scanDate=/(?:20\d{2}[年/.\-]\d{1,2}[月/.\-]\d{1,2}|\d{1,2}[月/]\d{1,2})日?(?:\s+\d{1,2}:\d{2}(?::\d{2})?)?|(?:今天|昨天|前天)(?:\s*\d{1,2}:\d{2})?/
const scanTime=/^(?:上午|下午|晚上|中午|凌晨)?\s*(\d{1,2}):(\d{2})(?::\d{2})?$/
const scanLabel=/^(?:扣费服务|收款方(?:全称|名称)?|商家(?:名称|全称)?|商户(?:名称|全称)?|收款商户|交易对方|对方名称|收款人|付款方|服务提供方|收款单位)\s*:?\s*(.*)$/
const scanFailed=/失败|已取消|交易关闭|已关闭|退款中|待支付|待付款|未付款|已撤销|处理中|待收款|未支付/
const scanPaid=/^(?:(?:使用|通过|已从|从).{1,30}(?:支付|付款|扣款|扣费)|(?:微信|支付宝)?(?:支付成功|付款成功|扣款成功|交易成功|收款成功|退款成功|转账成功|已支付|已付款|已收款|已到账))(?:[:\s¥+\d,.\-元]*)$/
const scanDetail=/账单详情|交易详情|查看订单|查看详情|扣费服务|扣费内容|支付分记录|查看账单|订单详情|支付凭证/
const scanExcluded=/合计|累计|总额|优惠|手续费|节省|原价|抵扣|立减|折扣|余额(?!宝)|本月|共\d+笔|订单金额|应付金额|可用额度|积分|零钱余额|服务费|返现/
const scanExplicit=/(?:实际支付|实付(?:金额)?|实际付款|退款金额|到账金额|实收金额|实付人民币)[:\s¥]*([+\-]?[\d,]+(?:\.\d{1,2})?)(?![\d.])/
function scanText(s){
 return String(s||'').normalize('NFKC').replace(/[￥]/g,'¥').replace(/[—−–﹣]/g,'-')
 .replace(/(\d)\s*[。·]\s*(?=\d{2}(?:\D|$))/g,'$1.').replace(/(\d)\s*\.\s*(?=\d)/g,'$1.')
 .replace(/([¥+\-])\s+(?=[\d¥])/g,'$1').replace(/([\u3400-\u9fff])\s+(?=[\u3400-\u9fff])/g,'$1').trim()
}
function scanLines(doc){
 const rows=[]
 for(const [index,line] of (doc.lines||[]).entries()){
  const parts=[],boxes=[]
  for(const [j,part] of line.parts.entries()){
   let s=scanText(part),box=line.boxes?.[j]
   if(!s)continue
   // Left-aligned logos often decode as "m", a glyph, or two tiny words.
   if(line.parts.length>1&&box&&box.w<doc.width*.088&&box.x<doc.width*.22&&
      (box.h<line.h*.72||s.length===1)&&!/^[¥+\-\d]$/.test(s))continue
   if(line.parts.length>1&&!box&&/^[A-Za-z]$/.test(s))continue
   parts.push(s);boxes.push(box)
  }
  if(!parts.length)continue
  let s=scanText(parts.join(' ')).replace(/([¥+\-])\s+(?=[+\-¥\d])/g,'$1')
  if(line.y!=null&&doc.width&&line.y<doc.width*.074&&line.h<doc.width*.053&&
    (/\d{1,2}:\d{2}|KB\/S|MB\/S|[0-9]G\b/i.test(s)||!/[一-龥¥]/.test(s)))continue
  if(line.y!=null&&doc.width&&line.y<doc.width*.19&&/微信支付|^支付宝/.test(s)&&!/\d/.test(s))s=s.includes('微信支付')?'微信支付':'支付宝'
  rows.push({y:line.y??index*52,h:line.h||0,parts,boxes,s,index})
 }
 return rows
}
function scanName(s){
 let n=scanText(s).replace(/^[^\u3400-\u9fffA-Za-z0-9]+|[\s:>›»→]+$/g,'').replace(/^(?:[a-zA-Z]\s+|支付\s*)(?=[一-龥]{2,})/,'')
 n=n.replace(/([a-zA-Z一-龥])\s*\(\s*[*＊•]{1,6}\s*[A-Za-z一-龥]{0,3}\s*\)$/,'$1').trim()
 if(!n||n.length<2||n.length>60||!/[A-Za-z一-龥]/.test(n)||scanDate.test(n)||scanTime.test(n)||scanFailed.test(n)||scanPaid.test(n)||
   /^(?:微信支付|微信收款|支付宝|支付通知|交易提醒|账单|交易详情|详情|完成|关闭|返回|更多|全部|支付方式|付款方式|付款金额|交易金额|金额|转账时间|交易时间|支付时间|扣费内容|扣费时间|订单|支付服务|按时支付|先购后付|支付凭证|使用|通过|查看|小窗打开|我的账单|银行卡|零钱|花呗|余额宝|付款码|收支|收入|支出|分类|收款方|退款金额|实付|商户名称|优惠|支付分记录|收款成功|付款成功|支付成功|已支付|已付款|服务通知|交易单号|商户单号|支付有优惠|你已|账单服务|继续支付)|\d{1,2}:\d{2}|KB\/S|[¥￥]|银行.*\d{3}|^\d+[.,]\d+元?$|^微信$/i.test(n))return ''
 return n
}
function receiptAmount(row,width){
 if(!row)return null
 const s=row.s,explicit=s.match(scanExplicit)
 if(!explicit&&(scanExcluded.test(s)||scanFailed.test(s)||scanDate.test(s)||scanTime.test(s)))return null
 let v=explicit?.[1]||s.replace(/^(?:支付成功|付款成功|交易成功|收款成功|退款成功|已支付|已付款|付款金额|支付金额|交易金额|金额)[:\s]*/,'').replace(/\s+/g,'')
 if(!/^(?:[+\-]?¥?|¥[+\-]?|[Yy])\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?元?$|^(?:[+\-]?¥?|¥[+\-]?|[Yy])\d{1,12}(?:\.\d{1,2})?元?$/.test(v))return null
 if(!explicit&&!/[¥Yy元.]/.test(v))return null
 let amt=cents(v.replace(/[^0-9,.]/g,''))
 if(!amt||amt>99999999999999)return null
 let box=row.boxes?.find((b,j)=>b&&/\d/.test(row.parts[j]))
 const score=(explicit?10:0)+(/[¥元]/.test(v)?3:0)+(/\.\d{2}/.test(v)?1:0)+Math.min(6,(row.h||0)*52/(width||1080))+
    (box&&Math.abs(box.x+box.w/2-width/2)<width*.2?2:0)+(box?.p||85)/100
 return {row,amt,positive:v.includes('+'),score,explicit:!!explicit,weak:!!box&&(box.p<82||box.min<36||box.disputed)||/^[yY]/.test(v)}
}
function receiptTime(rows,from,to,width){
 let clockText='',dateText=''
 for(let k=from;k<to;k++){
  const row=rows[k],s=row.s
  const d=s.match(scanDate)
  if(d)dateText=d[0]
  if(scanTime.test(s)&&!(row.y<.085*(width||0)&&row.index===0))clockText=s
 }
 let missing=!dateText
 if(!dateText)dateText=today()
 else dateText=dateText.replace(/^(今天|昨天|前天)/,m=>day(offset(Date.now(),-['今天','昨天','前天'].indexOf(m)))+' ')
 if(clockText&&!dateText.includes(':')){
  let m=clockText.match(scanTime),hour=+m[1]
  if(/下午|晚上|中午/.test(clockText)&&hour<12)hour+=12
  if(/凌晨|上午/.test(clockText)&&hour===12)hour=0
  if(hour<24&&+m[2]<60)dateText+=' '+pad(hour)+':'+m[2]
 }
 let t=parseDate(dateText)
 return {t:t||+dateOf(today()),missingDate:missing||!t,hasClock:dateText.includes(':')}
}
function cardName(rows,start,anchor,limit,money){
 let header=null,label=null
 for(let k=start;k<limit;k++){
  let row=rows[k],s=row.s,m=s.match(scanLabel)
  if(m){
   let field=m[1]?row:rows[k+1],name=scanName(m[1]||(k+1<limit?field?.s:''))
   if(name&&!/^单号|^编号|^信息$|^服务$/.test(name)){label={name,row:field};break}
  }
 }
 for(const i of [anchor-1,anchor-2,anchor-3,anchor-4,money+1,money-1,money-2,anchor+1]){
  if(i<start||i>=limit)continue
  const row=rows[i]
  if(scanDetail.test(row.s)||scanLabel.test(row.s)||scanExcluded.test(row.s))continue
  const name=scanName(row.s)
  if(name){header={name,row};break}
 }
 const found=label||header
 if(!found)return {name:'',weak:true}
 const box=found.row.boxes[found.row.boxes.length-1]
 let weak=!!box&&(box.p<88||box.min<50||box.disputed)
 if(label&&header){
  if(label.name===header.name)weak=false
  else if(!header.name.endsWith(label.name)&&!label.name.endsWith(header.name))weak=true
 }
 return {...found,weak}
}
function receiptRows(doc,rows){
 const text=rows.map(r=>r.s).join('\n')
 const channel=/微信|零钱|财付通|支付分记录/.test(text)?'微信':/支付宝|余额宝|花呗/.test(text)?'支付宝':''
 const anchors=[]
 for(const [i,row] of rows.entries()){
  if(!scanPaid.test(row.s))continue
  const prev=anchors[anchors.length-1]
  if(prev!=null&&i-prev<=2&&!rows.slice(prev,i).some(x=>receiptAmount(x,doc.width)))continue
  anchors.push(i)
 }
 const feed=anchors.length>0&&(/(?:使用|通过|已从).{1,30}(?:支付|付款|扣款|扣费)|账单详情|查看订单|扣费服务/.test(text)||anchors.length>1)
 if(!feed&&(!anchors.length||rows.filter(r=>/[+\-]\s*[\d¥]/.test(r.s)).length>1))return null
 const results=[]
 for(let j=0;j<anchors.length;j++){
  const a=anchors[j],next=anchors[j+1]??rows.length,prev=anchors[j-1]??-1
  let start=prev+1,end=next
  for(let k=a-1;k>prev;k--){
   let s=rows[k].s
   if(scanTime.test(s)||scanDate.test(s)){start=k;break}
   if(scanDetail.test(s)||receiptAmount(rows[k],doc.width)){start=k+1;break}
  }
  for(let k=a+1;k<next;k++){
   const s=rows[k].s
   if(/查看订单详情|查看详情|我的账单/.test(s)){end=k;break}
   if(j+1<anchors.length&&(scanTime.test(s)||scanDate.test(s))){end=k;break}
  }
  let picks=[]
  for(let k=a;k<end;k++){
   const r=rows[k]
   if(k>a&&feed&&/账单详情|支付分记录|扣费服务|扣费内容/.test(r.s))break
   let hit=receiptAmount(r,doc.width)
   if(hit)picks.push({...hit,i:k})
  }
  // A payment header can be below the total on single-result pages.
  if(!picks.length&&!feed&&a>0){
   let hit=receiptAmount(rows[a-1],doc.width);if(hit)picks.push({...hit,i:a-1})
  }
  if(!picks.length)continue
  picks.sort((a,b)=>b.score-a.score)
  const best=picks[0],merchant=cardName(rows,start,a,end,best.i)
  const time=receiptTime(rows,start,feed?a+1:end,doc.width)
  const kind=/退款|退回/.test(rows[a].s)?'refund':best.positive||/收款成功|已收款|已到账/.test(rows[a].s)?'in':'out'
  const conflict=picks.some(p=>!best.explicit&&p.amt!==best.amt)
  const unresolved=conflict&&picks.some(p=>p.amt!==best.amt&&best.score-p.score<1)
  const issues=[]
  if(!merchant.name||merchant.weak)issues.push('商户')
  if(best.weak||conflict)issues.push('金额')
  if(time.missingDate)issues.push('日期')
  if(!channel)issues.push('渠道')
  const skip=rows.slice(a,end).some(r=>scanFailed.test(r.s))
  let item=candidate({n:merchant.name,amt:unresolved?0:best.amt,kind,t:time.t,channel,src:'截图',note:'',uncertain:!!issues.length,skip,line:best.row.index})
  if(!skip&&issues.length)item.problem='核对'+issues.join('、')
  item.scan={key:doc.key,amountY:best.row.y,merchantY:merchant.row?.y||0,issues,hasClock:time.hasClock}
  results.push(item)
 }
 return results.length?results:null
}
function ocrRows(doc){
 const rows=scanLines(doc)
 const cards=receiptRows(doc,rows)
 if(cards)return cards
 // Ledger lists and exported single receipts use a different layout.
 const simple=ledgerRows({...doc,lines:rows})
 for(const item of simple){
  const row=rows[item.line],issues=[]
  if(item.problem?.includes('日期'))issues.push('日期')
  if(item.problem?.includes('商户'))issues.push('商户')
  if(row?.boxes?.some(b=>b&&(b.p<79||b.disputed)))issues.push('金额')
  if(issues.length&&!item.skip){item.checked=false;item.problem='核对'+issues.join('、')}
  item.scan={key:doc.key,amountY:row?.y||0,merchantY:0,issues,hasClock:!item.timeUnknown}
 }
 return simple
}

