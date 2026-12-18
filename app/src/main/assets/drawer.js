// Keep the form mounted while a selection sheet is open.
const currencyNames={CNY:'人民币',USD:'美元',HKD:'港币',JPY:'日元',EUR:'欧元',GBP:'英镑',TRY:'土耳其里拉',TWD:'新台币',CAD:'加拿大元',AUD:'澳大利亚元',KRW:'韩元',SGD:'新加坡元'}
let drawer=null
function syncPickers(){
 for(const select of $$('select',layer)){
  const holder=select.closest('.field'),button=holder?.querySelector('.picker')
  if(!button)continue
  const choice=select.selectedOptions[0],value=choice?.textContent||'未指定'
  $('b',button).textContent=select.name==='currency'?value+' · '+(currencyNames[value]||''):value
  button.setAttribute('aria-label',holder.querySelector('span').textContent+'，'+value)
 }
}
function openPicker(name){
 const select=form(name);if(!select)return
 const holder=select.closest('.field'),title=holder.querySelector('span').textContent
 const items=Array.from(select.options,o=>({id:o.value,label:o.textContent||'未指定',note:name==='currency'?currencyNames[o.value]:'',symbol:name==='symbol'?o.value:''}))
 openDrawer(title,items,select.value,id=>{
  select.value=id;syncPickers()
  select.dispatchEvent(new Event('input',{bubbles:true}))
  select.dispatchEvent(new Event('change',{bubbles:true}))
 },$('.picker',holder))
}
function openDrawer(title,items,selected,choose,source=null,searchable=false){
 closeDrawer(false)
 const root=document.createElement('div');root.className='choice-layer'
 root.innerHTML='<div class="choice-shade"></div><section class="choice-sheet" role="dialog" aria-modal="true" aria-label="'+h(title)+'"><div class="choice-grip"><i></i><div><button type="button" aria-label="取消">'+icon('x',20)+'</button><h2>'+h(title)+'</h2><span></span></div></div>'+((searchable||items.length>12)?'<label class="choice-search">'+icon('search',19)+'<input type="search" autocomplete="off" placeholder="搜索'+h(title)+'" aria-label="搜索'+h(title)+'"></label>':'')+'<div class="choice-list" role="listbox" aria-label="'+h(title)+'"></div></section>'
 const list=$('.choice-list',root),sheet=$('.choice-sheet',root),grip=$('.choice-grip',root)
 if(items.some(item=>item.brandPattern))list.classList.add('brand-grid')
 function fill(q=''){
  q=q.normalize('NFKC').toLowerCase().trim()
  list.innerHTML=items.map((x,i)=>{
   if(q&&!(x.label+' '+(x.note||'')+' '+x.id).toLowerCase().includes(q)&&!x.brandPattern?.test(q))return ''
   const on=String(x.id)===String(selected)
   return '<button type="button" role="option" aria-selected="'+on+'" data-choice="'+i+'">'+(x.logo?logo({logo:x.logo},34):x.symbol?icon(x.symbol,20):'')+'<span>'+h(x.label)+(x.note?'<small>'+h(x.note)+'</small>':'')+'</span>'+(on?icon('check',21):'')+'</button>'
  }).join('')||'<div class="empty">没有匹配项</div>'
 }
 drawer={root,source};document.body.append(root);fill()
 source?.setAttribute('aria-expanded','true')
 if(layer.firstChild)layer.inert=true
 const search=$('input',root)
 if(search)search.oninput=()=>{fill(search.value);list.scrollTop=0}
 const current=$('[aria-selected="true"]',list)
 if(current)list.scrollTop=Math.max(0,current.offsetTop-list.offsetTop-list.clientHeight*.4)
 $('.choice-shade',root).onclick=()=>closeDrawer()
 $('button',grip).onclick=()=>closeDrawer()
 list.onclick=e=>{
  const b=e.target.closest('[data-choice]');if(!b)return
  const v=items[Number(b.dataset.choice)].id;closeDrawer();choose(v)
 }
 let start=null
 grip.onpointerdown=e=>{if(e.target.closest('button'))return;start=e.clientY;grip.setPointerCapture(e.pointerId);sheet.style.animation='none'}
 grip.onpointermove=e=>{if(start!==null)sheet.style.transform='translateY('+Math.max(0,e.clientY-start)+'px)'}
 grip.onpointerup=grip.onpointercancel=e=>{if(start===null)return;const dy=e.clientY-start;start=null;if(dy>65){closeDrawer();return}sheet.style.transition='transform .24s ease-out';sheet.style.transform=''}
 root.onkeydown=e=>{
  if(e.key==='Escape'){e.preventDefault();e.stopPropagation();closeDrawer();return}
  const buttons=$$('button,input',root),i=buttons.indexOf(document.activeElement)
  if(['ArrowDown','ArrowUp','Tab'].includes(e.key)){
   e.preventDefault();buttons[(i+(e.shiftKey||e.key==='ArrowUp'?-1:1)+buttons.length)%buttons.length]?.focus()
  }
 }
 ;(current||$('button',grip)).focus({preventScroll:true})
}
function closeDrawer(animate=true){
 if(!drawer)return false
 const {root,source}=drawer;drawer=null;layer.inert=false
 source?.setAttribute('aria-expanded','false')
 if(source?.isConnected)source.focus({preventScroll:true})
 if(animate&&motionEnabled()){
  root.style.pointerEvents='none';root.inert=true;root.classList.add('leaving');setTimeout(()=>root.remove(),190)
 }else root.remove()
 return true
}
function logoDrawer(b){
 openDrawer('应用图标',[{id:'',label:'自动匹配',symbol:'sparkles'},...logos.map(([id,brandPattern,label])=>({id,label,logo:id,brandPattern}))],chosenLogo,id=>{
  chosenLogo=id;const node=$('#logo-pick');if(node)node.outerHTML=logoPicker()
 },b,true)
}
