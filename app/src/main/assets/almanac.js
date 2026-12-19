// Calculations use civil dates. No network, device timezone offset or midnight math.
const solarTerms='小寒 大寒 立春 雨水 惊蛰 春分 清明 谷雨 立夏 小满 芒种 夏至 小暑 大暑 立秋 处暑 白露 秋分 寒露 霜降 立冬 小雪 大雪 冬至'.split(' ')
const solarDays={'1-1':'元旦','3-8':'妇女节','3-12':'植树节','5-1':'劳动节','5-4':'青年节','6-1':'儿童节','8-1':'建军节','9-10':'教师节','10-1':'国庆节'}
const lunarDays={'1-1':'春节','1-15':'元宵节','2-2':'龙抬头','5-5':'端午节','7-7':'七夕','7-15':'中元节','8-15':'中秋节','9-9':'重阳节','12-8':'腊八节'}
function cycleName(index){
 return '甲乙丙丁戊己庚辛壬癸'[index%10]+'子丑寅卯辰巳午未申酉戌亥'[index%12]
}
function lunarInfo(time){
 const date=new Date(time),y=date.getFullYear(),m=date.getMonth(),d=date.getDate()
 if(!Number.isFinite(+date)||y<1901||y>2100)return null
 const ordinal=(Date.UTC(y,m,d)-Date.UTC(y,0,1))/86400000
 const [start,,,terms,monthBase,dayBase]=almanacYears[y-1900]
 const year=ordinal<start?y-1:y
 const [spring,leap,long]=almanacYears[year-1900]
 let n=(Date.UTC(y,m,d)-Date.UTC(year,0,1))/86400000-spring,i=0
 const length=i=>29+((long>>i)&1)
 while(n>=length(i)){n-=length(i);i++}
 const repeated=leap>0&&i===leap,month=leap&&i>=leap?i:i+1
 const monthName=(repeated?'闰':'')+'正二三四五六七八九十冬腊'[month-1]+'月'
 const dayName=n===19?'二十':n===29?'三十':'初十廿'[Math.floor(n/10)]+'一二三四五六七八九十'[n%10]
 const jie=parseInt(terms[2*m],36),qi=parseInt(terms[2*m+1],36)
 const term=d===jie?solarTerms[2*m]:d===qi?solarTerms[2*m+1]:''
 const last=i===(leap?12:11)&&n===length(i)-1
 const holiday=last?'除夕':!repeated&&lunarDays[month+'-'+(n+1)]
 const events=[holiday,solarDays[(m+1)+'-'+d],term].filter(Boolean)
 const pillars=cycleName(monthBase+m+(d>=jie?1:0))+'月 '+cycleName(dayBase+ordinal)+'日'
 return {date:monthName+dayName,pillars,year:cycleName(year-4)+'年',events}
}
function homeDate(main,t){
 const info=cfg.showLunar!==false&&lunarInfo(t)
 if(!info)return main
 const event=info.events.length?'<em>'+info.events.join(' · ')+'</em>':''
 return '<div class="home-date">'+main+'<button class="lunar-line" '+act('almanac',day(t))+' aria-label="'+
  h([info.date,info.pillars,...info.events,'查看节气和节日'].join('，'))+'"><span>'+info.date+'</span>'+
  '<span class="pillars">'+info.pillars+'</span>'+event+'</button></div>'
}
function calendarSeason(key){
 if(!cfg.showLunar)return ''
 const info=lunarInfo(dateOf(key))
 if(!info)return ''
 const label=info.events.length?'<em>'+info.events.join(' · ')+'</em>':''
 return '<button class="calendar-season" '+act('almanac',key)+'><b>'+info.date+'</b><span>'+info.pillars+'</span>'+label+icon('chevron-right',15)+'</button>'
}
function almanac(key){
 const date=dateOf(key),info=lunarInfo(date)
 if(!info)return
 const days=[]
 for(let i=1;i<=125&&days.length<6;i++){
  const next=offset(date,i),item=lunarInfo(next)
  if(!item)break
  if(item.events.length)days.push('<button class="season-row" '+act('seasonDate',day(next))+'><time>'+short(next)+'</time><b>'+
   item.events.join(' · ')+'</b><span>'+(key===today()?'还有 '+i+' 天':item.date)+'</span>'+icon('chevron-right',15)+'</button>')
 }
 const label=key===today()?'今日':'当日'
 const card='<article class="season-card"><small>'+key.replaceAll('-','.')+'　'+week(date)+'</small><h2>'+info.date+'</h2>'+
  '<p>'+info.year+'　'+info.pillars+'</p>'+(info.events.length?'<b>'+info.events.join('　')+'</b>':'')+'</article>'
 panel('almanac',label+'历页',card+(days.length?section('接下来的节气和节日')+'<div class="rows">'+days.join('')+'</div>':''),
  key<=today()?cap('dayReceipt','查看'+label+'小票',key):cap('seasonDate','查看日历',key))
}
