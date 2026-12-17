const presets={
 gpt:['GPT','https://api.openai.com/v1','openai','openai'],
 claude:['Claude','https://api.anthropic.com/v1','anthropic','claude-color'],
 gemini:['Gemini','https://generativelanguage.googleapis.com/v1beta','gemini','gemini-color'],
 deepseek:['DeepSeek','https://api.deepseek.com','openai','deepseek-color'],
 kimi:['Kimi','https://api.moonshot.cn/v1','openai','kimi-color'],
 glm:['GLM','https://open.bigmodel.cn/api/paas/v4','openai',''],
 custom:['自定义','','openai','']
}
const protocols={openai:'OpenAI 兼容',anthropic:'Anthropic Messages',gemini:'Gemini 原生'}
let currentProfile=null,providerRequest='',eyeTimer=0,providerList={profiles:[],active:''},requestTarget=null
function brandMark(k){
 const brand=presets[k]||presets.custom
 return brand[3]?logo({logo:brand[3]},36):'<span class="provider-emblem '+(k==='glm'?'glm':'')+'">'+(k==='glm'?'智':icon('plus',21))+'</span>'
}
function ai(){
 maskProvider(true);currentProfile=null
 providerList=native?bridge('providers'):{profiles:[],active:''}
 const {profiles,active}=providerList,selected=profiles.find(x=>x.id===active)
 const saved=profiles.map(p=>'<div class="provider-item"><button '+act('useProfile',p.id)+'>'+brandMark(p.brand)+'<span><b>'+h(p.name)+'</b><small>'+h(p.model)+'</small></span>'+(active===p.id?icon('check',20):'')+'</button>'+btn('editProfile','sliders-horizontal','编辑 '+p.name,p.id,'provider-edit')+'</div>').join('')
 const targets=Object.entries(presets).map(([k,t])=>'<button '+act('newProfile',k)+'>'+brandMark(k)+'<span>'+t[0]+'</span></button>').join('')
 panel('providers','AI 助手',(profiles.length?section('已保存 · '+(selected?'点按切换':'已停用'))+'<div class="rows providers">'+saved+'</div>':'')+
  (selected?'<div class="rows">'+row('testAI','radio','测试连接',selected.name)+row('aiEntry','notebook-pen','一句话记账')+row('aiReport','sparkles','月度分析')+'</div>':'')+
  section('添加供应商')+'<div class="provider-grid">'+targets+'</div>'+hint(native?'密钥在本机加密保存，不随账本备份。获取模型仅向所填地址查询列表。':'电脑预览可浏览供应商和示例模型，不接收真实密钥。'),
  active?cap('useProfile','停用 AI','','soft'):'',true,'','settings')
}
function editProfile(id,brand='custom'){
 const saved=id&&native?bridge('provider',{id}):null
 if(saved)brand=saved.brand
 const [name,url,protocol]=presets[brand]||presets.custom
 let count=providerList.profiles.filter(p=>p.brand===brand).length
 currentProfile=saved||{id:uid(),brand,name:brand==='custom'?'':name+(count?' '+(count+1):''),url,protocol,model:'',models:[],saved:false}
 const p=currentProfile;providerRequest=''
 panel('ai',saved?'编辑供应商':'添加'+(brand==='custom'?'自定义供应商':' '+name),
  field('profileName','显示名称',p.name,'text','例如 我的中转服务','maxlength="48"')+pick('protocol','接口类型',protocols,p.protocol)+
  field('url','服务地址',p.url,'url','https://…/v1','spellcheck="false" autocapitalize="off"')+
  '<div class="pwd">'+field('secret','API Key','','password',!native?'预览模式不接收密钥':p.saved?'已加密保存，留空沿用':'输入密钥','autocomplete="off" autocorrect="off" spellcheck="false" autocapitalize="off" '+(!native?'disabled':''))+btn('showKey','eye','显示或隐藏密钥')+'</div>'+
  '<div class="model-actions">'+cap('fetchModels',native?'获取上游模型':'查看示例模型','','soft')+'<span id="model-state" role="status"></span></div>'+
  '<div class="model-input">'+field('model','模型 ID',p.model,'text','选择或手动填写','maxlength="256" spellcheck="false" autocapitalize="off"')+btn('modelPicker','chevron-down','选择模型')+'</div>'+
  hint('更换地址或接口类型需重新输入密钥。部分服务未开放模型列表，可手动填写模型 ID。'),
  (saved?cap('removeProfile','删除',id,'danger'):'')+cap('saveAI','保存并使用'),true,'','ai')
 if(native)bridge('shield',{visible:true})
 const invalidate=(clearKey=true)=>{
  providerRequest='';p.models=[];form('model').value='';$('#model-state').textContent=''
  const button=$('[data-a="fetchModels"]');button.disabled=false;button.textContent=native?'获取上游模型':'查看示例模型'
  if(clearKey){maskProvider(true);form('secret').placeholder=native?'请重新输入密钥':'预览模式不接收密钥'}
 }
 form('url').oninput=()=>invalidate();form('protocol').onchange=()=>invalidate()
 form('secret').oninput=()=>{form('secret').dataset.revealed='';providerRequest='';p.models=[];$('#model-state').textContent='';const b=$('[data-a="fetchModels"]');b.disabled=false;b.textContent='获取上游模型'}
 if(p.models?.length)$('#model-state').textContent=p.models.length+' 个可选模型'
}
function maskProvider(clear=false){
 const input=form('secret');clearTimeout(eyeTimer)
 if(!input)return
 if(clear||input.dataset.revealed==='saved'){input.value='';input.dataset.revealed=''}
 input.type='password';const btn=$('[data-a="showKey"]',layer);if(btn)btn.innerHTML=icon('eye')
}
function providerInput(){
 const p=currentProfile
 return {id:p.id,brand:p.brand,name:val('profileName'),url:val('url'),protocol:val('protocol'),key:val('secret'),model:val('model')}
}
function checkProvider(a){
 let url
 try{url=new URL(a.url)}catch{}
 if(!url||url.protocol!=='https:'||url.username||url.password||url.search||url.hash){toast('请填写无查询参数的 HTTPS 服务地址');return false}
 const p=currentProfile
 if(!a.key&&!(p.saved&&p.url===a.url&&p.protocol===a.protocol)){toast('请输入此地址的 API Key');return false}
 return true
}
function modelPicker(){
 const models=currentProfile?.models||[]
 if(!models.length)return toast('请先获取上游模型，或直接输入模型 ID')
 openDrawer('模型',models.map(id=>({id,label:id})),val('model'),id=>{form('model').value=id},$('.model-input button'),true)
}
function modelsArrived(d){
 if(!currentProfile||activeSheet!=='ai'||!providerRequest||d.token!==providerRequest)return
 providerRequest='';const b=$('[data-a="fetchModels"]');b.disabled=false;b.textContent='重新获取模型'
 if(d.error){$('#model-state').textContent=d.error;return}
 currentProfile.models=d.models||[];$('#model-state').textContent=d.models.length+' 个模型'
 if(!drawer)modelPicker()
}
function providerAction(a,v,b){
 switch(a){
 case 'newProfile':editProfile('',v);break
 case 'editProfile':editProfile(v);break
 case 'useProfile':bridge('setAI',{action:'activate',id:v});load();ai();toast(v?'已切换供应商':'已停用，配置仍保留');break
 case 'showKey':{
  if(!native)break
  const input=form('secret'),p=currentProfile
  if(input.type==='text'){maskProvider();break}
  if(!input.value&&p.saved&&p.url===val('url')&&p.protocol===val('protocol')){
    input.value=bridge('showKey',{id:p.id}).key||'';input.dataset.revealed='saved'
  }
  if(!input.value)return toast('请先输入密钥')
  input.type='text';b.innerHTML=icon('eye-off');clearTimeout(eyeTimer);eyeTimer=setTimeout(()=>maskProvider(),12000);break
 }
 case 'fetchModels':{
  maskProvider();const p=providerInput()
  if(!native){currentProfile.models=['示例 · Standard','示例 · Fast','示例 · Reasoning'];modelPicker();return}
  if(!checkProvider(p))return
  providerRequest=uid();b.disabled=true;b.textContent='获取中…';$('#model-state').textContent=''
  try{bridge('models',{...p,token:providerRequest})}catch(e){modelsArrived({token:providerRequest,error:e.message})}
  break
 }
 case 'modelPicker':modelPicker();break
 case 'saveAI':{
  if(!native)return toast('请在 Android 应用中保存')
  const p=providerInput();if(!checkProvider(p))return
  if(!p.name||!p.model)return toast('请填写供应商名称和模型 ID')
  bridge('setAI',{...p,models:currentProfile.models});maskProvider(true);load();ai();toast('已加密保存并启用');break
 }
 case 'removeProfile':{
  maskProvider(true);ask('删除供应商','将从本机移除「'+currentProfile.name+'」及其密钥。',()=>{bridge('setAI',{action:'remove',id:v});load();ai()},'删除');break
 }
 default:return false
 }
 return true
}
