function sketchOverview(record,time,key,out,inc,review,blocks,all,actions){
 const date=new Date(time),index=all.findIndex(item=>item.id===record?.id)
 const heading='<header class="head"><button class="sketch-day" '+act('jadeDate',day(time))+'><strong>'+short(time)+'</strong>'+week(time)+icon('chevron-down',15)+'</button><div class="actions">'+actions+'</div></header>'
 const target=record?record.future?'subscription':'detail':'add'
 const name=record?(noMerchant(record)?'补充商户':record.n):'记下第一笔'
 const caption=record?(record.future?[planLabel(record),short(time)]:[record.cat,record.channel||record.account,billTime(record)]).filter(value=>value&&value!=='未知账户').join(' · '):'轻触开始记账'
 const stamp=record?(record.future?'待付':kinds[record.kind]):'初见'
 const outline='<svg class="sketch-line" aria-hidden="true" viewBox="0 0 350 300" preserveAspectRatio="none"><path vector-effect="non-scaling-stroke" d="M9 3Q105 1 192 3T339 2Q348 2 347 13L348 147 346 287Q347 298 337 297Q193 295 134 298L11 297Q2 297 3 288L2 182 4 85 3 12Q2 2 14 3Z"/></svg>'
 const picture='<button class="market-cat" '+act('marketCat')+' aria-label="和猫摊主打招呼"><span role="status"></span></button>'
 const face='<button class="sketch-entry" '+act(target,record?.future?record.sub:record?.id)+'><span class="sketch-name">'+(record?logo(record,30):icon('plus',23))+'<strong>'+h(name)+'</strong></span><span class="sketch-sum">'+(record?ticketAmount(record):'<b>＋ 记一笔</b>')+'<i>'+h(stamp)+'</i></span><small>'+h(caption)+'</small></button>'
 const move=(step,enabled)=>'<button '+act('jadeStep',step)+' aria-label="'+(step<0?'上一笔':'下一笔')+'" '+(enabled?'':'disabled')+'>'+icon(step<0?'chevron-left':'chevron-right',18)+'</button>'
 const pager=record?'<div class="pass-nav">'+move(-1,index>0)+'<button '+act('latest')+'>'+(record.id===posted()[0]?.id?'最近一笔':'回到最近')+'</button>'+move(1,index>=0&&index<all.length-1)+'</div>':''
 const card='<div class="pass-deck"><div class="sketch-card">'+picture+face+outline+'</div></div>'+pager
 const total=(action,label,value)=>'<button '+act(action,key)+'><small>'+label+icon('chevron-right',13)+'</small><b>'+cash(value)+'</b></button>'
 const limit=limitOf(key),left=limit-out
 const budget='<button class="line-budget '+(limit&&left<0?'over':'')+'" '+act('budget')+'><span>'+(limit?(left<0?'超预算 ':'预算剩余 ')+cash(Math.abs(left)):'设置预算')+'</span><i><b style="width:'+(limit&&!cfg.hide?clamp(out/limit*100,0,100):0)+'%"></b></i>'+icon('chevron-right',14)+'</button>'
 const monthCard='<div class="journey-month"><div>'+total('toCalendar',date.getMonth()+1+' 月支出',out)+total('searchIncome','收入',inc)+pet()+'</div>'+budget+'</div>'
 const notices=accessBanner()+(review?'<button class="review-note" '+act('review')+'>'+icon('circle-alert',18)+'<span>'+review+' 笔待确认</span>'+icon('chevron-right',15)+'</button>':'')+(!record?'<div class="first-tools">'+cap('capture','开启自动记账')+cap('import','导入账单','','soft')+'</div>':'')
 return '<div class="home sketch-home">'+heading+card+monthCard+notices+cfg.order.map(key=>'<section class="rail-block rail-'+key+'">'+blocks[key]+'</section>').join('')+'</div>'
}
function greetCat(button){
 const words=dark()?['夜宵刚出锅！','给你留了盏灯','明天见，喵～']:['早市开张啦！','小心烫，喵～','最后一笼送你啦！']
 const count=Number(button.dataset.count||0),bubble=button.querySelector('span')
 button.dataset.count=count+1
 bubble.textContent=words[count%words.length]
 if(motionEnabled())bubble.animate([{transform:'translateY(6px) scale(.85)'},{transform:'rotate(-4deg)'}],{duration:210})
 clearTimeout(button.greeting)
 button.greeting=setTimeout(()=>bubble.textContent='',1800)
}
function playPet(button){
 const taps=Number(button.dataset.taps||0)+1
 button.dataset.taps=taps
 if(taps===5&&activeSheet===''){button.dataset.taps=0;dailyPig();return}
 button.classList.toggle('delighted',taps>=3)
 if(motionEnabled()){
  button.classList.remove('bounce');void button.offsetWidth;button.classList.add('bounce')
 }
 clearTimeout(button.rest)
 button.rest=setTimeout(()=>{button.dataset.taps=0;button.classList.remove('delighted','bounce')},1450)
}
