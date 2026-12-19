'use strict'
const $=(s,root=document)=>root.querySelector(s), $$=(s,root=document)=>[...root.querySelectorAll(s)]
const page=$('#page'),bar=$('#bar'),layer=$('#layer'),native=window.Pocket
const h=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))
const icon=(name,size=21,extra='')=>'<svg class="i '+extra+'" width="'+size+'" height="'+size+'" viewBox="0 0 24 24" stroke="currentColor" fill="none" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+(symbols[name]||symbols.circle)+'</svg>'
const act=(a,v='')=>'data-a="'+h(a)+'" data-v="'+h(v)+'"'
const btn=(a,ico,label,v='',cls='')=>'<button type="button" class="'+cls+'" '+act(a,v)+' aria-label="'+h(label)+'">'+icon(ico)+'</button>'
const cap=(a,title,v='',cls='solid')=>'<button type="button" class="'+cls+'" '+act(a,v)+'>'+h(title)+'</button>'
const pad=v=>String(v).padStart(2,'0'), day=t=>{const d=new Date(t);return d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate())}
const month=t=>day(t).slice(0,7),dateOf=s=>new Date(s+'T12:00:00'), today=()=>day(Date.now())
const offset=(d,n)=>{let k=new Date(d);k.setDate(k.getDate()+n);return k}
const short=t=>{let d=new Date(t);return (d.getMonth()+1)+'月'+d.getDate()+'日'}
const week=t=>'周'+'日一二三四五六'[new Date(t).getDay()]
const clock=t=>pad(new Date(t).getHours())+':'+pad(new Date(t).getMinutes())
const billTime=r=>r.timeUnknown?'时间未显示':clock(r.t)
const relative=t=>{let n=Math.round((dateOf(day(t))-dateOf(today()))/86400000);return n===0?'今天':n===1?'明天':n===-1?'昨天':Math.abs(n)+' 天'+(n>0?'后':'前')}
const uid=()=>Array.from(crypto.getRandomValues(new Uint32Array(4)),x=>x.toString(16).padStart(8,'0')).join('')
const clamp=(v,a,b)=>Math.max(a,Math.min(b,v)), cents=n=>Math.round((parseFloat(String(n).replace(/,/g,''))||0)*100)
const money=n=>(Math.abs(n||0)/100).toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2})
const cash=(n,mask=true)=>mask&&cfg.hide?'••••':(n<0?'−':'')+'¥'+money(n)
const amount=(n,sign='',unit='¥')=>{let a=money(n).split('.');return '<span class="amount">'+(cfg.hide?'••••':('<small>'+sign+unit+'</small>'+a[0]+'<small>.'+a[1]+'</small>'))+'</span>'}
const sum=(arr,fn)=>arr.reduce((a,b)=>a+fn(b),0)
const spend=r=>r.kind==='out'?r.amt:r.kind==='refund'?-r.amt:0
const earned=r=>r.kind==='in'?r.amt:0
const kinds={out:'支出',in:'收入',refund:'退款',move:'互转'}
const catDefs={
餐饮:['utensils','#D9653E','正餐,早餐,外卖,夜宵'],饮品:['cup-soda','#B4773C','奶茶,咖啡,零食,酒水'],生鲜:['carrot','#73963E','买菜,水果,肉蛋奶,粮油'],出行:['train-front','#4787BC','地铁,公交,打车,火车,机票'],爱车:['car-front','#287997','加油,停车,保养,充电'],居家:['house','#AF705C','房租,水电,燃气,维修'],购物:['shopping-bag','#E0637D','日用品,清洁,杂货'],美护:['flower-2','#D26498','衣鞋,理发,美妆'],快递:['package','#B77931','寄件,运费,搬家'],通讯:['signal','#3E80D6','话费,宽带,流量'],数码:['laptop','#465B79','电脑,手机,配件,外设'],AI:['sparkles','#825CBB','会员,工具'],API:['code-xml','#5969BA',''],魔法:['wand-sparkles','#8E63BD',''],Steam:['gamepad-2','#324A6E','游戏,DLC,道具'],软件:['blocks','#3B8B9A','授权,云服务,域名'],娱乐:['clapperboard','#C97747','游戏,影音,演出,运动'],医疗:['heart-pulse','#DB5C64','药品,门诊,体检'],人情:['gift','#CB545C','礼物,随礼,红包'],学习:['book-open','#577C67','课程,书籍,办公'],旅行:['plane','#4692A6','住宿,门票,度假'],其他:['shapes','#758288',''],
工资:['briefcase-business','#2D967E',''],奖金:['gem','#C78438',''],副业:['laptop','#5086B7',''],经营:['store','#368C81',''],投资:['trending-up','#BE7B41',''],红包:['gift','#D96352',''],闲置:['recycle','#4D976E',''],其他收入:['coins','#59967B',''],互转:['arrow-left-right','#5583BA',''],未分类:['shapes','#83838A','']}
const builtOut=Object.keys(catDefs).slice(0,22),builtIn=Object.keys(catDefs).slice(22,30)
const def={theme:'auto',defaultCurrency:'CNY',doubleOcr:true,showFortune:true,draws:{},accent:'#256BD3',bg:'clay',user:'',budget:0,limits:{},carry:false,alerts:true,accounts:[{n:'微信',initial:0},{n:'支付宝',initial:0},{n:'银行卡',initial:0},{n:'现金',initial:0}],custom:{},hidden:[],rules:{},subs:[],feedback:'mini',seconds:4,listen:true,access:true,mascot:'mint',motion:1,haptic:1,sound:false,wall:0,blur:12,shade:56,order:['accounts','recent','subs'],widget:'today',wxAccount:'未知账户',aliAccount:'未知账户'}
const logos=[
['qqmusic',/qq\s*(?:音乐|music)|豪华绿钻|绿钻(?:贵族|会员)|腾讯音乐/i,'QQ音乐','', '.png'],
['pinduoduo',/拼多多|多多买菜|上海寻梦信息技术|pinduoduo|\bpdd\b/i,'拼多多','', '.png'],
['taobao',/淘宝|taobao/i,'淘宝','#ff5000'],
['jingdong',/京东|北京京东世纪贸易|\bjd(?:\.com)?\b|jingdong/i,'京东','', '.png'],
['railway12306',/中国铁路|铁路客票|(?:^|铁路|[\s·-])12306(?![a-z\d])/i,'铁路12306','', '.png'],
['didi',/滴滴出行|滴滴打车|滴滴|didi/i,'滴滴','', '.png'],
['meituan',/美团|meituan/i,'美团','', '.png'],
['eleme',/饿了么|eleme/i,'饿了么','', '.png'],
['neteasemusic',/网易云音乐|网易云黑胶|网易云$|netease\s*(?:cloud\s*)?music/i,'网易云音乐','', '.png'],
['tencentvideo',/腾讯视频|tencent\s*video/i,'腾讯视频','', '.png'],
['iqiyi',/爱奇艺|iqiyi/i,'爱奇艺','', '.png'],
['youku',/优酷|youku/i,'优酷','', '.png'],
['rednote',/小红书|xhs|rednote/i,'小红书','', '.png'],
['amap',/高德地图|高德打车|高德|amap/i,'高德地图','', '.png'],
['ctrip',/携程|ctrip/i,'携程','', '.png'],
['goofish',/闲鱼|goofish|xianyu/i,'闲鱼','', '.png'],
['qunar',/去哪儿|qunar/i,'去哪儿','', '.png'],
['tongcheng',/同程(?:旅行|旅游|艺龙)|tongcheng/i,'同程旅行','', '.png'],
['baidumap',/百度地图|baidu\s*map/i,'百度地图','', '.png'],
['baidunetdisk',/百度网盘|baidu\s*netdisk/i,'百度网盘','', '.png'],
['dingdong',/叮咚买菜/i,'叮咚买菜','', '.png'],
['xiaoxiang',/小象超市/i,'小象超市','', '.png'],
['sams',/山姆会员|山姆超市|sam['’]?s\s*club/i,'山姆会员店','', '.png'],
['sfexpress',/顺丰|sf\s*express/i,'顺丰','', '.png'],
['luckin',/瑞幸|luckin/i,'瑞幸','', '.png'],
['mcdonalds',/麦当劳|mcdonald/i,'麦当劳','', '.png'],
['freshippo',/盒马|freshippo/i,'盒马','', '.png'],
['dewu',/得物|毒鞋|dewu/i,'得物','', '.png'],
['cainiao',/菜鸟驿站|菜鸟|cainiao/i,'菜鸟','', '.png'],
['fliggy',/飞猪|fliggy/i,'飞猪','', '.png'],
['qq',/qq(?:钱包|浏览器)?\b/i,'QQ','', '.png'],
['sodamusic',/汽水音乐|soda\s*music/i,'汽水音乐','', '.png'],
['starbucks',/星巴克|starbucks/i,'星巴克','', '.png'],
['douban',/豆瓣|douban/i,'豆瓣','', '.png'],
['dianping',/大众点评|dianping/i,'大众点评','', '.png'],
['damai',/大麦(?:网|票务|演出|$)|damai/i,'大麦','', '.png'],
['maoyan',/猫眼|maoyan/i,'猫眼','', '.png'],
['mango',/芒果tv|芒果视频|mango\s*tv/i,'芒果TV','', '.png'],
['wps',/wps/i,'WPS','', '.png'],
['himalaya',/喜马拉雅|himalaya/i,'喜马拉雅','', '.png'],
['kuaishou',/快手|kuaishou/i,'快手','', '.png'],
['tiktok',/抖音|tiktok/i,'抖音','', '.png'],
['google-app',/google\s*(play|one|商店)|谷歌商店|^google$/i,'Google','', '.png'],
['paypal',/pay\s*pal|贝宝支付/i,'PayPal','#003087'],
['chinatelecom',/中国电信|电信(?:营业厅|宽带|话费|充值)|china ?telecom/i,'中国电信'],
['chinamobile',/中国移动|移动(?:营业厅|宽带|话费|充值)|china ?mobile/i,'中国移动'],
['chinaunicom',/中国联通|联通(?:营业厅|宽带|话费|充值)|china ?unicom/i,'中国联通'],
['claude-color',/claude|anthropic|克劳德/i,'Claude'],['openai',/chatgpt|openai|gpt[- ]?\d/i,'ChatGPT'],['gemini-color',/gemini|谷歌.*ai/i,'Gemini'],['deepseek-color',/deepseek|深度求索/i,'DeepSeek'],['kimi-color',/kimi|月之暗面/i,'Kimi'],['qwen-color',/qwen|通义|千问/i,'千问'],['doubao-color',/豆包|doubao/i,'豆包'],['grok',/grok/i,'Grok'],['midjourney',/midjourney/i,'Midjourney'],['copilot-color',/copilot/i,'Copilot'],['perplexity-color',/perplexity/i,'Perplexity'],['cursor',/cursor/i,'Cursor'],['openrouter',/openrouter/i,'OpenRouter'],['steam',/steam|valve/i,'Steam'],['spotify',/spotify/i,'Spotify','#16BF63'],['github',/github/i,'GitHub'],['youtube',/youtube/i,'YouTube','#F00'],['bilibili',/哔哩|bilibili/i,'哔哩哔哩','#F0648C'],['wechat',/微信|weixin/i,'微信','#11AD59'],['alipay',/支付宝/i,'支付宝','#1874E8'],['icloud',/icloud/i,'iCloud','#3CB0F3'],['apple',/apple|苹果/i,'Apple'],['cloudflare',/cloudflare/i,'Cloudflare','#F87A22'],['netflix',/netflix|奈飞/i,'Netflix','#E50914'],['x',/^x$|^x 订阅|twitter/i,'X'],['notion',/notion/i,'Notion']]
const mascots={mint:['薄荷','#A3F1D1','#36B992'],peach:['桃桃','#FFD1D6','#F27991'],pudding:['布丁','#FFE794','#EBA842'],star:['星辉','#C1C6FF','#7B7CCD'],aqua:['泡泡','#AEEFFF','#4FA7D9'],ash:['困困','#C7D4E9','#768CAB']}
let data=[],cfg={...def},status={},tab=0,selected=today(),pivot=today(),currentId='',filter='',viewYear=false,activeSheet='',pendingAction='',toastTimer=0,backStack=[],editing=null,selection=new Set(),incoming=[],focusDay='',range='month',modalContext=null
function bridge(op,args={}){
 if(!native){
  if(['pick','permission','sync','auto','runBackup','ask','setAI','pin','icon','davFiles','restore','davGet'].includes(op))throw new Error('此功能需要 Android 安装版')
  return {}
 }
 try{const r=JSON.parse(native.call(op,JSON.stringify(args))||'{}');if(r.error)throw new Error(r.error);return r}catch(e){throw new Error(e.message||'操作未完成')}
}
function load(){
 let snap=native?bridge('read'):JSON.parse(sessionStorage.getItem('piaojia-preview')||'{}')
 data=(snap.rows||[]).filter(r=>!r.deleted).sort((a,b)=>b.t-a.t)
 cfg={...JSON.parse(JSON.stringify(def)),...snap.cfg};status=snap.status||{}
}
function commit(rows=[],prefs=false){
 try{
 if(native)bridge('update',{rows,...(prefs?{cfg}:{})})
 else{let map=new Map(data.map(r=>[r.id,r]));rows.forEach(r=>map.set(r.id,{...r,updated:Date.now()}));sessionStorage.setItem('piaojia-preview',JSON.stringify({rows:[...map.values()].filter(r=>!r.deleted),cfg}))}
 load();return true
 }catch(e){toast(e.message);return false}
}
function setCfg(o,repaint=true){const old=cfg;cfg={...cfg,...o};if(!commit([],true)){cfg=old;return false}theme();if(repaint)draw();return true}
function toast(msg,action='',label='',v='',ms=2600){
 const t=$('#toast');t.innerHTML='<span>'+h(msg)+'</span>'+(action?cap(action,label,v,'text'): '');t.className='show';clearTimeout(toastTimer);toastTimer=setTimeout(()=>t.className='',ms)
}
function getCat(k){return cfg.custom[k]||catDefs[k]||catDefs['未分类']}
function cats(kind='out'){return [...new Set([...(kind==='in'?builtIn:builtOut),...Object.keys(cfg.custom).filter(k=>(cfg.custom[k][3]||'out')===(kind==='in'?'in':'out'))])].filter(k=>!cfg.hidden.includes(k))}
function normalizeRuleName(name){return String(name||'').normalize('NFKC').toLowerCase().replace(/[\s（）()·\-_.]/g,'')}
function merchantRule(name,kind='out'){
 const direct=cfg.rules?.[name]
 if(direct&&direct.kind===kind)return direct
 const target=normalizeRuleName(name)
 if(target.length<3)return null
 return Object.entries(cfg.rules||{}).map(([key,rule])=>({key,rule,norm:normalizeRuleName(key)}))
  .filter(item=>item.rule?.kind===kind&&item.norm.length>=3&&(target===item.norm||target.includes(item.norm)))
  .sort((a,b)=>b.norm.length-a.norm.length)[0]?.rule||null
}
function autoCat(name,kind='out'){
 let rule=merchantRule(name,kind);if(rule)return rule.cat
 if(kind==='move')return '互转'
 if(kind==='in')return /工资/.test(name)?'工资':/红包/.test(name)?'红包':'未分类'
 for(let [k,r] of [['API',/api|openrouter|硅基流动/i],['AI',/claude|chatgpt|openai|gemini|kimi|deepseek|深度求索|智谱|\bglm\b|grok|豆包|通义|千问|midjourney/i],['Steam',/steam|valve/i],['饮品',/蜜雪|奶茶|星巴克|咖啡|瑞幸|喜茶|茶姬|古茗|茶百道/],['餐饮',/肯德基|麦当劳|餐|饭店|火锅|烧烤|烤腿|汉堡|外卖|小吃|粥|面馆|包子|馄饨|粉店|食堂/],['出行',/滴滴|公交|地铁|打车|铁路|12306/],['快递',/顺丰|快递|圆通|中通/],['购物',/京东|淘宝|拼多多|售货机|便利店|百货|超市/],['医疗',/药店|药房|医院/],['娱乐',/游戏|哔哩|音乐|影院/],['软件',/github|cloudflare|icloud|域名/i],['通讯',/电信|话费|联通|中国移动|宽带|流量包/],['居家',/房租|电费|水费|燃气|物业费|自来水|国家电网|南方电网/]])if(r.test(name))return k
 return '未分类'
}
const logoById=new Map(logos.map(entry=>[entry[0],entry]))
function logoId(id){return id==='meituan-takeaway'?'meituan':id==='jd-takeaway'?'jingdong':id}
function merchantLogo(name,manual){
 if(manual)return logoById.get(logoId(manual))
 if(!name)return
 const merchant=String(name).normalize('NFKC').trim().replace(/([\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff])/g,'$1')
 return logos.find(([,pattern])=>pattern.test(merchant))
}
function brandAsset(file){return 'brands/'+file}
function logo(r,size=42){
 let [i,c]=getCat(r.cat);if(r.preset)i=planIcon(r)||i;const meta=merchantLogo(r.n,r.logo)
 let body=''
 if(meta){
  const url=brandAsset(meta[0]+(meta[4]||(meta[0].startsWith('china')?'.png':'.svg')))
  body=meta[3]?'<i style="background:'+meta[3]+';-webkit-mask:url('+url+') center/contain no-repeat"></i>':'<img alt="" src="'+url+'">'
 }
 else if(r.cat==='饮品'||/蜜雪冰城/.test(r.n))body=milk()
 else body='<b>'+icon(i,Math.round(size*.49))+'</b>'
 const mark='<span class="logo '+(meta?meta[4]||meta[0].startsWith('china')?'brand carrier':'brand':'')+'" style="--sz:'+size+'px;--cc:'+c+'">'+body+'</span>'
 return pigMark(r,mark)
}
function milk(){return '<span class="milk"><i></i><b></b><em></em></span>'}
function pet(which=cfg.mascot){
 if(which==='off')return ''
 if(which==='pig')return pigPet()
 if(which==='auto')which=dark()?'ash':Object.keys(mascots)[new Date().getDay()%5]
 let m=mascots[which]||mascots.mint
 return '<button class="pet '+which+'" '+act('pet')+' style="--p:'+m[1]+';--q:'+m[2]+'" aria-label="'+m[0]+'"><i><b></b><em></em><s></s></i></button>'
}
function dark(){return cfg.theme==='dark'||cfg.theme==='auto'&&(status.dark??matchMedia('(prefers-color-scheme:dark)').matches)}
function theme(){
 document.body.classList.toggle('night',dark());document.body.classList.toggle('still',!+cfg.motion);document.body.dataset.bg=cfg.bg;document.body.dataset.skin=cfg.skin||'ticket'
 const st=document.documentElement.style;st.setProperty('--accent',dark()&&cfg.accent===def.accent?'#8CB9FF':cfg.accent);st.setProperty('--motion',String(cfg.motion||.01))
 document.body.classList.toggle('has-wall',!!cfg.wall);let w=$('#wall');w.style.backgroundImage=cfg.wall?'url("media/wall?v='+Number(cfg.wall)+'")':'none';w.style.filter='blur('+cfg.blur+'px)';w.style.opacity=cfg.wall?(100-cfg.shade)/100:0
 if(native)bridge('bars',{dark:dark()||cfg.skin==='jade'||tab===0&&cfg.skin==='express'||tab<2&&!['silk','letter','express','sketch'].includes(cfg.skin),private:!!cfg.private,secret:activeSheet==='ai'})
}
function posted(){return data.filter(r=>r.state!=='review')}
function rowsFor(key){return posted().filter(r=>day(r.t).startsWith(key))}
function balance(a){return a.initial+sum(posted(),r=>(r.account===a.n?(r.kind==='out'||r.kind==='move'?-r.amt:r.amt):0)+(r.kind==='move'&&r.to===a.n?r.amt:0))}
function limitOf(key){
 if(!cfg.carry||!cfg.budget)return cfg.budget
 const d=dateOf(key+'-01');d.setMonth(d.getMonth()-1)
 return cfg.budget+Math.max(0,cfg.budget-sum(rowsFor(month(d)),spend))
}
function styleMoney(el){if(!el)return;const n=el.textContent.length;if(n>10)el.style.fontSize=(el.closest('.account')?Math.max(12,Math.min(20,178/n)):Math.max(15,Math.min(25,292/n)))+'px'}


