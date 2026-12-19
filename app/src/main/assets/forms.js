function panel(id,title,html,foot='',tall=false,right='',back=''){
 const same=activeSheet===id
 resetPageMotion()
 closeDrawer(false)
 if(activeSheet==='ai'&&id!=='ai'){maskProvider(true);providerRequest='';if(native)bridge('shield',{visible:false})}activeSheet=id
 layer.innerHTML='<div class="scrim" '+act('close')+'></div><section class="panel '+(tall?'tall':'')+'" role="dialog" aria-modal="true" aria-label="'+h(title)+'"><div class="panel-top">'+btn(back||'close',back?'chevron-left':'x',back?'返回':'关闭','','round')+'<h2>'+h(title)+'</h2>'+(right||'<div style="width:35px"></div>')+'</div><div class="card-scroll">'+html+'</div>'+(foot?'<div class="foot">'+foot+'</div>':'')+'</section>'
 syncPickers()
 if(same)for(const el of layer.children)el.classList.add('steady')
 bindPanelDrag($('.panel',layer))
}
function closePanel(){if(closeDrawer()||guardPayee()||returnToDayAfterPayee())return;if(activeSheet==='reconcile'){leaveMatches();return}if(['preview','scanDates','fillMerchant','matchMerchant'].includes(activeSheet)||activeSheet==='edit'&&editIndex>=0){clearScans()}if(activeSheet==='ai'){maskProvider(true);providerRequest='';if(native)bridge('shield',{visible:false})}if(activeSheet==='sync'&&native)bridge('syncStop');activeSheet='';layer.innerHTML='';pendingAction='';editing=null;draftKey='';draw()}
const field=(name,title,value='',type='text',placeholder='',attrs='')=>'<label class="field">'+(title?'<span>'+h(title)+'</span>':'')+'<input type="'+type+'" name="'+name+'" value="'+h(value??'')+'" placeholder="'+h(placeholder)+'" autocomplete="off" '+attrs+'></label>'
const num=(name,title,n,ph='0.00')=>field(name,title,n==null||n===''?'':(n/100).toFixed(2),'text',ph,'inputmode="decimal" maxlength="14"')
const pick=(name,title,opts,value)=>'<div class="field pick-field"><span>'+h(title)+'</span><select hidden tabindex="-1" aria-hidden="true" name="'+h(name)+'">'+(Array.isArray(opts)?opts.map(k=>[k,k]):Object.entries(opts)).map(([k,v])=>'<option value="'+h(k)+'" '+(String(k)===String(value)?'selected':'')+'>'+h(v)+'</option>').join('')+'</select><button type="button" class="picker" aria-haspopup="dialog" aria-expanded="false" '+act('pickOption',name)+'><b></b>'+icon('chevron-down',17)+'</button></div>'
const toggle=(k,title,on,sub='',save=false)=>'<label class="switch"><span>'+h(title)+(sub?'<small>'+h(sub)+'</small>':'')+'</span><input type="checkbox" name="'+h(k)+'" '+(on?'checked':'')+(save?' data-save="1"':'')+'></label>'
const seg=(a,map,v)=>'<div class="seg">'+Object.entries(map).map(([k,n])=>cap(a,n,k,String(k)===String(v)?'on':'')).join('')+'</div>'
const section=t=>'<div class="section-label">'+h(t)+'</div>'
const hint=(t,strong=false)=>'<div class="hint '+(strong?'important':'')+'">'+h(t)+'</div>'
const form=k=>$('[name="'+k+'"]',layer),val=k=>form(k)?.value?.trim()||'',on=k=>!!form(k)?.checked
const pair=(a,b)=>'<div class="pair">'+a+b+'</div>'
const kv=(k,v)=>v!==undefined&&v!==null&&v!==''?'<div class="kv"><dt>'+h(k)+'</dt><dd>'+h(v)+'</dd></div>':''
let recover=[],draftKey='',chosenLogo='',formCat='',formSub='',formKind='out',editIndex=-1,originalId='',detailId='',editingSub=null
const findRow=id=>data.find(r=>r.id===id)
function detail(id){
 let r=findRow(id);if(!r)return toast('这笔账已变更')
 detailId=id
 panel('detail',r.state==='review'?'待确认':noMerchant(r)?'补充商户':'账单详情','<div class="receipt-detail">'+logo(r,60)+'<div class="stamp">'+(r.state==='review'?'待核对':r.kind==='refund'?'已退':'已记')+'</div><h2>'+h(noMerchant(r)?'商户待补充':r.n)+'</h2>'+amount(r.amt,['refund','in'].includes(r.kind)?'+':'')+'<small>'+h(kinds[r.kind])+(r.orig&&!cfg.hide?' · '+h(r.currency)+' '+h(r.orig):'')+'</small><dl>'+kv('时间',day(r.t)+' '+billTime(r))+kv('分类',[r.cat,r.subcat].filter(Boolean).join(' / '))+kv('渠道',r.channel)+kv('账户',r.account)+kv('转入',r.to)+kv('来源',r.bankNotice?'银行短信通知':r.backgroundDebit?'后台扣款通知':r.src)+kv('对应账期',r.planDue)+kv('备注',r.note)+kv('标签',r.tags)+kv('交易号',r.ref)+kv('原消费',findRow(r.parent)?.n)+kv('提示',r.reason)+'</dl></div>'+(noMerchant(r)&&r.kind==='out'?merchantOutcome(r.id):'')+stampRow(r)+(r.kind==='out'&&r.state!=='review'&&merchantName(r)?row('shopForBill','store','这家店的小票','全部账期',r.id):'')+(['通知','页面'].includes(r.src)&&r.kind==='out'?row('recognitionLog','history','商户识别日志','本笔',r.id):'')+(noMerchant(r)?'<div class="rows">'+row('quickMerchant','store','快速补商户','选择或填写',r.id)+row('fillPhoto','scan-text','从截图补商户','只更新这笔',r.id)+(r.kind==='out'&&status.api>=34&&(!status.windowOcr||!status.windowEarly)?row('windowOcr','scan-eye','提前识别支付成功页','去开启'):'')+'</div>':'')+(status.ai?row('classify','sparkles','AI 分类建议','',r.id):'')+(r.kind==='out'&&r.state!=='review'?row('refund','undo-2','记录退款','',id)+(r.planId?row('detachPlan','link-2','解除周期账单关联','',id):row('makeSub','repeat-2','设为周期账单','',id)):''),cap('delete','删除',id,'danger')+cap('edit',r.state==='review'?'核对并入账':noMerchant(r)?'手动填写':'编辑',id))
}
function removeRows(arr){
 recover=arr.map(r=>({...r}));if(!commit(arr.map(r=>({...r,deleted:true}))))return
 closePanel();toast('已移除 '+arr.length+' 笔账单','restoreRows','撤销','',6000)
}
function logoPicker(){
 const label=logos.find(l=>l[0]===chosenLogo)?.[2]||'自动匹配'
 return '<button type="button" class="logo-pick" id="logo-pick" aria-haspopup="dialog" '+act('logoDrawer')+'><span>应用图标</span>'+(chosenLogo?logo({logo:chosenLogo},30):'')+'<b>'+h(label)+'</b>'+icon('chevron-down',17)+'</button>'
}
function catGrid(){
 if(formKind==='move')return ''
 let options=[...new Set([...cats(formKind),'未分类',formCat])].filter(Boolean)
 return '<div class="category-grid">'+options.map(c=>{let [ic,color]=getCat(c);return '<button '+act('pickCat',c)+' class="'+(formCat===c?'on':'')+'"><i style="--cc:'+color+'">'+icon(ic,20)+'</i><span>'+h(c)+'</span></button>'}).join('')+'</div><div class="chips">'+(getCat(formCat)[2]||'').split(',').filter(Boolean).map(k=>cap('pickSub',k,k,formSub===k?'on':'')).join('')+'</div>'
}
function edit(r={},idx=-1){
 editing={...r};editIndex=idx;formKind=r.kind||'out';formCat=r.cat||'';formSub=r.subcat||'';chosenLogo=logoId(r.logo)||''
 let time=r.t||Date.now(),dateMissing=r.scan?.issues?.includes('日期'),timeMissing=r.timeUnknown||r.scan&&!r.scan.hasClock
 panel('edit',idx>=0?'核对导入':r.id?'编辑账单':r.planId?'登记实付':'记一笔',(r.scan?.key&&native?'<div class="scan-evidence" id="scanEvidence"></div>':'')+(r.planId&&!r.id?'<div class="link-due">'+hint(r.planDue+' · '+r.n)+cap('linkPlan','关联已有支出','','text')+'</div>':'<div id="kinds">'+seg('kind',kinds,formKind)+'</div>')+'<div class="money-field"><span>¥</span><input autocomplete="off" name="amt" inputmode="decimal" placeholder="0.00" maxlength="14" value="'+(r.amt?(r.amt/100).toFixed(2):'')+'">'+btn('clearAmount','x','清空金额')+'</div>'+currencyFields(r)+field('n','',noMerchant(r)||r.n==='未识别商户'?'':r.n,'text',noMerchant(r)?'补充商户名称':'商户或名称','maxlength="80"')+'<div id="categories">'+catGrid()+'</div>'+pair(field('date',dateMissing?'日期 · 待补':'日期',dateMissing?'':day(time),'date'),field('time',timeMissing?'时间 · 可选':'时间',timeMissing?'':clock(time),'time'))+pair(pick('account','账户',['未知账户',...cfg.accounts.map(a=>a.n)],r.account||'未知账户'),pick('channel','支付渠道',['','微信','支付宝','银行卡','现金','其他'],r.channel||''))+'<div id="dest" '+(formKind==='move'?'':'hidden')+'>'+pick('to','转入账户',cfg.accounts.map(a=>a.n),r.to||cfg.accounts.find(a=>a.n!==r.account)?.n)+'</div>'+field('note','备注',r.note,'text','可选')+field('tags','标签',r.tags,'text','工作，订阅')+logoPicker()+toggle('remember','以后这样记',false,'后续商户名包含这段文字时，自动使用此分类'),cap('saveBill',idx>=0?'保存修改':r.state==='review'?'确认入账':'保存'),true)
 bindCurrency()
 if(noMerchant(r))form('n').closest('.field').insertAdjacentHTML('afterend',row('quickMerchant','store','快速补商户','选择或填写',r.id)+row('fillPhoto','scan-text','从截图补商户','只更新这笔',r.id))
 if(idx>=0&&r.scan?.key&&native)requestEvidence(r.scan)
 if(idx>=0&&r.scan){
  if(r.scan.mismatch)$('#kinds').insertAdjacentHTML('beforebegin',hint('相邻短信的余额变化和这笔金额不一致，请对照原图核实。',true))
  const names=r.scan.choices||[]
  if(names.length>1){
   form('n').closest('.field').insertAdjacentHTML('afterend','<div class="inline merchant-alts">'+names.map(n=>cap('scanChoice',n,n,'pill')).join('')+'</div>')
  }
 }
 if(!r.amt&&idx<0){const input=form('amt');setTimeout(()=>{if(input.isConnected)input.focus()},motionEnabled()?150:0)}
 form('n').addEventListener('blur',()=>{if(!formCat||formCat==='未分类'){formCat=autoCat(val('n'),formKind);$('#categories').innerHTML=catGrid()}})
}
function saveBill(){
 let n=val('n'),amt=cents(val('amt')),timeUnknown=!val('time')&&!!(editing.timeUnknown||editing.scan&&!editing.scan.hasClock)
 let t=Date.parse(val('date')+'T'+(timeUnknown?'12:00':val('time'))+':00')
 if((noMerchant(editing)||editing.scan)&&!n)return toast('请填写商户名称')
 if(!/^\d{1,11}(\.\d{1,2})?$/.test(val('amt'))||amt<=0)return toast('请填写正确的金额，最多两位小数')
 if(!val('date')||!Number.isFinite(t)||t<=0)return toast(val('date')?'请选择时间':'请补充交易日期')
 if(formKind==='move'&&(val('account')==='未知账户'||!val('to')||val('account')===val('to')))return toast('请选择不同的转出和转入账户')
 if(val('currency')!=='CNY'&&val('orig')&&!/^\d+(\.\d{1,4})?$/.test(val('orig')))return toast('请核对原币金额')
 let cat=formKind==='move'?'互转':formCat||autoCat(n,formKind),r={...editing,id:editing.id||uid(),n:n||cat,amt,t,timeUnknown,kind:formKind,cat,subcat:formSub,channel:val('channel'),account:val('account'),to:formKind==='move'?val('to'):'',note:val('note'),tags:val('tags'),...chosenCurrency(),logo:chosenLogo,src:editing.src||'手记',manual:true,state:'posted',reason:''}
 if(formKind!=='out'){delete r.planId;delete r.planDue}
 if(!editing.id&&r.planId){load();if(isSettled(r.planId,r.planDue))return toast('这期已入账或已变更，请查看周期账单')}
 if(r.parent&&r.kind==='refund'){
 let parent=findRow(r.parent),used=sum(data.filter(a=>a.parent===r.parent&&a.id!==r.id),a=>a.amt)
 if(parent&&used+amt>parent.amt)return toast('退款累计超过原消费金额')
 }
 if(editIndex>=0){incoming[editIndex]={...r,checked:true,problem:'',skip:false,uncertain:false,scan:r.scan?{...r.scan,mismatch:false,issues:[],hasClock:!timeUnknown}:undefined,remember:on('remember')};if(!applyScreenshots()){checkIncoming();preview()}return}
 let remember=on('remember')&&!!n&&!['微信支付','支付宝支付','微信收款','支付宝收款','个人收款码','微信转账','支付宝转账','__proto__'].includes(n)
 if(remember)cfg.rules[n]={cat,kind:r.kind,match:'contains'}
 if(!commit([r],remember))return
 const returnDay=$('.panel-top [data-a=dayReceipt]',layer)&&day(r.t)<=today()
 if(returnDay){
  editing=null
  dayReceipt(day(r.t))
 }else{
  currentId=r.id;selected=day(r.t);closePanel();page.scrollTop=0
 }
 if(!returnDay&&motionEnabled()&&tab===0){
  if(cfg.skin==='jade')jadeTurn(1)
  if(cfg.skin==='silk')silkTurn(1)
  if(cfg.skin==='express'||cfg.skin==='sketch')expressTurn(1)
  $('.front')?.animate([{transform:'translateY(-45px) rotate(-8deg) scale(.85)',opacity:.25},{transform:'translateY(5px) rotate(1deg) scale(1.025)',offset:.72},{transform:'none'}],{duration:500,easing:'cubic-bezier(.16,.74,.29,1)'})
  hopPet($('.pet',page))
 }
 let spent=sum(rowsFor(month(r.t)),spend),max=limitOf(month(r.t)),categorySpent=sum(rowsFor(month(r.t)).filter(a=>a.cat===cat),spend)
 let note=cfg.alerts&&r.kind==='out'&&((max&&spent>max)||cfg.limits[cat]&&categorySpent>cfg.limits[cat])?'已记账，本月预算已超出':remember?'已记账并保存规则':'已记入票夹'
 toast(note,'detail','查看',r.id)
}
function search(mode='',query=''){
 filter=mode
 let opt=mode==='review'?'待确认':mode==='year'?'全年流水':mode==='month'?'当月流水':'搜索账单'
 panel('search',opt,'<div class="find">'+icon('search',19)+'<input name="q" type="search" autocomplete="off" placeholder="名称、分类、金额、备注" value="'+h(query)+'"></div><div id="filter-box">'+pair(pick('fk','类型',{'':'全部',...kinds},''),pick('fa','账户',['全部',...cfg.accounts.map(a=>a.n),'未知账户'],'全部'))+pair(field('from','起始日期',mode==='year'?selected.slice(0,4)+'-01-01':mode==='month'?selected.slice(0,7)+'-01':'','date'),field('until','截止日期',mode==='year'?selected.slice(0,4)+'-12-31':mode==='month'?day(new Date(dateOf(selected).getFullYear(),dateOf(selected).getMonth()+1,0)):'','date'))+'</div><div id="found"></div>','',true,btn('filter','sliders-horizontal','筛选','','round'))
 $('#filter-box').hidden=mode!=='month'&&mode!=='year';$$('input,select',layer).forEach(x=>x.oninput=results);results()
}
function results(){
 let q=val('q').toLowerCase(),start=val('from'),end=val('until'),f=val('fk'),a=val('fa')
 let arr=data.filter(r=>(filter!=='review'||r.state==='review')&&(!f||f===r.kind)&&(a==='全部'||a===r.account||a===r.to)&&(!start||day(r.t)>=start)&&(!end||day(r.t)<=end)&&[r.n,r.cat,r.subcat,r.channel,r.note,r.tags,r.account,r.src,day(r.t),(r.amt/100).toFixed(2)].join(' ').toLowerCase().includes(q))
 const logged=arr.filter(r=>r.state!=='review'),total=f==='in'?'收入 '+cash(sum(logged,earned)):f==='move'?'互转 '+cash(sum(logged,r=>r.amt)):f==='refund'?'退款 '+cash(sum(logged,r=>r.amt)):'支出 '+cash(sum(logged,spend))
 const found=$('#found');found.innerHTML=miniHead(arr.length+' 笔',filter==='review'?'待确认':total)+(arr.length?list(arr.slice(0,80)):empty('search','没有匹配的账单'))
 let shown=80;$('.card-scroll').onscroll=e=>{let s=e.target;if(shown<arr.length&&s.scrollHeight-s.scrollTop-s.clientHeight<300){found.insertAdjacentHTML('beforeend',list(arr.slice(shown,shown+80)));shown+=80}}
}
function account(v){
 let a=cfg.accounts[+v],idx=v===''?-1:Number(v);if(idx<0)a=null
 panel('account',a?'账户详情':'添加账户',field('an','账户名称',a?.n,'text','例如 招商银行','maxlength="20"')+num('balance','当前余额',a?balance(a):0)+hint('直接校准余额，不计入本月收入与支出。')+(a?list(posted().filter(r=>r.account===a.n||r.to===a.n).slice(0,6)):''),(a?cap('removeAccount','移除',idx,'danger'):'')+cap('saveAccount','保存',idx))
}
function saveAccount(i){
 let name=val('an'),old=cfg.accounts[i]
 if(!name||name==='未知账户'||cfg.accounts.some((a,j)=>a.n===name&&j!==i))return toast('请使用不同的账户名称')
 if(!/^-?\d{1,11}(\.\d{1,2})?$/.test(val('balance')))return toast('请核对账户余额')
 let modified=[]
 if(old){
 let change=cents(val('balance'))-balance(old)
 modified=data.filter(r=>r.account===old.n||r.to===old.n).map(r=>({...r,account:r.account===old.n?name:r.account,to:r.to===old.n?name:r.to}))
 for(let s of cfg.subs)if(s.account===old.n)s.account=name
 for(let k of ['wxAccount','aliAccount'])if(cfg[k]===old.n)cfg[k]=name
 cfg.accounts[i]={n:name,initial:old.initial+change}
 }else cfg.accounts.push({n:name,initial:cents(val('balance'))})
 if(commit(modified,true))closePanel()
}
function budget(){
 let m=month(Date.now()),spent=sum(rowsFor(m),spend),max=limitOf(m),d=new Date(),left=new Date(d.getFullYear(),d.getMonth()+1,0).getDate()-d.getDate()+1
 panel('budget','预算',num('budget','每月总预算',cfg.budget||null,'不设上限')+(max?'<div class="quick-info">还有 '+left+' 天 · 每日建议 <b>'+cash(Math.floor(Math.max(0,max-spent)/left))+'</b>本月已用 '+cash(spent)+'</div>':'')+'<div class="rows">'+toggle('alerts','超支提醒',cfg.alerts)+toggle('carry','结转上月剩余',cfg.carry,'仅结转上月基础预算的剩余部分')+'</div>'+section('分类限额')+cats().map((c,i)=>num('b'+i,c,cfg.limits[c]||null,'不限')).join(''),cap('saveBudget','保存'),true)
}
