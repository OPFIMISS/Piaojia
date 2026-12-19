function settings(){
 panel('settings','设置','<div class="rows">'+row('appearance','palette','外观与个性','主题 · 壁纸 · 角色')+row('defaultCurrency','coins','默认币种',(currencyNames[cfg.defaultCurrency]||'人民币')+' · '+cfg.defaultCurrency)+row('capture','bot','自动记账','')+row('categories','shapes','分类与规则','')+row('widget','layout-grid','桌面小组件','')+'</div><div class="rows">'+row('security','shield-check','隐私和应用锁',status.pin?'已设密码':'')+row('backup','archive','备份与恢复','本机 · WebDAV')+row('sync','wifi','局域网同步','')+row('ai','sparkles','AI 助手',status.ai?'已配置':'未配置')+'</div>'+section('关于')+'<div class="rows">'+row('privacy','shield','权限与数据说明')+row('about','info','关于票夹','4.0.0')+'</div><div class="bottom-info">票夹　·　把日子一张张收好</div>','',true)
}
function merchantHelp(){
 const last=status.merchantStatus||''
 if(!last)return ''
 return '<div class="capture-result">'+icon('scan-text',18)+'<span>'+h(last)+'</span><time>'+h(short(status.merchantAt)+' '+clock(status.merchantAt))+'</time></div>'
}
let logEntry=''
function returnFromLog(){
 if(logEntry&&findRow(logEntry))detail(logEntry)
 else capture()
}
function readLog(request={}){
 return native?bridge('recognitionLog',request):{enabled:true,events:[]}
}
function refreshLog(request={}){
 const log=readLog(request),events=log.events.filter(item=>!logEntry||item.id===logEntry).reverse()
 const records=$('#recognition-events',layer)
 if(!records)return
 const groups=new Map()
 for(const event of events){
  if(!groups.has(event.id))groups.set(event.id,[])
  groups.get(event.id).push(event)
 }
 records.innerHTML=[...groups.values()].map(steps=>{
  const last=steps[0]
  return '<section class="log-group"><header><b>'+h(last.channel)+'</b><time>'+h(short(last.at)+' '+clock(last.at)+':'+pad(new Date(last.at).getSeconds()))+'</time></header>'+steps.reverse().map(step=>'<div><span>'+h(step.stage)+'</span><strong>'+h(step.reason)+'</strong></div>').join('')+'</section>'
 }).join('')||empty('history',native?(logEntry?'暂无这笔账的识别记录':'暂无商户识别记录'):'识别记录仅在安装版中可用')
 for(const button of $$('[data-a=copyLog],[data-a=clearLog]',layer))button.disabled=!events.length
 const toggleButton=$('[data-a=toggleLog]',layer)
 if(toggleButton){
  toggleButton.textContent=log.enabled?'暂停记录':'恢复记录'
  toggleButton.dataset.v=log.enabled?'off':'on'
 }
}
function recognitionLog(id=''){
 logEntry=id
 const tools=native?'<div class="log-tools">'+(id?'':cap('toggleLog','暂停记录','','text'))+cap('copyLog','复制诊断','','text')+(id?'':cap('clearLog','清空日志','','text'))+'</div>':''
 panel('recognitionLog',id?'本笔识别日志':'商户识别日志',hint('仅保留本机最近 100 条处理记录，不含商户名、金额、通知原文或图片。')+tools+'<div id="recognition-events"></div>','',true,btn('refreshLog','refresh-cw','刷新','','round'),'returnFromLog')
 refreshLog()
}
function windowOcrPanel(){
 const enabled=!!status.windowOcr
 panel('windowOcr','支付窗口识图',hint('微信、支付宝入账时缺少商户，可从对应的支付结果窗口识别。',true)+
  hint('仅在本机识别，金额一致才补全原账。图像用完即释放，不保存、不上传。锁屏和受保护的窗口会跳过。')+
  '<div class="rows">'+toggle('windowPage','补全仅由页面记下的支出',enabled?!!status.windowPage:true,'关闭后只补有支付通知的账单')+
  toggle('windowEarly','提前识别支付成功页',enabled&&!!status.windowEarly,'通知到达前可读取成功窗口，暂存商户和金额最多 5 秒。图像不会单独生成账单。')+'</div>'+
  hint('需要无障碍服务。授权仅在本机有效。')+
  (!status.page?row('permit','scan-text','无障碍记账',pageState(),'page'):''),
  (enabled?cap('toggleWindowOcr','关闭识图','off','danger'):'')+cap('toggleWindowOcr',enabled?'保存范围':'同意并开启','on'),false,'','capture')
}
function pageState(){
 return !cfg.access?'已暂停':status.page?'已连接':!status.pageEnabled?'去开启':status.pageConnecting?'正在连接':'已授权 · 未连接'
}
function pageRepair(){
 if(!native||!cfg.access||status.page||!status.pageEnabled)return ''
 if(status.pageConnecting)return hint('已授权，正在等待系统连接支付结果服务。')
 return '<div class="access-repair">'+hint('系统保留了授权，但服务尚未连接。若重新检查后仍未连接，请在系统无障碍中重新启用「票夹 · 支付结果」。')+'<div>'+cap('checkAccess','重新检查','','soft')+cap('goPermission','打开无障碍设置','page','soft')+'</div></div>'
}
function capture(){
 let review=data.filter(r=>r.state==='review').length
 let state=(on,ok,enabled)=>!on?'已暂停':ok?'已连接':enabled?'等待连接':'去开启'
 let last=t=>t?short(t)+' '+clock(t):'暂无记录'
 let missing=data.filter(noMerchant).length
 let mode=({silent:'静默',mini:'顶部小票',full:'悬浮编辑'})[cfg.feedback]
 let route=cfg.feedback==='silent'?'静默入账':status.overlay&&!status.overlayIssue&&!status.pin&&!cfg.hide?'悬浮小票':!status.post?'未允许通知':status.channelImportance===0?'通道已关闭':status.channelImportance<4?'通知栏 · 横幅未开启':'系统通知'
 panel('capture','自动记账',accessCheck()+merchantReadiness()+'<div class="rows">'+row('review','receipt-text','待确认',review+' 笔')+(missing?row('missingMerchant','store','待补商户',missing+' 笔'):'')+row('recognitionLog','history','商户识别日志','仅本机')+row('rules','sliders-horizontal','商户记忆',Object.keys(cfg.rules).length+' 条')+'</div>'+section('后台识别')+'<div class="rows">'+row('permit','bell-ring','通知记账',state(cfg.listen,status.notice,status.noticeEnabled),'notice')+row('bankAlerts','message-circle','银行短信通知',status.bankAlerts?(!cfg.listen||!status.notice?'等待通知连接':status.bankAvailable?'已开启':'未找到短信应用'):'未开启')+row('permit','scan-text','无障碍记账',pageState(),'page')+(status.api>=34?row('windowOcr','images','支付窗口识图',status.windowOcr?status.windowEarly?'提前识别':status.windowPage?'已开启':'仅有通知时':'未开启'):'')+toggle('doubleOcr','双模型复核',cfg.doubleOcr,'复核金额和模糊文字，关闭后识别更快',true)+row('checkOcr','scan-text','识别自检','通知 · 页面 · 识图')+row('accountMap','wallet','默认扣款账户','')+'</div>'+pageRepair()+merchantHelp()+hint('最近识别　通知 '+last(status.lastNotice)+'\n　　　　　页面 '+last(status.lastPage)).replace('\n','<br>')+section('入账反馈 · '+route)+'<div class="rows">'+row('feedback','receipt','反馈方式',mode)+row('permit','app-window','悬浮窗',status.overlay?'已允许':'去开启','overlay')+row('permit','bell','发送通知',status.post?'已允许':'去开启','post')+(status.post?row('permit','bell-ring','小票通知通道',status.channelImportance>=4?'高优先级':status.channelImportance===0?'已关闭':'检查横幅','channel'):'')+row('testFeedback','radio','发送测试小票','不写入账本')+'</div>'+(status.overlay&&status.overlayIssue?hint(status.overlayIssue,true):'')+(status.feedbackAt?hint('上次反馈　'+last(status.feedbackAt)+' · '+status.feedbackRoute):'')+(cfg.feedback!=='silent'&&!status.overlay&&!status.post?hint('尚未开启反馈权限。允许发送通知或显示悬浮窗后可见小票。',true):'')+section('设备')+'<div class="rows">'+row('power','smartphone','后台运行与排查',status.manufacturer||'Android')+'</div>','',true)
}
function noMerchant(r){
 return ['通知','页面'].includes(r.src)&&!r.manual&&r.state!=='review'&&(!r.n||/^(?:(?:微信|支付宝)(?:支付|收款|转账|退款|红包|互转)?|银行卡支付|未识别|未知商户|未识别商户|待补商户|商户待补充)$/.test(r.n))
}
function feedbackPanel(){
 panel('feedback','入账反馈',pick('feedback','提示方式',{silent:'静默入账',mini:'顶部小票',full:'悬浮编辑'},cfg.feedback)+pick('seconds','小票停留时间',{'2':'2 秒','4':'4 秒','6':'6 秒','10':'10 秒','20':'20 秒'},cfg.seconds)+hint('轻触小票修改，按住可暂停，上滑收起。开启应用锁、锁屏、隐藏金额或未获悬浮窗授权时改发系统通知。')+'<div class="rows">'+row('permit','app-window','悬浮窗',status.overlay?'已允许':'去开启','overlay')+row('permit','bell','系统通知',status.post?'已允许':'去开启','post')+row('testFeedback','receipt','预览小票','不入账')+row('testFeedback','bell-ring','测试系统横幅','','system')+'</div>'+hint('若只在通知栏出现，请检查「自动记账小票」通道的横幅、声音和勿扰设置。'),cap('saveFeedback','保存'),false,'','capture')
}
function testFeedback(system){
 let mode=val('feedback')||cfg.feedback
 if(!native)return toast('测试小票请在手机上发送')
 if(!system&&mode==='silent')return toast('当前为静默模式，请选择顶部小票或悬浮编辑')
 if((system||!status.overlay)&&!status.post){toast('请先允许票夹发送通知');return permit('post')}
 if((system||!status.overlay)&&status.channelImportance===0)return permit('channel')
 bridge('testFeedback',{mode,seconds:+val('seconds')||cfg.seconds,system})
 toast(system?'已请求系统通知':status.overlay?'已请求测试小票':'已改用系统通知')
}
function permit(v){
 if(['notice','page'].includes(v)){
 let notice=v==='notice'
 panel('permit',notice?'通知记账':'无障碍记账',hint(notice?'微信、支付宝的支付与自动扣费通知可独立入账，无需打开支付结果页。银行短信通知需另外开启。普通聊天、验证码和通知原文不写入账本。':'只读取微信和支付宝的支付结果，不代替你操作。金额无法核实时，商户候选在内存中保留 10 分钟，确认后才写入。Android 14 及以上可单独授权窗口识图。',true)+hint('仅在本机处理。可以单独暂停，也可以随时从系统设置撤销权限。')+toggle(notice?'listen':'access','启用这条通道',notice?cfg.listen:cfg.access,'',true),cap('goPermission','前往系统设置',v),false,'','capture')
 }else bridge('permission',{type:v})
}
function photoControls(){
 const one=(k,name)=>{
  const image=cfg[k]?'<img class="photo-'+k+'" alt="" src="media/'+k+'?v='+Number(cfg[k])+'">':icon(k==='avatar'?'user-round':'images',18)
  return '<button type="button" class="soft wide" '+act('photo',k)+'>'+image+(cfg[k]?'更换':'导入')+name+'</button>'
 }
 return '<div class="pair photo-controls">'+one('avatar','头像')+one('wall','壁纸')+'</div>'
}
function appearance(){
 const skins={ticket:'纸票',letter:'信笺',jade:'青瓷',silk:'云锦',express:'晴海',sketch:'手绘本'},modes={auto:'跟随系统',light:'日间',dark:'夜间'},pal={clay:'#C57759',moss:'#4C8067',sea:'#517C99',rose:'#AC677B',ink:'#34383D'}
 panel('appearance','外观与个性',field('user','用户名称',cfg.user,'text','我的票夹','maxlength="18"')+photoControls()+(cfg.avatar?cap('removeAvatar','移除头像','','text'):'')+(cfg.wall?'<div class="inline">'+cap('removeWall','移除壁纸','','text')+(!cfg.skin||cfg.skin==='ticket'?cap('wallColor','从壁纸取色','','text'):'')+'</div>'+field('blur','壁纸模糊',cfg.blur,'range','','min="0" max="32"')+field('shade','遮罩浓度',cfg.shade,'range','','min="16" max="92"'):'')+section('票面风格')+skinChoices(skins)+toggle('showLunar','农历与节日',cfg.showLunar,'点首页农历，可看接下来的节气和节日')+toggle('showFortune','首页显示每日一签',cfg.showFortune)+toggle('showHomePig','首页显示每日猪猪',cfg.showHomePig)+section('明暗模式')+seg('theme',modes,cfg.theme)+(cfg.skin==='ticket'||!cfg.skin?section('背景色')+'<div class="colors">'+Object.entries(pal).map(([k,c])=>'<button '+act('bg',k)+' class="'+(cfg.bg===k?'on':'')+'" style="background:'+c+'" aria-label="'+k+'">'+(cfg.bg===k?icon('check',18):'')+'</button>').join('')+'</div>'+field('accent','强调色',cfg.accent,'color'):'')+section('常驻伙伴')+'<div class="mascot-list">'+Object.keys(mascots).map(k=>'<div class="'+(cfg.mascot===k?'on':'')+'" '+act('mascot',k)+'>'+pet(k).replace('data-a="pet"','data-a="mascot" data-v="'+k+'"')+mascots[k][0]+'</div>').join('')+'</div>'+seg('mascot',{auto:'每日轮换',pig:'每日猪猪',off:'隐藏'},cfg.mascot)+section('交互')+pair(pick('motion','动画',{'0':'关闭','0.7':'轻快','1':'灵动','1.2':'柔和'},cfg.motion),pick('haptic','触感',{'0':'关闭','1':'轻柔','2':'明显'},cfg.haptic))+toggle('sound','点击音效',cfg.sound)+section('首页排序')+'<div class="rows" id="order">'+orderList()+'</div>'+section('桌面图标')+seg('appicon',{apricot:'杏橘',ink:'墨灰',jade:'青瓷'},cfg.icon||'apricot'),cap('saveAppearance','完成'),true)
}
function orderList(){return cfg.order.map((x,i)=>'<div class="dnd-row"><span>'+({accounts:'账户',recent:'最近账单',subs:'周期账单'})[x]+'</span>'+btn('up','move-up','上移',i)+btn('down','move-down','下移',i)+'</div>').join('')}
function appearancePrefs(){return {user:val('user'),showFortune:on('showFortune'),showHomePig:on('showHomePig'),showLunar:on('showLunar'),accent:val('accent')||cfg.accent,blur:form('blur')?+val('blur'):cfg.blur,shade:form('shade')?+val('shade'):cfg.shade,motion:+val('motion'),haptic:+val('haptic'),sound:on('sound')}}
function keepAppearance(extra){let pos=$('.card-scroll').scrollTop;setCfg({...appearancePrefs(),...extra});appearance();$('.card-scroll').scrollTop=pos}
function categories(){
 panel('categories','分类与规则',row('rules','sliders-horizontal','商户规则',Object.keys(cfg.rules).length+' 条')+['out','in'].map(k=>section(k==='in'?'收入':'支出')+cats(k).map(c=>row('category',getCat(c)[0],c,(getCat(c)[2]||'').replaceAll(',',' · '),c,getCat(c)[1])).join('')).join('')+(cfg.hidden.length?section('已隐藏')+cfg.hidden.map(k=>row('unhide','eye',k,'恢复',k)).join(''):''),cap('category','＋ 新增分类'),true)
}
function category(k){
 let [ic,color,sub,kind]=getCat(k)
 panel('category',k?'编辑分类':'新增分类',field('name','分类名称',k,'text','例如 宠物','maxlength="12"')+pick('kind','收支类型',{out:'支出',in:'收入'},kind||(builtIn.includes(k)?'in':'out'))+field('children','二级分类',sub||'','text','用逗号分隔')+pair(pick('symbol','图标',{'utensils':'餐具','cup-soda':'饮品','shopping-bag':'购物','paw-print':'宠物','heart':'爱心','sparkles':'星光','wand-sparkles':'魔法','laptop':'电脑','book-open':'书','house':'房屋','gift':'礼物','car-front':'汽车','plane':'飞机','gamepad-2':'游戏','code-xml':'代码','coins':'钱币','shapes':'其他',[ic]:'当前图标'},ic),field('color','颜色',color,'color'))+(k?pick('merge','合并到',['不合并',...cats(builtIn.includes(k)?'in':'out').filter(x=>x!==k)],'不合并'):''),
 (k?cap('hidecat','隐藏',k,'soft'):'')+cap('saveCat','保存',k),false,'','categories')
}
function saveCat(k){
 let name=val('name'),dest=val('merge'),target=dest&&dest!=='不合并'?dest:name
 if(!target||['__proto__','prototype','constructor','未分类','互转'].includes(target))return toast('请输入有效的分类名称')
 if(target!==k&&(!dest||dest==='不合并')&&(catDefs[target]||cfg.custom[target]))return toast('分类已存在，可选择合并')
 if(!dest||dest==='不合并')cfg.custom[target]=[val('symbol'),val('color'),val('children').replace(/，/g,','),val('kind')]
 let lines=[]
 if(k&&k!==target){
 cfg.hidden=[...new Set([...cfg.hidden,k])];lines=data.filter(r=>r.cat===k).map(r=>({...r,cat:target,manual:true}))
 for(let rule of Object.values(cfg.rules))if(rule.cat===k)rule.cat=target
 cfg.subs.forEach(s=>{if(s.cat===k)s.cat=target});if(cfg.limits[k]){cfg.limits[target]=(cfg.limits[target]||0)+cfg.limits[k];delete cfg.limits[k]}
 }
 if(commit(lines,true)){draw();categories()}
}
function rules(){
 panel('rules','商户记忆',hint('商户名称包含规则文字时自动使用对应分类。优先使用文字最长的规则，手动修改只影响当前账单。')+Object.entries(cfg.rules).map(([n,k])=>row('removeRule','trash-2',n,k.cat+' · 包含匹配',n)).join('')+(Object.keys(cfg.rules).length?'':empty('notebook-pen','还没有商户规则')),cap('newRule','＋ 新建规则'))
}
function security(){
 panel('security','隐私与应用锁','<div class="rows">'+row('setPin','lock-keyhole',status.pin?'修改应用密码':'设置应用密码',status.pin?'已启用':'关闭')+(status.pin?toggle('biometric','指纹或系统生物识别',cfg.biometric,'密码始终可用')+row('cancelPin','unlock','停用应用锁',''):'')+'</div>'+(status.pin?pick('relock','离开应用后锁定',{'0':'立即','30':'30 秒','60':'1 分钟','300':'5 分钟','-1':'仅重启应用时'},cfg.relock||0):'')+'<div class="rows">'+toggle('private','遮挡多任务预览',cfg.private)+toggle('hide','隐藏金额',cfg.hide,'显示账单详情和编辑金额时请留意周围环境')+'</div>'+hint('首次安装全部关闭。应用锁使用独立数字密码，不会中断自动记账。'),cap('saveSecurity','保存'))
}
function backup(){
 panel('backup','数据与备份','<div class="rows">'+row('backupFile','shield-check','加密备份','本地文件')+row('restoreFile','archive','从备份恢复','.pjb')+row('automation','calendar-clock','自动备份',cfg.autoBackup?'已开启':'关闭')+row('davFiles','cloud','从 WebDAV 恢复',status.dav?'':'未配置')+'</div>'+hint('备份包含账本、账户、周期账单、分类、主题及图片。API 密钥、登录密码和设备授权不会导出。')+'<div class="rows">'+row('csv','file-spreadsheet','导出明文 CSV','')+row('import','folder-up','导入与识别','')+row('sync','wifi','局域网同步','')+'</div>')
}
function automation(){
 panel('automation','自动加密备份',toggle('enabled','开启自动备份',cfg.autoBackup)+row('dir','folder-down','本机保存目录',status.dir?'已选择':'选择目录')+pair(pick('freq','备份间隔',{'1':'每天','7':'每周','30':'每 30 天'},cfg.freq||1),pick('keep','保留时间',{'3':'3 天','7':'7 天','14':'14 天'},cfg.keep||14))+hint('只清理票夹生成的自动备份，最多保留 14 天。间隔超过保留期时会出现没有备份的空档。后台任务受系统调度限制。')+field('pass','备份密码','', 'password',status.auto?'留空沿用现有密码':'至少 8 位')+toggle('dav','同时备份到 WebDAV',cfg.davEnabled)+field('davUrl','WebDAV 专用目录',status.davUrl,'url','https://…')+field('davUser','用户名',status.davUser)+field('davPassword','应用密码','','password',status.dav?'留空沿用原密码':'')+hint(status.backupFailed?'最近一次备份失败':status.lastBackup?'最近备份 '+new Date(status.lastBackup*86400000).toISOString().slice(0,10):'还没有自动备份'),cap('autoNow','立即备份','','soft')+cap('saveAuto','保存'),true)
}
function saveAuto(now){
 let enabled=on('enabled'),dav=on('dav'),pass=val('pass')
 if((enabled||now)&&!status.dir&&!dav)return toast('请先选择本机目录或启用 WebDAV')
 if((enabled||now)&&(!status.auto||pass)&&pass.length<8)return toast('备份密码至少 8 位')
 if(dav&&(!val('davUrl').startsWith('https://')||!val('davUser')))return toast('请核对 WebDAV 地址和用户名')
 bridge('auto',{pass,dav,url:val('davUrl'),user:val('davUser'),password:val('davPassword')})
 if(!setCfg({autoBackup:enabled,davEnabled:dav,freq:+val('freq'),keep:+val('keep')}))return
 if(now){working('正在备份');bridge('runBackup')}else backup()
}
let aiType='',aiPayload='',aiRow=''
function prepareAI(type,text=''){
 if(!status.ai)return ai()
 aiType=type
 if(type==='entry'&&!text){panel('aiEntry','一句话记账','<label class="field"><textarea name="sentence" placeholder="今天午饭花了 28 元"></textarea></label>',cap('natural','预览请求'));return}
 aiPayload=text;requestTarget={id:status.profileId,url:status.url,model:status.model}
 panel('previewAI','发送前确认',hint('目标服务　'+status.url+'\\n模型　'+status.model).replace('\\n','<br>')+'<div class="quick-info quote">'+h(text)+'</div>'+hint('只发送上面的业务内容和处理指令。请确认没有需要保密的信息。'),cap('askAI','确认发送'))
}
function aiAnswer(d){
 if(d.type==='entry'){try{let x=JSON.parse(d.text.match(/\{[\s\S]+\}/)[0]);edit({n:x.n,amt:cents(x.amount),kind:x.kind==='in'?'in':'out',cat:cats(x.kind).includes(x.cat)?x.cat:'未分类',src:'AI'});return}catch{}}
 if(d.type==='classify'){let r=findRow(aiRow),cat=d.text.trim();if(r&&cats(r.kind).includes(cat)){edit({...r,cat});return}}
 panel('answer','AI 助手','<div class="quick-info quote">'+h(d.text)+'</div>',cap('close','完成'))
}
function sync(){
 panel('sync','局域网同步',hint('两台设备同时打开此页。只和你信任的设备配对，配对后双方会交换加密流水，分别确认合并。不会同步密钥或设备设置。',true)+'<div id="mycode" class="quick-info">正在获取配对码…</div><div id="peers"></div>'+field('partner','对方的 12 位配对码','','text','在其中一台设备输入','inputmode="numeric" maxlength="12"')+'<div id="merge"></div>',cap('sync','重新发现','','soft'))
 if(native)bridge('sync')
}
function syncEvent(d){
 if(activeSheet!=='sync')return
 if(d.type==='stopped'){$('#mycode').textContent='已停止发现，点击下方按钮重新开始';$('#peers').innerHTML='';$('#merge').innerHTML='';return}
 if(d.type==='ready')$('#mycode').innerHTML=h(d.id)+' · 本机配对码<b>'+h(d.code.match(/.{4}/g).join('　'))+'</b>'
 if(d.type==='peers')$('#peers').innerHTML=d.list.map(name=>row('connect','smartphone',name,'配对',name)).join('')
 if(d.type==='fail')toast('配对未完成，请重新检查配对码')
 if(d.type==='confirm')$('#merge').innerHTML=hint('新增 '+d.add+' 笔，版本不同 '+d.conflicts+' 笔。')+cap('mergeSync','保留本机冲突项','local','soft')+cap('mergeSync','保留较新版本','new')
}
function settingAction(a,v,b){
 switch(a){
 case 'settings':settings();break
 case 'capture':ackUpdate();if(native)Object.assign(status,bridge('checkAccess'));capture();break
 case 'permit':permit(v);break
 case 'goPermission':bridge('permission',{type:v});if(activeSheet!=='subs')capture();break
 case 'accountMap':accountMapping(v==='wallet');break
 case 'saveMap':if(setCfg({wxAccount:val('wxAccount'),aliAccount:val('aliAccount')}))leaveAccountMap();break
 case 'feedback':feedbackPanel();break
 case 'bankAlerts':{
  const enabled=!!status.bankAlerts
  const last=status.lastBank?short(status.lastBank)+' '+clock(status.lastBank):'暂无'
  panel('bankAlerts','银行短信通知',hint('水电、出行等费用只发银行短信时，可用通知补记。',true)+
   hint('只识别系统默认短信应用新弹出的银行扣款通知。无需短信权限，不查收件箱，不保存短信原文、卡号或余额。与支付通知可能重复时会合并或转入待确认。')+
   ((!cfg.listen||!status.notice)?row('permit','bell-ring','通知记账','需要开启','notice'):'')+
   (enabled&&!status.bankAvailable?hint('未找到系统默认短信应用，请检查默认应用设置。',true):'')+
   hint('最近识别　'+last+'。短信应用需允许通知显示交易详情。'),
   cap('toggleBankAlerts',enabled?'关闭短信通知记账':'同意并开启',enabled?'off':'on',enabled?'danger':'solid'),false,'','capture')
  break
 }
 case 'toggleBankAlerts':if(!native)return toast('仅 Android 安装版可开启');bridge('bankAlerts',{enabled:v==='on'});load();capture();break
 case 'windowOcr':windowOcrPanel();break
 case 'recognitionLog':recognitionLog(v);break
 case 'refreshLog':refreshLog();break
 case 'returnFromLog':returnFromLog();break
 case 'toggleLog':refreshLog({enabled:v==='on'});break
 case 'copyLog':{
  const result=bridge('copyLog',{id:logEntry})
  toast(result.copied?'已复制脱敏诊断':'暂无可复制的记录')
  break
 }
 case 'clearLog':panel('clearLog','清空识别日志',hint('清空本机识别记录，账单会保留。'),cap('recognitionLog','取消','','soft')+cap('confirmClearLog','清空','','danger'),false,'','recognitionLog');break
 case 'confirmClearLog':readLog({clear:true});recognitionLog();break
 case 'toggleWindowOcr':bridge('windowOcr',{enabled:v==='on',page:on('windowPage'),early:on('windowEarly')});load();capture();break
 case 'missingMerchant':missingMerchants();break
 case 'checkOcr':
  if(!native)return toast('识别自检请使用 Android 安装版')
  working('正在识别本机样张');$('#progress').textContent='青禾咖啡 · ¥6.80　不会写入账本';bridge('checkOcr');break
 case 'testFeedback':testFeedback(v==='system');break
 case 'saveFeedback':{let mode=val('feedback');if(setCfg({feedback:mode,seconds:+val('seconds')})){capture();if(native&&mode!=='silent'&&!status.post&&!status.overlay)permit('post')}break}
 case 'power':panel('power','后台运行',hint('微信、支付宝需要开启支付提醒并允许显示详情。页面记账仅在支付结果提供可读信息时工作。',true)+hint('Flyme　耗电和后台 → 手动管理 → 允许后台运行。另在通知管理中检查票夹的悬浮通知或横幅。')+hint('OriginOS　检查自启动、后台高耗电和通知权限。')+hint('若系统限制侧载应用的敏感权限，请先核实应用来源。重启解锁后可在此检查服务状态。')+row('permit','smartphone','应用详情','','app')+row('permit','zap','电池设置','','power'));break
 case 'appearance':appearance();break
 case 'skin':case 'theme':case 'bg':case 'mascot':keepAppearance({[a]:v});break
 case 'removeAvatar':case 'removeWall':{let k=a==='removeAvatar'?'avatar':'wall';keepAppearance({[k]:0});if(native&&!cfg[k])bridge('removePhoto',{type:k});break}
 case 'wallColor':keepAppearance({accent:cfg.wallColor||cfg.accent});break
 case 'photo':pickImage(v,'',b);break
 case 'defaultCurrency':defaultCurrency(b);break
 case 'up':case 'down':{let i=+v,j=i+(a==='up'?-1:1);if(j<0||j>=cfg.order.length)return;[cfg.order[i],cfg.order[j]]=[cfg.order[j],cfg.order[i]];$('#order').innerHTML=orderList();break}
 case 'appicon':if(native)bridge('icon',{style:v});keepAppearance({icon:v});break
 case 'saveAppearance':setCfg(appearancePrefs());closePanel();break
 case 'categories':categories();break
 case 'category':category(v);break
 case 'saveCat':saveCat(v);break
 case 'hidecat':setCfg({hidden:[...new Set([...cfg.hidden,v])]});categories();break
 case 'unhide':setCfg({hidden:cfg.hidden.filter(k=>k!==v)});categories();break
 case 'rules':rules();break
 case 'removeRule':ask('移除商户记忆','不再为「'+v+'」自动使用这条分类规则。',()=>{delete cfg.rules[v];commit([],true);rules()},'移除');break
 case 'newRule':panel('newRule','新建商户规则',field('merchant','商户名称或关键词','','text','例如 XX水利')+pick('cat','支出分类',cats(), '')+hint('后续商户名称包含这段文字时自动归入该分类。建议填写至少 3 个有辨识度的字。'),cap('saveRule','保存'));break
 case 'saveRule':{let merchant=val('merchant');if(!merchant||['__proto__','constructor','prototype'].includes(merchant)||merchant.length<3)return toast('请填写至少 3 个字的商户名称');cfg.rules[merchant]={kind:'out',cat:val('cat'),match:'contains'};commit([],true);rules();break}
 case 'security':security();break
 case 'setPin':case 'cancelPin':panel('pin',a==='setPin'?'应用密码':'停用应用锁',(status.pin?field('old','原密码','','password','','inputmode="numeric"'):'')+(a==='setPin'?field('pin','新密码','','password','6 到 12 位数字','inputmode="numeric"')+field('repeat','确认密码','','password','','inputmode="numeric"'):''),cap('savePin','确认',a));break
 case 'savePin':if(v==='setPin'&&(!/^\d{6,12}$/.test(val('pin'))||val('pin')!==val('repeat')))return toast('两次输入需一致，密码为 6 到 12 位数字');bridge('pin',{old:val('old'),pin:val('pin')});break
 case 'saveSecurity':setCfg({biometric:on('biometric'),relock:parseInt(val('relock'))||0,private:on('private'),hide:on('hide')});closePanel();break
 case 'widget':panel('widget','桌面小组件',pick('widget','显示内容',{today:'今日支出',budget:'剩余预算',recent:'最近一笔',sub:'周期账单倒计时',pet:'伙伴与今日支出',quick:'快速记账'},cfg.widget)+hint('在手机桌面长按空白处，选择小组件中的「票夹」。点右侧加号可以快速记账。'),cap('saveWidget','保存'));break
 case 'saveWidget':setCfg({widget:val('widget')});closePanel();break
 case 'backup':backup();break
 case 'backupFile':case 'restoreFile':case 'remoteFile':panel(a,a==='backupFile'?'本地加密备份':'恢复备份',field('pass','备份密码','','password','至少 8 位')+(a==='backupFile'?field('repeat','再次输入','','password')+hint('请妥善保管密码。换手机后仍可用这个密码恢复，遗忘后无法找回。'):''),cap('startFile',a==='remoteFile'?'读取备份':'选择文件',v));break
 case 'startFile':{let pass=val('pass');if(pass.length<8||activeSheet==='backupFile'&&val('repeat')!==pass)return toast('请检查密码长度和两次输入');if(activeSheet==='remoteFile'){working('下载备份');bridge('davGet',{file:v,pass})}else bridge('pick',{type:activeSheet==='backupFile'?'backup':'restore',pass});break}
 case 'restoreConfirm':bridge('restore');break
 case 'csv':ask('导出明文账单','CSV 不加密，包含交易和金额等个人信息，请保存在可信目录。',()=>{closePanel();bridge('pick',{type:'csv'})},'导出');break
 case 'automation':automation();break
 case 'dir':bridge('pick',{type:'dir'});break
 case 'autoNow':case 'saveAuto':saveAuto(a==='autoNow');break
 case 'davFiles':if(!status.dav)return automation();working('读取远程备份');bridge('davFiles');break
 case 'sync':sync();break
 case 'connect':if(!/^\d{12}$/.test(val('partner')))return toast('请先输入对方配对码');bridge('syncConnect',{id:v,code:val('partner')});break
 case 'mergeSync':bridge('syncMerge',{newest:v==='new'});break
 case 'ai':ai();break
 case 'testAI':prepareAI('test','检查连接');break
 case 'aiEntry':prepareAI('entry');break
 case 'natural':if(val('sentence'))prepareAI('entry',val('sentence'));break
 case 'aiReport':{let rows=rowsFor(month(Date.now()));let g={};for(let r of rows)if(spend(r))g[r.cat]=(g[r.cat]||0)+spend(r);prepareAI('report','本月收入 '+cash(sum(rows,earned),false)+'，净支出 '+cash(sum(rows,spend),false)+'。'+Object.entries(g).map(([k,v])=>k+' '+cash(v,false)).join('，'));break}
 case 'classify':{let r=findRow(v);aiRow=v;prepareAI('classify','名称 '+r.n+'，分类 '+cats(r.kind).join('、'));break}
 case 'askAI':working('等待 AI 回复');bridge('ask',{...requestTarget,type:aiType,text:aiPayload});break
 case 'privacy':panel('privacy','权限与数据说明',hint('账本保存在应用私有空间。备份单独加密，卸载前请主动备份。导入只访问选中的文件。截图中的时间、金额与唯一原账相符时直接补齐商户。支付窗口识图默认关闭。开启后按所选范围在本机补全商户，图像随用随清。另行同意提前识别后，可在通知前读取支付成功窗口，商户和金额最多暂存 5 秒。',true)+hint('未读到页面金额时，已有支出的商户候选只在内存中保留 10 分钟，需你确认。商户识别日志只在本机保留最近 100 条处理记录，可暂停或清空。通知记账可独立记录已完成的后台扣费。银行短信通知默认关闭，开启后只处理默认短信应用的银行交易提醒，不读取收件箱。自动记账不依赖网络。仅主动使用 WebDAV、局域网同步、AI 或 PigHub 时联网。每日猪猪内置 '+piglets.length+' 张 PigHub 图片，可离线使用。点开「今日客串」只向 pighub.top 请求图片，不发送账本内容。局域网同步仅交换账单和删除标记。系统可能限制通知内容、页面可见字段和后台运行。')+hint('如不再使用某项服务，请到对应系统设置中撤销授权。'));break
 case 'about':panel('about','票夹','<div class="receipt-detail">'+pet('mint')+'<h2>票夹</h2><small>4.0.0　·　Android</small></div>'+hint('农历与节气数据由 lunar-javascript 生成。每日猪猪图片来自 PigHub，归原作者所有。图标来自 Lucide、Simple Icons、LobeHub Icons 和 IconLibrary，商标归各权利人所有。离线文字识别使用 PP-OCRv4、PP-OCRv6 Small 与 ONNX Runtime。'));break
 default:if(!providerAction(a,v,b))toast('暂时无法执行此操作')
 }
}

