let syncing=false,booted=false
function route(s){
 if(!s||s==='home')return
 if(s.startsWith('edit:')){let r=findRow(s.slice(5));if(r)noMerchant(r)?detail(r.id):edit(r)}
 else if(['capture','add','subs'].includes(s))action(s,'')
}
function refresh(){
 if(!booted)return
 try{
  const oldDetail=activeSheet==='detail'&&findRow(detailId)
  load()
  if(drawer)return
  if(!activeSheet)draw()
  else if(activeSheet==='dailyPig'&&$('.pig-desk')?.dataset.date!==today())dailyPig()
  else if(activeSheet==='fortune'&&$('.fortune-scene')?.dataset.day!==today())fortune()
  else if(activeSheet==='dayReceipt')dayReceipt(focusDay)
  else if(activeSheet==='capture')refreshCapture()
  else if(activeSheet==='permit')refreshPermit()
  else if(activeSheet==='recognitionLog')refreshLog()
  else if(activeSheet==='account')refreshAccount()
  else if(activeSheet==='unassigned'||activeSheet==='cardReview')assignmentList(activeSheet==='cardReview')
  else if(activeSheet==='assignAccount')form('funding')?.onchange?.()
  else if(oldDetail){
   const current=findRow(detailId)
   if(!current)return closePanel()
   if(current.n===oldDetail.n&&current.account===oldDetail.account&&current.updated===oldDetail.updated)return
   const back=$('.panel-top button',layer),scroll=$('.card-scroll',layer).scrollTop
   detail(detailId)
   if(back?.dataset.a==='dayReceipt'||back?.dataset.a==='showShop')$('.panel-top button',layer).replaceWith(back)
   $('.card-scroll',layer).scrollTop=scroll
  }else if(activeSheet==='feedback'){
   const f=val('feedback'),s=val('seconds')
   feedbackPanel();form('feedback').value=f;form('seconds').value=s;syncPickers()
  }else if(activeSheet==='review')search('review')
  else if(activeSheet==='backup')backup()
 }catch{}
}
function jump(i){
 if(i!==tab){if(i===1){selected=today();viewYear=false}tab=i;draw(true);let el=$('.rail .on svg',bar);if(motionEnabled())el?.animate([{transform:'scale(.8)'},{transform:'scale(1.12)'},{transform:'none'}],{duration:350})}
 else scrollPage(0)
}
function ask(title,text,cb,yes='确定'){
 let old=activeSheet;modalContext={cb,old}
 panel('ask',title,hint(text,true),cap('close','取消','','soft')+cap('yes',yes))
}
function action(a,v,b){
 switch(a){
 case 'close':if(activeSheet==='scanDates')preview();else if(activeSheet==='edit'&&editing?.planId&&!editing.id)subs();else if(activeSheet==='edit'&&editIndex>=0)preview();else closePanel();break
 case 'pickOption':openPicker(v);break
 case 'logoDrawer':logoDrawer(b);break
 case 'yes':modalContext.cb();break
 case 'tab':jump(+v);break
 case 'expressStep':case 'jadeStep':case 'silkStep':stepTicket(+v);break
 case 'latest':{const stack=fanData();chooseTicket(stack.latest,1,stack);break}
 case 'almanac':almanac(v);break
 case 'seasonDate':closePanel();selected=v;viewYear=false;tab=1;draw(true);break
 case 'fortune':fortune();break
 case 'drawLot':drawLot();break
 case 'fortuneBook':fortuneBook();break
 case 'pastDraw':fortune(v);break
 case 'checkAccess':recheckAccess();break
 case 'dismissUpgrade':ackUpdate();draw();break
 case 'jadeDate':selected=v;viewYear=false;tab=1;draw(true);break
 case 'searchIncome':{search();form('from').value=v+'-01';form('until').value=day(new Date(+v.slice(0,4),+v.slice(5),0));form('fk').value='in';document.getElementById('filter-box').hidden=false;results();syncPickers();break}
 case 'expand':scrollPage(page.scrollTop>130?0:$('.summary',page).offsetTop-25);break
 case 'pet':playPet(b);break
 case 'marketCat':greetCat(b);break
 case 'scrub':{const stack=fanData(),r=stack.combined.find(x=>day(x.t)===v);if(r)chooseTicket(r,r.t<stack.r.t?-1:1,stack);else{selected=v;tab=1;draw(true)}break}
 case 'toCalendar':selected=calendarAnchor(v);viewYear=false;tab=1;draw(true);break
 case 'date':selected=v;draw();break
 case 'year':viewYear=!viewYear;draw(true);break
 case 'prev':case 'next':{let d=dateOf(selected);d.setDate(1);d.setMonth(d.getMonth()+(a==='prev'?-1:1)*(viewYear?12:1));selected=calendarAnchor(month(d));draw(true);break}
 case 'period':{let d=dateOf(pivot);d.setDate(1);d.setMonth(d.getMonth()+Number(v)*(range==='month'?1:12));pivot=day(d);draw(true);break}
 case 'range':range=range==='year'?'month':'year';draw();break
 case 'chartDay':selected=range==='year'?pivot.slice(0,4)+'-'+pad(v)+'-01':pivot.slice(0,7)+'-'+pad(v);tab=1;viewYear=false;draw(true);break
 case 'categoryReport':search('',v);form('from').value=range==='year'?pivot.slice(0,4)+'-01-01':pivot.slice(0,7)+'-01';form('until').value=range==='year'?pivot.slice(0,4)+'-12-31':day(new Date(dateOf(pivot).getFullYear(),dateOf(pivot).getMonth()+1,0));results();break
 case 'search':search();break
 case 'searchMonth':search(viewYear?'year':'month');break
 case 'review':search('review');break
 case 'filter':$('#filter-box').hidden=!$('#filter-box').hidden;break
 case 'add':panel('add','收进票夹','<div class="rows">'+row('edit','notebook-pen','手动记账')+row('ocr','scan-text','截图识别','支持多选、长截图')+row('files','file-spreadsheet','导入官方账单','CSV · XLSX')+row('planTemplates','calendar-clock','添加周期账单','话费 · 房租 · 订阅')+row('aiEntry','sparkles','一句话记账')+'</div>'+repeatShortcuts(),'',false,cap('dayReceipt','今日小票','','text'));break
 case 'dayReceipt':dayReceipt(v||today());break
 case 'dayBill':openDayBill(v);break
 case 'addDate':case 'dayAdd':edit({t:v===today()?Date.now():+dateOf(v)});if(a==='dayAdd')dayReturnButton(v);break
 case 'move':edit({kind:'move',account:cfg.accounts[0]?.n});break
 case 'detail':detail(v);break
 case 'edit':edit(findRow(v)||{});break
 case 'delete':ask('移除账单','这笔账的收支和账户余额会一起回退。',()=>removeRows([findRow(v)]),'删除');break
 case 'restoreRows':if(commit(recover)){closePanel();toast('已恢复')}break
 case 'refund':{let r=findRow(v);edit({...r,id:'',t:Date.now(),kind:'refund',ref:'',src:'手记',parent:v,amt:Math.max(0,r.amt-sum(data.filter(x=>x.parent===v),x=>x.amt))});break}
 case 'kind':formKind=v;form('channel').onchange?.();formCat=autoCat(val('n'),v);formSub='';$('#kinds').innerHTML=seg('kind',kinds,v);$('#categories').innerHTML=catGrid();$('#dest').hidden=v!=='move';break
 case 'pickCat':formCat=v;formSub='';$('#categories').innerHTML=catGrid();break
 case 'pickSub':formSub=formSub===v?'':v;$('#categories').innerHTML=catGrid();break
 case 'clearAmount':form('amt').value='';form('amt').focus();break
 case 'scanChoice':{
  if(!formCat||formCat==='未分类'||formCat===autoCat(val('n'),formKind)){formCat=autoCat(v,formKind);formSub='';$('#categories').innerHTML=catGrid()}
  form('n').value=v;break
 }
 case 'saveBill':saveBill();break
 case 'chooseLogo':chosenLogo=v;b.closest('details').outerHTML=logoPicker();break
 case 'hide':setCfg({hide:!cfg.hide});break
 case 'unassigned':case 'cardReview':assignmentList(a==='cardReview');break
 case 'assignAccount':assignAccount(v);break
 case 'confirmAccount':confirmAccount();break
 case 'returnAccount':returnAccount();break
 case 'account':account(v);break
 case 'saveAccount':saveAccount(+v);break
 case 'removeAccount':{let a=cfg.accounts[+v];if(data.some(r=>r.account===a.n||r.to===a.n)||cfg.subs.some(s=>s.account===a.n))return toast('账户仍有关联账单，暂时无法移除');if(cfg.accounts.length<2)return toast('至少保留一个账户');if(setCfg({accounts:cfg.accounts.filter(x=>x.n!==a.n),wxAccount:channelAccount('微信')===a?'':cfg.wxAccount,aliAccount:channelAccount('支付宝')===a?'':cfg.aliAccount}))closePanel();break}
 case 'budget':budget();break
 case 'saveBudget':{let limits={};cats().forEach((k,i)=>{let n=cents(val('b'+i));if(n>0)limits[k]=n});if(setCfg({limits,budget:Math.max(0,cents(val('budget'))),alerts:on('alerts'),carry:on('carry')}))closePanel();break}
 case 'planTemplates':planTemplates(b);break
 case 'preset':subscription('',null,v);break
 case 'linkPlan':linkPlan(b);break
 case 'detachPlan':detachPlan(v);break
 case 'logPlan':logPlan(v);break
 case 'subscription':subscription(v);break
 case 'makeSub':subscription('',findRow(v));break
 case 'subs':subs();break
 case 'saveSub':saveSub();break
 case 'removeSub':ask('删除周期账单','已入账的实际消费会保留。',()=>{setCfg({subs:cfg.subs.filter(x=>x.id!==v)});subs()},'删除');break
 default:if(!pigAction(a,v,b)&&!merchantAction(a,v)&&!importAction(a,v,b))settingAction(a,v,b)
 }
}
function tap(e){
 const b=e.target.closest('[data-a]')
 if(!b||e.detail&&Date.now()<suppress)return
 activateButton(b)
}
function activateButton(b){
 if(native&&(cfg.haptic||cfg.sound)&&b.dataset.a!=='close')bridge('tap',{level:cfg.haptic,sound:cfg.sound})
 try{action(b.dataset.a,b.dataset.v||'',b)}catch(err){toast(err.message||'操作失败')}
}
document.addEventListener('click',tap)
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!e.defaultPrevented&&activeSheet)window.back()})
document.addEventListener('change',e=>{let el=e.target;if(el.dataset.save){setCfg({[el.name]:el.type==='checkbox'?el.checked:el.value});if(el.name==='private')theme()}})
window.back=()=>{if(closeDrawer())return;
 if(activeSheet==='assignAccount'){returnAccount();return}
 if(activeSheet==='accountMap'){leaveAccountMap();return}
 const toDay=$('.panel-top [data-a=dayReceipt][data-v]:not([data-v=""])',layer)
 if(toDay){dayReceipt(toDay.dataset.v);return}
 if(activeSheet){if(activeSheet==='scanDates'){preview();return}if(activeSheet==='subscription'||activeSheet==='edit'&&editing?.planId&&!editing.id){subs();return}if(activeSheet==='detail'&&$('.panel-top [data-a=showShop]',layer)){showShop();return}if(activeSheet==='shopDetail'){merchantAction('shopReturn');return}if(activeSheet==='pigBook'||activeSheet==='seePigGuest'){dailyPig();return}if(activeSheet==='readEnding'){action(document.querySelector('#layer .panel-top [data-a=returnEnding]')?'returnEnding':'dailyPig');return}if(activeSheet==='viewPig'){pigBook();return}if(activeSheet==='pigTickets'){backToPig();return}if(activeSheet==='missing'){capture();return}if(activeSheet==='fortuneBook'){fortune();return}if(activeSheet==='pastDraw'){fortuneBook();return}if(activeSheet==='ai'){ai();return}if(activeSheet==='edit'&&editIndex>=0){preview();return}if(activeSheet==='clearLog'){recognitionLog();return}if(activeSheet==='recognitionLog'){returnFromLog();return}if(activeSheet==='permit'||activeSheet==='feedback'||activeSheet==='power'||activeSheet==='bankAlerts'||activeSheet==='windowOcr'||activeSheet==='sampleOcr'){capture();return}if(['appearance','security','widget','privacy','about','providers'].includes(activeSheet)){settings();return}closePanel()}else if(tab!==0)jump(0);else if(native)bridge('exit')}
window.receive=(event,d)=>{
 try{
 if(event==='start')working(d.title)
 else if(event==='davFiles')panel('davFiles','远程备份',d.files.length?d.files.map(n=>row('remoteFile','archive',n,'',n)).join(''):empty('cloud','没有找到备份'))
 else if(event==='refresh')refresh()
 else if(event==='access')updateAccess(d)
 else if(event==='pigGuest')guestArrived(d)
 else if(event==='route')route(d.route)
 else if(event==='error'){if(activeSheet==='working')closePanel();toast(d.message||'操作未完成')}
 else if(event==='done'){closePanel();toast(d.message||'已完成')}
 else if(event==='imported'){readImport(d)}
 else if(event==='sampleOcr'&&activeSheet==='working'){
  const result=d.lines?ocrRows(d):[],r=result[0],ok=result.length===1&&r.n==='青禾咖啡'&&r.amt===680
  panel('sampleOcr','识别自检',hint(ok&&d.matched&&d.linked&&d.background?'本机识别自检通过':'部分识别环节未通过',true)+'<dl>'+kv('样张','青禾咖啡 · ¥6.80')+kv('本次模式',d.proof?'双模型复核':d.lines?'轻量识别':'未启动')+kv('截图识别',r?r.n+' · '+cash(r.amt,false):'未识别')+kv('窗口商户匹配',d.matched?'通过':'未匹配')+kv('分次读取与通知匹配',d.linked?'通过':'未匹配')+kv('后台扣费与银行短信',d.background?'通过':'未匹配')+kv('自检用时',d.elapsed?d.elapsed+' 毫秒':'')+'</dl>'+hint('本机模拟了后台扣费、银行短信、支付页分次加载和图片识别。实际可读内容由系统与支付应用决定。'),cap('capture','返回自动记账'),false,'','capture')
 }
 else if(event==='scanEvidence'){showEvidence(d)}
 else if(event==='media'){setCfg({[d.path]:d.value,...(d.path==='wall'?{wallColor:d.color}:{})});appearance()}
 else if(event==='backups'){panel('restore','恢复备份',hint('备份中包含 '+d.count+' 笔记录，保存于 '+day(d.time)+'。恢复会替换当前账本和偏好设置，原有设备密码保持不变。',true),cap('close','取消','','soft')+cap('restoreConfirm','确认恢复'))}
 else if(event==='dir'){load();automation()}
 else if(event==='progress'){let x=$('#progress');if(x)x.textContent=d.text}
 else if(event==='models')modelsArrived(d)
 else if(event==='ai'){aiAnswer(d)}
 else if(event==='sync'){syncEvent(d)}
 else if(event==='security'){load();security()}
 else if(event==='mask')maskProvider(true)
 }catch(e){toast(e.message)}
}
function working(title){panel('working',title,'<div class="barloader"><i></i></div><div class="hint" id="progress">正在处理…</div>')}
function boot(){
 try{
  load();booted=true;bindPageMotion();draw()
  if(native){let r=bridge('ready');route(r.route)}
 }catch(e){
  page.innerHTML='<div class="plain" style="padding-top:100px"><h2>票夹</h2><p>暂时无法打开账本，请重新加载。</p><button class="solid" id="retry">重新加载</button></div>'
  $('#retry').onclick=()=>location.reload()
 }
}
boot()



