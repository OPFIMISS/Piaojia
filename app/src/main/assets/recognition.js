// Screen coordinates are in the original image. A receipt is anchored to its payment
// heading, never to each decimal string on the screen.
const scanDate=/(?:20\d{2}[年/.\-]\d{1,2}[月/.\-]\d{1,2}|\d{1,2}[月/]\d{1,2})(?:日\s*|\s+)?(?:\d{1,2}:\d{2}(?::\d{2})?)?|(?:今天|昨天|前天)(?:\s*\d{1,2}:\d{2})?/
const scanTime=/^(?:上午|下午|晚上|中午|凌晨)?\s*(\d{1,2}):(\d{2})(?::\d{2})?$/
const scanLabel=/^(?:(?:服务商家|服务商户|扣费服务|扣款服务|扣费商家|扣款商家|扣费商户|代扣商户)(?:名称)?|收款方(?:全称|名称)?|商家(?:名称|全称|简称)|商户(?:名称|全称|简称)|(?:商家|商户)(?=[:\s]|$)|收款商户|扣款商户|收款商家|交易对方|对方名称|收款人|付款方|付款人|服务提供方|收款单位)(?!式|单号|订单|编号|账户|账号|姓名|信息|详情|助手|服务|备注|优惠)\s*:?\s*(.*)$/
const scanOther=/^(?:商品(?:名称|说明|详情)?|备注|摘要|扣[费款]内容|服务内容|服务名称|先享服务|付款方式|支付方式|扣款方式|收款方式|商户单号|商户订单号|交易单号|订单号|交易编号|银行账户|付款账户|收款账户|优惠信息|服务说明|付款金额|头像|图标|图片|按钮|广告|营销|推荐|活动|会员权益)/
const splitCaption=/^(?:商品(?:名称|说明|详情)?|备注|摘要|扣[费款]内容|服务内容|服务名称|先享服务|付款方式|支付方式|扣款方式|收款方式|付款方|付款人|订单号|商户单号|商户订单号|交易单号):?$/
function scanDirection(s,income){
 return income?!/^(?:收款人|收款方|收款单位)/.test(s):!/^付款[人方]/.test(s)
}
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
    const next=line.boxes?.[j+1]
    if(j===0&&box&&next&&box.x<doc.width*.12&&box.x+box.w<=doc.width*.15&&box.w<=doc.width*.085&&
      next.x>=doc.width*.135&&next.x<doc.width*.27&&next.x>=box.x+box.w&&next.w>=doc.width*.067&&
      !/^[¥+\-\d.]+$/.test(s)&&!scanLabel.test(s)&&!scanOther.test(s))continue
   if(line.parts.length>1&&box&&box.w<doc.width*.088&&box.x<doc.width*.22&&
      !/^[日月元向在于支出收入余额技商户可付扣款至给]$/.test(s)&&
      (box.h<line.h*.72||s.length===1)&&!/^[¥+\-\d]$/.test(s))continue
   if(line.parts.length>1&&!box&&/^[A-Za-z]$/.test(s))continue
   parts.push(s);boxes.push(box)
  }
  if(!parts.length)continue
  let s=scanText(parts.join(' ')).replace(/([¥+\-])\s+(?=[+\-¥\d])/g,'$1')
  // OCR may join an ISO date and a two-digit clock into one run of digits.
  s=s.replace(/(20\d{2}[-/.]\d{1,2}[-/.]\d{2})(?=\d{2}:\d{2}(?::\d{2})?(?:$|\s))/,'$1 ')
  const labelled=s.match(/^(?:交易|支付|付款|扣款|扣费|消费|入账)时间\s*:?\s*((?:上午|下午|晚上|中午|凌晨)?\s*\d{1,2})[:.](\d{2})(?::\d{2})?$/)
  if(labelled){
   s=labelled[1]+':'+labelled[2]
   parts.splice(0,parts.length,s)
  }
  if(line.y!=null&&doc.width&&line.y<doc.width*.074&&line.h<doc.width*.053&&!/银行|账户|尾号|支出|收入|商户/.test(s)&&
    (/\d{1,2}:\d{2}|KB\/S|MB\/S|[0-9]G\b/i.test(s)||!/[一-龥¥]/.test(s)))continue
  if(line.y!=null&&doc.width&&line.y<doc.width*.19&&/微信支付|^支付宝/.test(s)&&!/\d/.test(s))s=s.includes('微信支付')?'微信支付':'支付宝'
  const logoOnly=boxes.length===1&&boxes[0]&&boxes[0].x<doc.width*.12&&boxes[0].x+boxes[0].w<=doc.width*.15&&boxes[0].w<=doc.width*.085
  rows.push({y:line.y??index*52,h:line.h||0,parts,boxes,s,index,logoOnly})
 }
 return rows
}
function receiptFragments(rows){
 const result=[]
 for(let i=0;i<rows.length;i++){
  const start=rows[i]
  if(/^¥$/.test(start.s)&&rows[i+1]&&/^\d{1,9}(?:\.\d{2})?$/.test(rows[i+1].s)){
   let n=1,value=rows[i+1].s
   if(!value.includes('.')&&rows[i+2]?.s==='.'&&/^\d{2}$/.test(rows[i+3]?.s||'')){
    value+='.'+rows[i+3].s;n=3
   }else if(!value.includes('.')&&/^\.\d{2}$/.test(rows[i+2]?.s||'')){value+=rows[i+2].s;n=2}
   const parts=rows.slice(i,i+n+1)
   if(value.includes('.')&&parts.every((r,k)=>!k||r.y-parts[k-1].y<=Math.max(r.h,parts[k-1].h)*2)){
    const s='¥'+value
    result.push({...start,s,parts:[s],h:Math.max(...parts.map(r=>r.h)),boxes:parts.flatMap(r=>r.boxes),joined:true})
    i+=n;continue
   }
  }
  result.push(start)
 }
 return result
}
function scanName(s){
 let n=scanText(s).replace(/([A-Za-z0-9一-龥])\s*[丨｜│|]\s*(?=[A-Za-z0-9一-龥])/g,'$1|')
 if(scanPaid.test(n)||scanOther.test(n)||/^(?:付款方|付款人|收款方式|支付成功|交易成功|式[: ]|成功$|失败$|完成$|微信支付凭证)|^\(?\s*[*•]{1,6}\s*[a-zA-Z\u3400-\u9fff]{0,3}\s*\)?$/.test(n))return ''
 n=n.replace(/^[^\u3400-\u9fffA-Za-z0-9]+|[\s:>›»→]+$/g,'').replace(/^(?:[a-zA-Z]|支付)\s+(?=[一-龥]{2,})/,'')
 n=n.replace(/([a-zA-Z0-9一-龥])\s*\(\s*[*＊•]{1,6}\s*[A-Za-z一-龥]{0,3}\s*\)$/,'$1').trim()
 if(!n||n.length<2||n.length>60||!/[A-Za-z一-龥]/.test(n)||scanDate.test(n)||scanTime.test(n)||scanFailed.test(n)||scanPaid.test(n)||
   /^(?:微信支付|微信收款|支付宝|支付通知|交易提醒|账单|交易详情|详情|完成|关闭|返回|更多|全部|支付方式|付款方式|付款金额|交易金额|金额|转账时间|交易时间|支付时间|扣费内容|扣费时间|订单|支付服务|按时支付|先购后付|支付凭证|使用|通过|查看|小窗打开|我的账单|银行卡|零钱|花呗|余额宝|付款码|收支|收入|支出|分类|收款方|退款金额|实付|商户名称|优惠|支付分记录|收款成功|付款成功|支付成功|已支付|已付款|服务通知|交易单号|商户单号|支付有优惠|你已|账单服务|继续支付)|\d{1,2}:\d{2}|KB\/S|[¥￥]|银行.*\d{3}|^\d+[.,]\d+元?$|^微信$/i.test(n))return ''
 if(/^(?:可用|余额|转入|转出|付款给|扫码付款|收钱码|商家服务|立即|领取|关注|返回应用|确认付款|交易状态|当前状态|商品说明|交易分类|交易类型|联系商家|打开小程序|收款码|你已|您已|支付安全|微信红包)|^额[。,.]?$|(?:支出|收入|扣款|消费)\s*[,。]|可用余|(?:支出|收入)\d.*元/.test(n))return ''
 return n
}
// A bank message can wrap in the middle of a name, a date, a decimal or even
// the word 余额. Keep offsets so review points to the actual rows on the image.
function bankMessages(doc,rows){
 const parts=[],spans=[]
 let length=0
 for(const row of rows){
  for(const [i,part] of row.parts.entries()){
   const value=part.replace(/\s+/g,'').replace(/[‐‑‒―﹘]/g,'-')
   if(!value)continue
   parts.push(value)
   spans.push({start:length,end:length+value.length,row,box:row.boxes[i]})
   length+=value.length
  }
 }
 const text=parts.join('')
 const header=/[【\[][\u3400-\u9fff]{0,16}(?:银行|农商行|信用社|农信|建行|工行|招行|农行|中行|交行|邮储)[】\]]/g
 const account=/(?:您(?:的)?(?:尾号(?:为)?|账户|帐号|账号|卡号|储蓄卡|借记卡|信用卡)|您?尾号(?:为)?)(?:是|为)?[(*尾号卡为:]*\d{2,}/g
 const headers=[...text.matchAll(header)],accounts=[...text.matchAll(account)]
 const payment=/(?:支出|消费|扣款|付款|支付|扣费|转出|转入|收入|入账|存入|收到退款|退款到账|退款入账|退回|退款)(?:金额)?(?:成功)?[:为]*((?:人民币|CNY|RMB|¥)?[+\-]?(?:\d{1,3}(?:,\d{3})+|\d{1,11})(?:\.\d{1,2})?)(?:元|(?=(?:[,。;]|$)))/gi
 const balance=/(?:可用|账户|活期|账面|剩余|卡内)?余额(?!宝)|可用额度|剩余可用|可用余(?:额)?[:为¥\d]/
 if(!headers.length&&!accounts.length){
  // A cropped message with no identifiable beginning must not fall back
  // to parsing a balance as a ledger row.
  return balance.test(text)&&(/短信\/彩信|短信\/?信息/.test(text)||/向(?:支付宝|微信|财付通).{1,65}支出|(?:公司|商户)支出[\d.]+元/.test(text))?[]:null
 }
 if(!headers.length&&!balance.test(text)&&!/(?:支出|消费|扣款|入账|收入|转入|转出|退款).{0,12}元/.test(text))return null
 const starts=[]
 for(const marker of [...headers,...accounts].sort((first,second)=>first.index-second.index)){
  const last=starts[starts.length-1]
  if(last===undefined||/^[【\[]/.test(marker[0])||/(?:支出|收入|消费|扣款|付款|支付|转入|转出|退款|余额|入账|可用额度)/.test(text.slice(last,marker.index)))starts.push(marker.index)
 }
 const bills=[]
 let previous=null
 let cursor=0
 for(const [index,start] of starts.entries()){
  const end=Math.min(starts[index+1]??text.length,start+420)
  while(cursor<spans.length&&spans[cursor].end<=start)cursor++
  const covered=(lo,hi)=>{
   const list=[]
   for(let i=cursor;i<spans.length&&spans[i].start<start+hi;i++)if(spans[i].end>start+lo)list.push(spans[i])
   return list
  }
  const msg=text.slice(start,end).split(/短信\/彩信|(?:点击|回复).{0,6}(?:查询|办理)/)[0]
  const body=msg.split(balance)[0]
  const prior=previous
  previous=null
  const charges=[...body.matchAll(payment)]
  if(!charges.length||scanFailed.test(msg)||/验证码|动态码|预授权|预扣款|预计|即将|将于|拟向|待扣|未扣|单笔限额|累计|合计|还款提醒|美元|港币|港元|外币|日元|欧元/.test(body))continue
  const hit=charges[0],raw=hit[1],label=hit[0].slice(0,hit[0].indexOf(raw))
  if(!hit[0].endsWith('元')&&!/人民币|¥|CNY|RMB/i.test(raw))continue
  const amt=cents(raw.replace(/[^0-9.,]/g,''))
  if(!amt||amt>99999999999999)continue
  const kind=/退/.test(label)?'refund':/收入|入账|转入|存入/.test(label)?'in':'out'
  const prefix=body.slice(0,hit.index)
  const date=prefix.match(/(?:(20\d\d)[年/.\-])?(\d{1,2})[月/.\-](\d{1,2})(?:日|号|(?=\d{1,2}:|[向在于,]|$))/)
  const clockAt=date?date.index+date[0].length:0
  const hm=prefix.slice(clockAt).match(/(?:上午|下午|晚上|凌晨|中午)?(\d{1,2}):(\d{2})(?::(\d{2}))?/)
  const clockOK=!!hm&&+hm[1]<24&&+hm[2]<60&&+(hm[3]||0)<60
  let stamp=0
  if(date){
   let year=+(date[1]||new Date().getFullYear()),month=+date[2],d=+date[3]
   if(!date[1]&&new Date(year,month-1,d)>offset(Date.now(),1))year--
   let hour=clockOK?+hm[1]:12
   if(clockOK&&/下午|晚上|中午/.test(hm[0])&&hour<12)hour+=12
   if(clockOK&&/凌晨|上午/.test(hm[0])&&hour===12)hour=0
   stamp=parseDate(year+'-'+month+'-'+d+' '+pad(hour)+':'+(clockOK?hm[2]:'00')+':'+(clockOK&&hm[3]||'00'))
  }
  const channel=/微信|财付通|零钱通/.test(body)?'微信':/支付宝|蚂蚁花呗/.test(body)?'支付宝':'银行卡'
  const tail=prefix.slice(hm?clockAt+hm.index+hm[0].length:clockAt)
  const named=body.match(/(?:交易对方|商户(?:名称|全称|简称)|对方户名|收款方|付款方)[:为]*([^,。;]{2,65}?)(?=支出|收入|消费[\d¥]|扣款|,|。|;|$)/)
  const directed=tail.match(/(?:^|[,。;])(?:通过|经由|向|在|给|由|从|于|自|收自|转给|转至|付给)(.+)$/)
  let source=named?.[1]||directed?.[1]||tail.match(/(?:支付宝|微信支付|财付通|银联)[：:\-].+$/)?.[0]||''
  source=source.replace(/[,。;]+$/,'').replace(/^(?:(?:支付宝|财付通|微信支付|微信|银联在线|银联|网联|云闪付)(?:外部商户|特约商户|快捷支付|扫码支付|支付|商户)?[-:*/·]*[向在给]?)+/,'')
   .replace(/^(?:外部商户|特约商户|商户名称|商户)[-:]*/,'').replace(/(?:快捷支付|扫码支付|刷卡|转账|人民币|支付)(?:交易)?$/,'')
  const name=/账户|尾号|^[\d*]+$|^.{0,8}银行$|^.{0,3}卡号|^短信|^元|^交易|[,。;]|【|】|(?:^|\D)\d{7,}/.test(source)?'':scanName(source)
  const nameAt=name?body.indexOf(source):-1
  const nameSpans=nameAt<0?[]:covered(nameAt,nameAt+source.length)
  const moneyAt=hit.index+label.length,money=covered(moneyAt,moneyAt+raw.length)
  const weak=list=>list.some(({box:b})=>b&&(b.p<88||b.min<48||b.disputed))
  const issues=[]
  if(!name||weak(nameSpans))issues.push('商户')
  // Check adjacent messages only. A balance may flag a possible bad decimal,
  // but it must never supply or replace a transaction amount.
  const card=prefix.match(/(?:账户|账号|尾号|卡号|借记卡|信用卡)[*为(:]*(\d{4})(?!\d)/)?.[1]
  const bank=prefix.match(/^[【\[]([^】\]]+)[】\]]/)?.[1]
  const rest=msg.match(/(?:可用)?余额[:为]*(?:人民币|¥)?([\d,]+\.\d{1,2})元/)
  const key=card&&bank?bank+card:''
  let mismatch=false
  if(key&&rest&&stamp&&clockOK&&charges.length===1){
   const remaining=cents(rest[1])
   if(prior?.key===key&&stamp>=prior.t&&stamp-prior.t<=86400000){
    mismatch=remaining-prior.remaining!==(kind==='out'?-amt:amt)
   }
   previous={key,t:stamp,remaining}
  }
  if(mismatch||weak(money)||charges.length!==1||/-/.test(raw)&&kind!=='out'||/\+/.test(raw)&&kind==='out')issues.push('金额')
  if(!stamp||weak(covered(date.index,clockAt)))issues.push('日期')
  if(hm&&(!clockOK||weak(covered(clockAt+hm.index,clockAt+hm.index+hm[0].length))))issues.push('时间')
  let t=stamp||+dateOf(today())
  if(!stamp&&clockOK){const d=new Date(t);d.setHours(+hm[1],+hm[2],+(hm[3]||0),0);t=+d}
  const amountRow=money[0]?.row,first=nameSpans[0]?.row,last=nameSpans[nameSpans.length-1]?.row
  const item=candidate({n:name,amt:charges.length===1?amt:0,kind,t,timeUnknown:!clockOK,channel,
   method:'银行卡',src:'截图',note:'',uncertain:!!issues.length,line:amountRow?.index})
  if(issues.length)item.problem='核对'+issues.join('、')
  item.scan={key:doc.key,bank:true,mismatch,amountY:amountRow?.y||0,merchantY:first?Math.round((first.y+last.y)/2):0,issues,hasClock:clockOK}
  bills.push(item)
 }
 return bills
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
 return {row,amt,positive:v.includes('+'),score,explicit:!!explicit,weak:!!row.joined||!!box&&(box.p<82||box.min<36||box.disputed)||/^[yY]/.test(v)}
}
function receiptTime(rows,from,to,width){
 let clockText='',dateText='',weak=false
 for(let k=from;k<to;k++){
  const row=rows[k],s=row.s
  const d=s.match(scanDate)
  const hasTime=scanTime.test(s)&&!(row.y<.085*(width||0)&&row.index===0)
  if(d||hasTime)weak||=row.boxes?.some(b=>b&&(b.p<85||b.min<44||b.disputed))||false
  if(d){if(dateText&&dateText!==d[0])weak=true;dateText=d[0]}
  if(hasTime){if(clockText&&clockText!==s)weak=true;clockText=s}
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
 const relative=rows.slice(from,to).some(r=>/^(今天|昨天|前天)/.test(r.s))
 return {t:t||+dateOf(today()),missingDate:missing||!t,hasClock:!!t&&dateText.includes(':'),relative,weak}
}
function cardName(rows,start,anchor,limit,money,income){
 let header=null
 const method=/^(?:使用|通过|已从|从).{1,30}(?:支付|付款|扣款|扣费)/.test(rows[anchor].s)
 const labels=new Map()
 const pick=(i,value)=>{
  const row=rows[i],next=i+1<limit?rows[i+1]:null
  let name=scanName(value),fields=[row]
  if(!name)return null
  // Recover a wrapped company or branch without joining unrelated labels.
  if(next&&next.y-row.y<Math.max(row.h,next.h)*2.1&&!scanLabel.test(next.s)&&
     !scanDetail.test(next.s)&&!scanExcluded.test(next.s)&&!scanFailed.test(next.s)&&
     /(?:有限公司|有限责任公司|门市部|分公司|[)）]|分店)$/.test(next.s)&&
     !/公司$|店$|[)）]$/.test(name)&&(/[(（][^）)]*$/.test(name)||!/[)）]$/.test(next.s)||/^[（(]/.test(next.s))){
   const full=scanName(name+next.s)
   if(full){name=full;fields.push(next)}
  }
  const weak=fields.some(r=>r.boxes.some(b=>b&&(b.p<88||b.min<50||b.disputed)))
  return {name,row,weak}
 }
 for(let k=method?Math.max(start,anchor-1):start;k<limit;k++){
  let row=rows[k],s=row.s,m=s.match(scanLabel)
  if(m&&scanDirection(s,income)&&!(k>start&&splitCaption.test(rows[k-1].s))){
   const i=m[1]?k:k+1
   if(i>=limit)continue
   const field=pick(i,m[1]||rows[i].s)
   if(field&&!/^(?:单号|编号|信息$|服务$)/.test(field.name))labels.set(field.name,field)
  }
 }
 const order=method?[anchor-1]:money===anchor-1?[money-1,money-2]:money>anchor+1?[money-1,anchor+1,anchor-1,money+1,anchor-2,anchor-3]:[anchor-1,anchor-2,anchor-3,anchor-4,money+1,money-1,money-2,anchor+1]
 for(const i of order){
  if(i<start||i>=limit)continue
  const row=rows[i]
  if(row.logoOnly||scanDetail.test(row.s)||scanLabel.test(row.s)||scanExcluded.test(row.s)||scanOther.test(row.s)||
     scanPaid.test(row.s)||i>start&&splitCaption.test(rows[i-1].s))continue
  let found=pick(i,row.s)
  if(!found)continue
  if(!labels.has(found.name)&&i>start&&!scanLabel.test(rows[i-1].s)){
   const wrapped=pick(i-1,rows[i-1].s)
   if(wrapped?.name.endsWith(found.name)&&wrapped.name.length>found.name.length)found=wrapped
  }
  header=found;break
 }
 const label=labels.values().next().value,found=label||header
 if(!found)return {name:'',weak:true}
 let weak=found.weak
 if(label&&header&&label.row!==header.row){
  if(label.name===header.name)weak=false
  else if(!header.name.endsWith(label.name)&&!label.name.endsWith(header.name))weak=true
 }
 return {...found,weak:weak||labels.size>1,choices:[...new Set([...labels.keys(),header?.name].filter(Boolean))]}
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
 // A single detail card shows the debit above the status, with its payment time below.
 const detail=anchors.length===1&&anchors[0]>0&&/账单详情|交易详情/.test(text)&&
  /(?:交易|支付|付款)时间/.test(text)&&!!receiptAmount(rows[anchors[0]-1],doc.width)&&
  /^(?:交易成功|支付成功|付款成功)$/.test(rows[anchors[0]].s)
 const feed=!detail&&anchors.length>0&&(/(?:使用|通过|已从).{1,30}(?:支付|付款|扣款|扣费)|账单详情|查看订单|扣费服务/.test(text)||anchors.length>1)
 if(!detail&&!feed&&(!anchors.length||rows.filter(r=>/[+\-]\s*[\d¥]/.test(r.s)).length>1))return null
 const results=[]
 for(let j=0;j<anchors.length;j++){
  const a=anchors[j],next=anchors[j+1]??rows.length,prev=anchors[j-1]??-1
  let start=prev+1,end=next
  for(let k=a-1;k>prev;k--){
   let s=rows[k].s
   if(scanTime.test(s)||scanDate.test(s)){start=k;break}
   if(detail&&k===a-1)continue
   if(/服务使用通知|查看服务使用详情|我的微信支付分/.test(s)||scanDetail.test(s)||receiptAmount(rows[k],doc.width)){start=k+1;break}
  }
  for(let k=a+1;k<next;k++){
   const s=rows[k].s
    if(/查看订单详情|查看交易详情|查看详情|我的账单|服务使用通知/.test(s)){end=k;break}
   if((feed||j+1<anchors.length)&&(scanTime.test(s)||scanDate.test(s))){end=k;break}
  }
  let picks=[]
  if(detail)picks.push({...receiptAmount(rows[a-1],doc.width),i:a-1})
  for(let k=a;k<end;k++){
   const r=rows[k]
   if(detail&&/^(?:账单管理|交易管理)/.test(r.s)){end=k;break}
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
  const best=picks[0]
  const time=receiptTime(rows,start,feed?a+1:end,doc.width)
  const kind=/退款|退回/.test(rows[a].s)?'refund':best.positive||/收款成功|已收款|已到账/.test(rows[a].s)?'in':'out'
  const merchant=cardName(rows,start,a,end,best.i,kind==='in')
  const conflict=picks.some(p=>!best.explicit&&p.amt!==best.amt)
  const unresolved=conflict&&picks.some(p=>p.amt!==best.amt&&best.score-p.score<1)
  const issues=[]
  if(!merchant.name||merchant.weak)issues.push('商户')
  if(best.weak||conflict)issues.push('金额')
  if(time.missingDate)issues.push('日期')
  if(time.weak)issues.push('时间')
  if(!channel)issues.push('渠道')
  const skip=rows.slice(a,end).some(r=>scanFailed.test(r.s))
  let item=candidate({n:merchant.name,amt:unresolved?0:best.amt,kind,t:time.t,channel,method:fundingMethod(rows.slice(detail?start:a,end).map(r=>r.s)),src:'截图',note:'',uncertain:!!issues.length,skip,line:best.row.index})
  if(!skip&&issues.length)item.problem='核对'+issues.join('、')
  item.scan={key:doc.key,amountY:best.row.y,merchantY:merchant.row?.y||0,issues,hasClock:time.hasClock,relative:time.relative,choices:merchant.choices}
  results.push(item)
 }
 return results.length?results:null
}
function ocrRows(doc){
 const rows=scanLines(doc)
 const messages=bankMessages(doc,rows)
 if(messages!==null)return messages
 const cards=receiptRows(doc,receiptFragments(rows))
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

