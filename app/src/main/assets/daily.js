function defaultCurrency(button){
 const options=Object.entries(currencyNames).map(([id,label])=>({id,label,note:id}))
 openDrawer('默认币种',options,cfg.defaultCurrency,id=>{
  if(setCfg({defaultCurrency:id})){
   settings()
   toast(id==='CNY'?'新账单默认使用人民币':'默认原币为'+currencyNames[id]+'，账本按人民币汇总')
  }
 },button)
}
function pickImage(type,target='',button=null){
 if(!native)return toast('请在 Android 应用中选择图片')
 const options=[
  {id:'album',label:'系统相册',symbol:'images',note:type==='ocr'?'可选择多张账单截图':'从照片或相册中选择'},
  {id:'gallery',label:'手机图库',symbol:'image',note:'使用手机上的图库应用'},
  {id:'files',label:'文件管理器',symbol:'folder-down',note:'浏览下载目录和其他文件夹'}
 ]
 openDrawer(type==='ocr'?'选择账单截图':type==='wall'?'选择壁纸':'选择头像',options,null,source=>{
  try{
   if(type!=='ocr'&&!setCfg(appearancePrefs(),false))return
   bridge('pick',{type,target,source})
  }catch(e){toast(e.message)}
 },button)
}
function skinChoices(skins){
 return '<div class="skin-choices">'+Object.entries(skins).map(([id,title])=>{
  const on=(cfg.skin||'ticket')===id
  return '<button type="button" aria-pressed="'+on+'" '+act('skin',id)+'><i class="sample-'+id+'">'+(on?icon('check',15):'')+'</i><b>'+title+'</b></button>'
 }).join('')+'</div>'
}
function serviceState(key,includePause=true){
 const on=key==='notice'?cfg.listen:cfg.access
 if(includePause&&!on)return 'paused'
 if(!native)return 'preview'
 if(status[key])return 'connected'
 return status[key+'State']||(status[key+'Enabled']?'disconnected':'checking')
}
function serviceLabel(key,includePause=true){
 const state=serviceState(key,includePause)
 if(key==='page'&&status.pageAttached&&state==='disconnected')return '已绑定 · 配置待恢复'
 return {paused:'已暂停',preview:'请在手机查看',checking:'正在核对授权',off:'去授权',unknown:'授权待核实',
  connected:'已连接',connecting:'已授权 · 连接中',disconnected:'已授权 · 未连接'}[state]||'正在核对'
}
function serviceSummary(){
 return [['notice','通知'],['page','无障碍']].filter(([key])=>serviceState(key)!=='paused')
  .map(([key,label])=>label+serviceLabel(key).replace('已授权 · ','')).join('，')||'自动记账已暂停'
}
function serviceActivity(key){
 const at=key==='notice'?status.lastNotice:status.lastPage||status.pageEventAt
 if(!at)return ''
 return '最近活动 '+(day(at)===today()?'今天':short(at))+' '+clock(at)
}
function accessCheck(){
 const line=(key,label,symbol)=>{
  const state=serviceState(key),connected=status[key+'ConnectedAt']
  const time=connected?(day(connected)===today()?'今天':short(connected))+' '+clock(connected):''
  const activity=serviceActivity(key)
  const sub=state==='connected'?[time?'本次连接 '+time:'',activity].filter(Boolean).join(' · '):
   state==='disconnected'?[time?'上次连接 '+time:'',activity].filter(Boolean).join(' · ')||
   (key==='notice'?'后台扣费和支付提醒':'核对支付结果与商户'):
   key==='notice'?'后台扣费和支付提醒':'核对支付结果与商户'
  return '<button class="service-line" '+act('permit',key)+'>'+icon(symbol,20)+'<span><b>'+label+'</b><small>'+h(sub)+'</small></span><strong data-state="'+state+'">'+h(serviceLabel(key))+'</strong>'+icon('chevron-right',15)+'</button>'
 }
 const modes=['notice','page'].map(serviceState),offline=modes.includes('disconnected')
 let footer=''
 if(native){
  const checking=modes.some(m=>m==='checking'||m==='connecting')
  const text=offline?'重试连接':checking?'正在检查':'重新检查'
  footer='<div class="access-check"><span>'+icon('shield-check',16)+(status.accessAt?'上次检查 '+clock(status.accessAt):'服务连接')+'</span><button '+act('checkAccess')+'>'+icon('refresh-cw',15)+' '+text+'</button></div>'
 }
 return '<section class="service-check" aria-live="polite">'+line('notice','通知记账','bell-ring')+line('page','无障碍记账','scan-text')+footer+'</section>'+connectionHelp()
}
function connectionHelp(){
 if(!native)return ''
 const notice=serviceState('notice')==='disconnected',page=serviceState('page')==='disconnected'
 if(!notice&&!page)return ''
 const lines=[]
 if(notice)lines.push(status.retryResult==='系统未接受连接请求'?'系统未接受通知重连请求。':'通知监听还未接通，后台扣款可能漏记。')
 if(page)lines.push((status.pageAttached?'支付页识别范围尚未恢复。':'无障碍仍在等待系统连接。')+'重试后若没有恢复，可在系统设置中重新启用「票夹 · 支付结果」。')
 return '<div class="access-repair">'+hint(lines.join(''))+'<div>'+
  (notice?cap('goPermission','通知读取设置','notice','soft'):'')+(page?cap('goPermission','无障碍设置','page','soft'):'')+cap('copyAccess','复制诊断','','text')+'</div></div>'
}
function accessBanner(){
 if(!native||!status.afterUpdate||!cfg.listen&&!cfg.access)return ''
 return '<section class="upgrade-status"><button '+act('capture')+'>'+icon('shield-check',21)+'<span>更新后的自动记账<small>'+h(serviceSummary())+'</small></span>'+icon('chevron-right',15)+'</button>'+btn('dismissUpgrade','x','收起权限提示')+'</section>'
}
function ackUpdate(){
 if(native&&status.afterUpdate){bridge('ackUpdate');status.afterUpdate=false}
}
function refreshCapture(){
 const scroll=$('.card-scroll')?.scrollTop||0
 capture()
 for(let el of $$('.panel,.scrim',layer))el.style.animation='none'
 $('.card-scroll').scrollTop=scroll
}
function updateAccess(d,manual=false){
 const changed=Object.keys(d).some(k=>k!=='accessAt'&&status[k]!==d[k])
 Object.assign(status,d)
 if(drawer||!changed&&!manual)return
 if(activeSheet==='capture')refreshCapture()
 else if(activeSheet==='permit')refreshPermit()
 else if(!activeSheet&&tab===0&&status.afterUpdate)draw()
}
function recheckAccess(){
 if(!native)return
 const repair=['notice','page'].some(k=>serviceState(k)==='disconnected')
 updateAccess(bridge('checkAccess',{repair}),true)
 toast(repair?'已重新检查，连接后会自动刷新':serviceSummary())
}
// 签文、序号和画面完全离线。序号为历史记录的键，新增签只追加到末尾。
const lotBook=[
 ['上吉','鹤来','云开一线，白鹤衔来好消息。','给想念的人捎句话'],
 ['小吉','晴窗','一窗光落在桌角，手边的事有了眉目。','清出一小块桌面'],
 ['吉','有余','茶只斟七分，余下的留给清风。','留半小时给自己'],
 ['中吉','松风','风吹松针，满山都是轻轻的应答。','出门走一段树荫路'],
 ['上吉','花信','小小花苞，也有自己的春天。','把搁下的小爱好捡回来'],
 ['吉','知味','清粥也香，寻常日子自有滋味。','认真吃一顿饭'],
 ['小吉','慢渡','河面风缓，船到岸时正好天晴。','少赶一趟时间'],
 ['吉','归舟','江上灯火三两点，照着回家的方向。','给家里打个电话'],
 ['上吉','相逢','转过一条小巷，恰逢满树花开。','换条路回家'],
 ['小吉','拾光','光从树隙里漏下来，落了满肩碎金。','拍一张今天的天空'],
 ['中吉','见山','雾薄了一层，远处的山就近了一点。','先做最小的那一步'],
 ['吉','暖灯','一盏灯照着一页书，也照亮一段夜晚。','睡前读几页书'],
 ['小吉','听雨','檐下落一滴雨，心上添一分静。','听完一首喜欢的歌'],
 ['上吉','展卷','新纸才铺开，第一笔就有万千去处。','写下一个小愿望'],
 ['吉','留白','墨色到此为止，白处自有江天。','给日程留一点空白'],
 ['中吉','新芽','昨夜悄悄下过雨，枝头多了一点绿。','照料一盆小植物'],
 ['吉','同游','两双脚印，走出一条有说有笑的路。','约老朋友散步'],
 ['小吉','清欢','半盏茶，一阵风，都是今天的小礼物。','去窗边坐一会儿'],
 ['上吉','乘风','舟行到开阔处，恰好一帆风。','开始一件期待已久的事'],
 ['吉','安枕','星落水面，今天的事可以轻轻放下。','今晚早点休息'],
 ['小吉','知足','把口袋里的小票摊开，原来攒了许多好时光。','给一笔开心的消费写备注'],
 ['中吉','竹节','竹子一节一节长，慢慢也能碰到云。','做完一件没收尾的小事'],
 ['吉','映月','一轮月亮，照见千家窗前的温柔。','说一句具体的谢谢'],
 ['上吉','春酿','风里已有甜意，那些等待正在酿成好事。','分享一件小喜事'],
 ['小吉','初见','旧街有新景，抬头便是一番天地。','留心路旁的花草'],
 ['吉','清泉','一弯清泉绕过石头，照样往前流。','换种方式试一次'],
 ['中吉','云舒','天边的云舒展了，肩头也轻了几分。','放下手机伸个懒腰'],
 ['吉','丰年','几粒种子落进土里，来日便有一片金黄。','记下今天的一点进步'],
 ['小吉','修枝','剪去几枝旧叶，阳光就落到了根旁。','整理一件闲置物品'],
 ['上吉','朝晖','第一缕日光穿过云层，万物换上新颜色。','为新计划起个头'],
 ['吉','自在','小鱼游过荷叶底，只管自己的方向。','做一件纯粹喜欢的事'],
 ['中吉','锦书','一封信越过山水，纸上仍有故人的温度。','回复一条惦记着的消息']
]
const lotAvoid=[
 '把想说的话一拖再拖','把待办堆满桌面','把空闲排得太满','边赶路边刷手机',
 '拿自己的进度跟别人比','忙起来就忘了吃饭','同时答应太多事','把关心都留在心里',
 '还没出门就说无聊','让相机替眼睛看风景','等一切齐备才开始','躺着刷到深夜',
 '在心烦时仓促回复','还没落笔就挑错','每个空白都要填满','急着每天看成果',
 '见面只顾低头看屏幕','喝茶也惦记着工作','把灵感留给明天','睡前反复想白天的事',
 '为小小的快乐自责','又给自己开新任务','把赞美说成客套话','只报喜讯不说心事',
 '走熟路就一直低头','钻进一个想法出不来','不知不觉一直耸肩','只盯着没做完的事',
 '因为便宜又买一件','开头就定太高的目标','照搬别人的时间表','把没回的消息越攒越多'
]
function hasDraw(date=today()){return !!lotBook[cfg.draws?.[date]]}
function fortuneButton(){
 const pig=pigToday(),drawn=pigIndex(pig)
 const shortcut=cfg.showHomePig===false?'':'<button class="round pig-stamp '+(drawn?'opened':'waiting')+'" '+act('dailyPig')+
  ' aria-label="每日猪猪，'+(drawn?'查看今日贴纸':'今日待拆')+'">'+sticker(drawn?32:13)+'</button>'
 if(!cfg.showFortune)return shortcut
 return shortcut+'<button class="lot-stamp '+(hasDraw()?'drawn':'')+'" '+act('fortune')+' aria-label="每日一签"><span>签</span></button>'
}
function signResult(date){
 const index=cfg.draws[date],[grade,title,verse,task]=lotBook[index]
 return '<article class="fortune-paper"><i class="lucky-cat" aria-hidden="true"></i><span class="sign-number">第 '+pad(index+1)+' 签</span><h3>'+title+'</h3><b class="good-sign">'+grade+'</b><p>'+verse+'</p><div class="sign-task"><b>宜</b><span>'+task+'</span></div><div class="sign-task avoid"><b>忌</b><span>'+lotAvoid[index]+'</span></div></article>'
}
function fortune(date=today()){
 const past=date!==today()
 if(past&&!hasDraw(date))return fortuneBook()
 const stamp=short(dateOf(date))+'　'+week(dateOf(date)),show=hasDraw(date)
 const intro='<button class="cup" aria-label="抽一支签" '+act('drawLot')+'><i aria-hidden="true"></i><span></span></button>'
 const body='<div class="fortune-scene" data-day="'+date+'"><div class="sign-day">'+stamp+'</div><div class="sign-inner" aria-live="polite">'+(show?signResult(date):intro)+'</div><div class="sign-footer">'+(past?cap('fortuneBook','返回签簿'):show?cap('close','收好今日签'):cap('drawLot','抽一签'))+'</div></div>'
 panel(past?'pastDraw':'fortune','每日一签',body,'',false,past?'':cap('fortuneBook','签簿','','text'),past?'fortuneBook':'')
 $('.panel',layer).classList.add('lot-panel')
}
function drawLot(){
 const scene=$('.fortune-scene')
 if(!scene||scene.classList.contains('shaking'))return
 const date=today()
 if(hasDraw(date)||scene.dataset.day!==date)return fortune()
 const history=Object.entries(cfg.draws||{}).filter(([d,i])=>d>=day(offset(dateOf(date),-29))&&d<date&&lotBook[i])
 const recent=new Set(history.filter(([d])=>d>=day(offset(dateOf(date),-7))).map(([,i])=>i))
 const options=lotBook.map((_,i)=>i).filter(i=>!recent.has(i))
 const index=options[crypto.getRandomValues(new Uint32Array(1))[0]%options.length]
 if(!setCfg({draws:{...Object.fromEntries(history),[date]:index}},false))return
 scene.classList.add('shaking')
 for(const el of $$('button',scene))el.disabled=true
 const finish=()=>{
  if(!scene.isConnected)return
  scene.classList.remove('shaking')
  $('.sign-inner',scene).innerHTML=signResult(date)
  $('.sign-footer',scene).innerHTML=cap('close','收好今日签')
  if(native&&cfg.haptic)bridge('tap',{level:cfg.haptic})
 }
 if(motionEnabled())setTimeout(finish,715)
 else finish()
}
function fortuneBook(){
 const history=Object.keys(cfg.draws||{}).filter(d=>d>=day(offset(dateOf(today()),-29))&&d<=today()&&hasDraw(d)).sort().reverse()
 const content=history.map(d=>{
  const [grade,title,,task]=lotBook[cfg.draws[d]]
  return '<button class="sign-history" '+act('pastDraw',d)+'><b>'+grade+'</b><span>'+title+'<small>宜 '+task+'</small><small>忌 '+lotAvoid[cfg.draws[d]]+'</small></span><time>'+short(dateOf(d))+'</time>'+icon('chevron-right',16)+'</button>'
 }).join('')
 panel('fortuneBook','签簿',content?section('近 30 天')+'<div class="rows">'+content+'</div>':empty('scroll-text','抽到的签会收在这里','抽今日签','fortune'),'',false,'','fortune')
}
