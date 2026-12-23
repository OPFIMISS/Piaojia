// Stable ids preserve the 3.3 diary and receipt decorations. Edit tools/pighub-catalog.json
// and run tools/update-pighub-catalog.mjs when adding or replacing a sticker.
const piglets=PIGLET_CATALOG;
const pigPhotos=piglets.map((_,index)=>pad(index)+'.webp').map(file=>'pighub/'+file)
function pigIndex(k){return Number.isInteger(k)&&k>=0&&k<piglets.length}
function pigToday(){return cfg.pigDiary?.days?.[today()]}
function pigFound(){return piglets.map((_,i)=>i).filter(i=>cfg.pigDiary?.found?.[i])}
function sticker(index,cls=''){
 if(!pigIndex(index))return ''
 return '<span class="pig-art '+cls+'" aria-hidden="true"><img src="'+pigPhotos[index]+'" alt="" loading="lazy" decoding="async"></span>'
}
function pigPet(){
 const index=pigToday()
 return '<button class="pet pig-pet" '+act('dailyPig')+' aria-label="每日猪猪 · '+(piglets[index]?.[0]||'拆开今日贴纸')+'">'+sticker(pigIndex(index)?index:4)+'</button>'
}
function pigWallet(){
 const k=pigToday()
 return '<button class="row pig-wallet" '+act('dailyPig')+'>'+sticker(pigIndex(k)?k:4)+
  '<span class="row-title">每日猪猪</span><span class="value">'+(pigIndex(k)?piglets[k][0]:'今日待拆')+'</span>'+icon('chevron-right',16,'arrow')+'</button>'
}
function pigTools(index){
 const was=cfg.mascot==='pig'
 return '<div class="pig-tools">'+cap('pigPin',was?'换回原伙伴':'设为首页伙伴','','soft')+cap('pigTickets','贴到小票',index,'soft')+cap('pigSave','保存卡片',index,'soft')+cap('pigShare','分享卡片',index)+'</div>'
}
function pigPicture(index,date){
 const pig=piglets[index]
 const expand=pig[0].startsWith('好结局·')?cap('readEnding','放大看',index,'text'):''
 return '<article class="pig-print" data-sticker="'+index+'"><header><span>PigHub　/　'+pad(index+1)+'</span><time>'+h(date.replaceAll('-','.'))+'</time></header>'+
  '<button class="pig-portrait" '+act('patPig',index)+' aria-label="摸摸'+pig[0]+'">'+sticker(index)+'</button>'+
  '<h3>'+pig[0]+'</h3><p aria-live="polite">'+pig[1]+'</p>'+expand+'</article>'
}
function dailyPig(animate=false){
 const index=pigToday(),drawn=pigIndex(index),date=today()
 const envelope='<button class="pig-envelope" '+act('drawPig')+' aria-label="拆开今日贴纸">'+
  '<time>'+short(Date.now())+'　'+week(Date.now())+'</time>'+sticker(4,'pig-peek')+
  '<span class="pig-pocket"><b>给今天的你</b><small>每日猪猪</small></span></button>'
 const guest='<div id="pig-guest"></div>'
 panel('dailyPig','每日猪猪','<div class="pig-desk" data-date="'+date+'">'+
  (drawn?pigPicture(index,date):envelope)+'</div>'+guest,drawn?pigTools(index):cap('drawPig','拆开今日贴纸'),false,cap('pigBook','贴纸簿','','text'))
 $('.panel',layer).classList.add('pig-panel')
 paintGuest()
 if(animate)animatePigPrint()
}
function animatePigPrint(){
 const print=$('.pig-print',layer)
 if(!print||!motionEnabled())return
 print.animate([{opacity:0,transform:'translateY(18px) rotate(-4deg) scale(.98)'},{opacity:1,transform:'translateY(-4px) rotate(1deg) scale(1)',offset:.72},{transform:'none'}],{duration:430,easing:'cubic-bezier(.21,.89,.31,1.06)'})
}
function drawPig(){
 if(pigIndex(pigToday()))return dailyPig()
 const date=today(),old=cfg.pigDiary||{},found={...old.found}
 const days=Object.fromEntries(Object.entries(old.days||{}).filter(([d,k])=>d>=day(offset(dateOf(date),-29))&&d<date&&pigIndex(k)))
 const recent=new Set(Object.keys(days).sort().slice(-3).map(d=>days[d]))
 const all=piglets.map((_,i)=>i)
 let options=all.filter(i=>!found[i])
 if(!options.length)options=all.filter(i=>!recent.has(i))
 const index=options[crypto.getRandomValues(new Uint32Array(1))[0]%options.length]
 days[date]=index
 if(!found[index])found[index]=date
 if(setCfg({pigDiary:{days,found}}))dailyPig(true)
}
function patPig(button,index){
 const scene=button.closest('.pig-print')
 if(!scene||!pigIndex(index))return
 const count=Number(button.dataset.count||0)+1
 button.dataset.count=count
 $('p',scene).textContent=piglets[index][1+count%3]
 if(!motionEnabled())return
 const heart=document.createElement('span')
 heart.className='pig-heart';heart.innerHTML=icon('heart',22);heart.setAttribute('aria-hidden','true')
 heart.style.left=(count%2?72:19)+'%';button.append(heart)
 const blink=heart.animate([{opacity:0,transform:'translateY(10px)'},{opacity:1,offset:.22},{opacity:0,transform:'translateY(-26px) rotate(13deg)'}],{duration:650})
 blink.onfinish=blink.oncancel=()=>heart.remove()
}
let pigBookPage=0,pigBookFilter='found'
function pigBook(){
 const found=pigFound()
 if(activeSheet==='dailyPig'){
  pigBookPage=0
  pigBookFilter=found.length?'found':'all'
 }
 const endings=pigBookFilter==='endings'
 const pool=pigBookFilter==='found'?found.sort((first,second)=>String(cfg.pigDiary.found[second]).localeCompare(String(cfg.pigDiary.found[first]))):piglets.map((_,index)=>index).filter(i=>!endings||piglets[i][0].startsWith('好结局·'))
 const pageSize=32,pages=Math.max(1,Math.ceil(pool.length/pageSize))
 pigBookPage=clamp(pigBookPage,0,pages-1)
 const visible=pool.slice(pigBookPage*pageSize,(pigBookPage+1)*pageSize)
 const stamps=visible.map(index=>{const name=piglets[index][0];return found.includes(index)?
  '<button '+act('viewPig',index)+'>'+sticker(index)+'<b>'+name+'</b></button>':
  '<div class="pig-locked"><span>'+pad(index+1)+'</span><small>待发现</small></div>'}).join('')
 const dates=Object.entries(cfg.pigDiary?.days||{}).filter(([date,k])=>pigIndex(k)&&date>=day(offset(Date.now(),-29))&&date<=today()).sort(([a],[b])=>b.localeCompare(a))
 const history=dates.map(([date,k])=>'<button '+act('viewPig',k)+' class="row">'+sticker(k)+'<span class="row-title">'+piglets[k][0]+'</span><span class="value">'+short(dateOf(date))+'　'+week(dateOf(date))+'</span>'+icon('chevron-right',16)+'</button>').join('')
 const turn=(step,label,arrow)=>'<button '+act('pigPage',pigBookPage+step)+' aria-label="'+label+'" '+(pigBookPage+step<0||pigBookPage+step>=pages?'disabled':'')+'>'+icon(arrow,18)+'</button>'
 const pager=pages>1?'<div class="pig-pages">'+turn(-1,'上一页','chevron-left')+'<span aria-live="polite">'+(pigBookPage+1)+' / '+pages+'</span>'+turn(1,'下一页','chevron-right')+'</div>':''
 const controls='<div class="pig-book-controls">'+cap('pigBookFilter','全部','all',pigBookFilter==='all'?'on':'soft')+cap('pigBookFilter','已收集','found',pigBookFilter==='found'?'on':'soft')+cap('pigBookFilter','好结局','endings',endings?'on':'soft')+pager+'</div>'
 const shelf=stamps?'<div class="pig-shelf">'+stamps+'</div>':empty('heart','拆开今日贴纸，遇见第一只猪猪')
 panel('pigBook','贴纸簿','<div class="pig-count"><b>'+(endings?'好结局':found.length===piglets.length?'全员到齐':'初见的猪猪')+'</b><span>'+(endings?pool.filter(i=>found.includes(i)).length:found.length)+' / '+(endings?pool.length:piglets.length)+'</span></div>'+controls+shelf+
  (history?section('近 30 天')+'<div class="rows pig-history">'+history+'</div>':''),pigIndex(pigToday())?'':cap('drawPig','拆开今日贴纸'),true,'','dailyPig')
}
let viewedPig=-1
function viewPig(index){
 if(!pigIndex(index)||!pigFound().includes(index))return pigBook()
 viewedPig=index
 panel('viewPig','初见这天','<div class="pig-desk">'+pigPicture(index,String(cfg.pigDiary.found[index]))+'</div>',cap('pigSave','保存卡片',index,'soft')+cap('pigShare','分享卡片',index)+cap('pigTickets','贴到小票',index,'soft'),false,'','pigBook')
 $('.panel',layer).classList.add('pig-panel')
 animatePigPrint()
}
function pinPig(){
 const remove=cfg.mascot==='pig'
 if(setCfg(remove?{mascot:cfg.beforePig||'mint'}:{mascot:'pig',beforePig:cfg.mascot})){
  dailyPig();toast(remove?'已换回原伙伴':'今日猪猪已坐到首页')
 }
}
function pigMark(r,body){
 const k=cfg.pigStamps?.[r.id]
 if(!r.id||!pigIndex(k))return body
 return '<span class="stamped-logo">'+body+sticker(k,'pig-mark')+'</span>'
}
let stampPick=null
function pigTickets(index){
 if(!pigFound().includes(index))return
 stampPick={index,from:activeSheet}
 const recent=posted().filter(r=>!r.future&&day(r.t)>=day(offset(Date.now(),-6))&&day(r.t)<=today())
 const items=recent.map(r=>'<button class="row stamp-row" '+act('stampBill',r.id)+'>'+logo(r,37)+'<span class="row-title">'+
  h(noMerchant(r)?'商户待补充':r.n)+'<small>'+short(r.t)+' · '+billTime(r)+'</small></span><span class="value">'+h(cash(r.amt))+'</span>'+
  (cfg.pigStamps?.[r.id]===index?icon('check',18):icon('plus',18))+'</button>').join('')
 panel('pigTickets','贴到小票','<div class="stamp-hint">'+sticker(index)+'<b>'+piglets[index][0]+'</b><small>近 7 天</small></div>'+
  (items?'<div class="rows">'+items+'</div>':empty('receipt-text','还没有近期小票')),'',true,'','backToPig')
}
function backToPig(){if(stampPick?.from==='viewPig')viewPig(viewedPig);else dailyPig()}
function pigCardData(index,caption=''){
 return new Promise((resolve,reject)=>{
  if(!pigIndex(index)){reject(new Error('贴纸不存在'));return}
  const image=new Image()
  image.onload=()=>{
   try{
    const canvas=document.createElement('canvas'),ctx=canvas.getContext('2d')
    canvas.width=720;canvas.height=930
    ctx.fillStyle='#fffaf0';ctx.fillRect(0,0,canvas.width,canvas.height)
    ctx.strokeStyle='#ead4b7';ctx.lineWidth=3;ctx.strokeRect(24,24,672,882)
    ctx.strokeStyle='#ead4b733';ctx.lineWidth=1
    for(let x=48;x<696;x+=24){ctx.beginPath();ctx.moveTo(x,24);ctx.lineTo(x,906);ctx.stroke()}
    for(let y=48;y<906;y+=24){ctx.beginPath();ctx.moveTo(24,y);ctx.lineTo(696,y);ctx.stroke()}
    ctx.fillStyle='#c36a46';ctx.font='600 24px sans-serif';ctx.fillText('PigHub　/　'+pad(index+1),52,66)
    ctx.textAlign='right';ctx.fillText(String(cfg.pigDiary?.found?.[index]||today()).replaceAll('-','.'),668,66);ctx.textAlign='left'
    ctx.fillStyle='#eab75b99';ctx.save();ctx.translate(319,32);ctx.rotate(-.07);ctx.fillRect(0,0,82,25);ctx.restore()
    const box={x:120,y:105,w:480,h:480},ratio=Math.min(box.w/image.naturalWidth,box.h/image.naturalHeight)
    const iw=image.naturalWidth*ratio,ih=image.naturalHeight*ratio
    ctx.drawImage(image,box.x+(box.w-iw)/2,box.y+(box.h-ih)/2,iw,ih)
    ctx.fillStyle='#503125';ctx.textAlign='center';ctx.font='700 38px PJSerif, serif';ctx.fillText(piglets[index][0],360,655)
    ctx.strokeStyle='#d6b69c';ctx.setLineDash([5,6]);ctx.beginPath();ctx.moveTo(62,692);ctx.lineTo(658,692);ctx.stroke();ctx.setLineDash([])
    ctx.font='24px PJSerif, serif';ctx.fillStyle='#694b3d'
    const text=caption||piglets[index][1],words=Array.from(text);let line='',lines=[]
    for(const char of words){const next=line+char;if(ctx.measureText(next).width>580&&line){lines.push(line);line=char}else line=next}
    if(line)lines.push(line);lines.slice(0,3).forEach((row,i)=>ctx.fillText(row,360,747+i*38))
    ctx.textAlign='left';resolve(canvas.toDataURL('image/png'))
   }catch(error){reject(error)}
  }
  image.onerror=()=>reject(new Error('贴纸图片读取失败'))
  image.src=pigPhotos[index]
 })
}
function pigExport(index,mode){
 if(!pigIndex(index))return
 const print=$('.pig-print',layer),caption=print?.dataset.sticker===String(index)?$('p',print)?.textContent||'':''
 pigCardData(index,caption).then(data=>{
  if(native){const result=bridge(mode,{data,title:piglets[index][0]});if(mode==='savePig'&&result.saved)toast('已保存到图片');else if(mode==='sharePig'&&result.started)toast('已打开分享面板');return}
  const file='票夹-每日猪猪-'+piglets[index][0]+'.png',link=document.createElement('a');link.href=data;link.download=file;link.click();toast(mode==='savePig'?'已保存卡片':'已生成卡片')
 }).catch(error=>toast(error.message||'卡片生成失败'))
}
function stampBill(id,remove=false){
 const row=findRow(id),k=stampPick?.index
 if(!row||row.state==='review'||row.future||(!remove&&!pigFound().includes(k)))return toast('小票已变更')
 const stamps={...cfg.pigStamps}
 if(remove)delete stamps[id];else stamps[id]=k
 if(!setCfg({pigStamps:stamps}))return
 stampPick=null
 detail(id);toast(remove?'已取下贴纸':'小票已贴好')
}
function stampRow(r){
 const k=cfg.pigStamps?.[r.id]
 return pigIndex(k)?'<button class="row stamp-row" '+act('unstampBill',r.id)+'>'+sticker(k)+'<span class="row-title">'+piglets[k][0]+'</span><span class="value">取下贴纸</span>'+icon('x',16)+'</button>':''
}
let guest=null,guestLoading=false,guestFailed=false
function paintGuest(){
 const box=$('#pig-guest',layer)
 if(!box)return
 const site='<button class="guest-link" '+act('pigSite')+'>PigHub '+icon('arrow-up-right',15)+'</button>'
 if(guest?.day===today()){
  box.innerHTML='<div class="guest-strip"><button class="guest-preview" '+act('seePigGuest')+'><img src="'+guest.src+'" alt=""><span><b>'+h(guest.name)+'</b><small>今日客串 · 查看大图</small></span></button>'+site+'</div>'
  return
 }
 const note=!native?'在线客串请使用安装版':guestLoading?'正在取图…':guestFailed?'暂时没连上，点此重试':'点开才联网，仅请求一张猪猪图'
 box.innerHTML='<div class="guest-strip"><button class="guest-preview" '+act('getPigGuest')+(!native||guestLoading?' disabled':'')+'>'+icon('images',21)+'<span><b>今日客串</b><small aria-live="polite">'+note+'</small></span></button>'+site+'</div>'
}
function getPigGuest(){
 if(!native||guestLoading)return
 if(guest?.day===today())return seePigGuest()
 guestLoading=!!bridge('pigGuest').started;guestFailed=!guestLoading
 paintGuest()
}
function guestArrived(d){
 guestLoading=false
 guest=d?.day===today()&&/^data:image\/png;base64,[A-Za-z0-9+/]+=*$/.test(d.src)?d:null
 guestFailed=!guest
 if(activeSheet==='dailyPig')paintGuest()
}
function seePigGuest(){
 if(guest?.day!==today())return dailyPig()
 panel('seePigGuest','今日客串','<figure class="guest-full"><img alt="'+h(guest.name)+'" src="'+guest.src+'"><figcaption>'+h(guest.name)+'</figcaption></figure>',cap('pigSite','在浏览器打开 PigHub'),false,'','dailyPig')
}
function pigAction(a,v,b){
 switch(a){
 case 'dailyPig':dailyPig();break
 case 'drawPig':drawPig();break
 case 'pigBook':pigBook();break
 case 'pigBookFilter':pigBookFilter=v;pigBookPage=0;pigBook();break
 case 'pigPage':pigBookPage=+v;pigBook();break
 case 'viewPig':viewPig(+v);break
 case 'readEnding':{
  const index=+v
  if(!pigFound().includes(index))break
  panel('readEnding',piglets[index][0],'<figure class="guest-full"><img alt="'+piglets[index][0]+'" src="'+pigPhotos[index]+'"></figure>','',false,'',activeSheet==='viewPig'?'returnEnding':'dailyPig')
  break
 }
 case 'returnEnding':viewPig(viewedPig);break
 case 'patPig':patPig(b,+v);break
 case 'pigPin':pinPig();break
 case 'pigTickets':pigTickets(+v);break
 case 'pigSave':pigExport(+v,'savePig');break
 case 'pigShare':pigExport(+v,'sharePig');break
 case 'backToPig':backToPig();break
 case 'stampBill':stampBill(v);break
 case 'unstampBill':stampBill(v,true);break
 case 'getPigGuest':getPigGuest();break
 case 'seePigGuest':seePigGuest();break
 case 'pigSite':if(native)bridge('pigSite');else window.open('https://pighub.top/#/','_blank','noopener,noreferrer');break
 default:return false
 }
 return true
}
