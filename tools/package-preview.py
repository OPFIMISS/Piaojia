"""Package the app's local UI and illustrative data into a single offline preview."""
import base64
import json
import mimetypes
import re
from pathlib import Path
root=Path(__file__).resolve().parents[1]
assets=root/'app/src/main/assets'
def get(name):
 return (assets/name).read_text(encoding='utf-8-sig')
def uri(path):
 return 'data:'+(mimetypes.guess_type(str(path))[0] or {'.webp':'image/webp','.svg':'image/svg+xml','.png':'image/png','.woff2':'font/woff2'}[path.suffix])+';base64,'+base64.b64encode(path.read_bytes()).decode()
html=get('index.html')
html=re.sub(r'<meta http-equiv="Content-Security-Policy".*?>','',html,flags=re.S)
html=re.sub('<link rel="stylesheet".*?>','',html)
html=re.sub('<script src=".*?</script>','',html)
styles='\n'.join(get(x) for x in re.findall(r'<link rel="stylesheet" href="([^"]+)"',get('index.html')))
images=[]
for n in ['grain.svg','ink.png','celadon.webp','pond.webp','silk.webp','moon.webp','omikuji.webp','express.webp','midnight.webp','market.webp','lantern.webp','brush.woff2','serif.woff2']:
 value='url('+uri(assets/n)+')'
 if not n.endswith('.woff2'):
  token='--demo-'+n.split('.')[0]
  images.append(token+':'+value)
  value='var('+token+')'
 styles=styles.replace('url('+n+')',value)
styles=':root{'+';'.join(images)+'}'+styles
styles+="""
#showcase{position:fixed;right:24px;top:50%;transform:translateY(-50%);max-height:96vh;overflow:auto;width:164px;z-index:50;padding:15px;border:1px solid var(--edge);background:var(--frost2);backdrop-filter:blur(20px);border-radius:23px;box-shadow:var(--shadow)}
#showcase h3{margin:4px 5px 3px;font-size:17px}#showcase p{font-size:12px;line-height:1.6;color:var(--muted);margin:4px 5px 12px}
#showcase button{display:block;text-align:center;width:100%;background:var(--tint);border-radius:15px;padding:10px 6px;font-size:13px;margin:6px 0}
@media(min-width:840px){body{--safe:4px;--bottom:4px}#page{width:425px;margin:auto;box-shadow:0 0 0 1px #ffffff4a,0 8px 60px #2b160c21}#bar{max-width:393px}body[data-skin=jade] #bar{max-width:425px}#layer .panel{max-width:425px}body:before{background-size:425px 100%!important;background-position:center!important;background-repeat:no-repeat!important}body{background-color:#282827}#wall{display:none}#page{background-color:transparent}.screen .deck{height:clamp(300px,44vh,406px)}}
@media(max-width:839px){#showcase{top:0;transform:none;left:0;width:100%;right:0;height:35px;padding:3px 9px;display:flex;align-items:center;border-radius:0;gap:5px}#showcase h3{font-size:11px;white-space:nowrap;flex:1}#showcase p{display:none}#showcase button{padding:4px 6px;width:auto;flex:0 0 auto;white-space:nowrap;margin:0;font-size:11px}body{--safe:37px}#layer{z-index:55}}@media(max-width:465px){#showcase{gap:2px;overflow-x:auto;scrollbar-width:none}#showcase h3{display:none}}
"""
html=html.replace('</head>','<style>'+styles+'</style></head>')
logos={p.name:uri(p) for p in (assets/'brands').iterdir() if p.suffix in ('.svg','.png')}
js='\n;\n'.join(get(x) for x in re.findall(r'<script src="([^"]+)"',get('index.html')))
js=js.replace("return 'brands/'+file","return brandURL[file]")
js=js.replace(".map(file=>'pighub/'+file)",".map(file=>pigURL[file])")
js='const pigURL='+json.dumps({p.name:uri(p) for p in (assets/'pighub').glob('*.webp')})+';\n'+js
js=js.replace('sessionStorage.getItem','memory.getItem').replace('sessionStorage.setItem','memory.setItem')
js=js.replace("function security(){","function security(){toast('隐私设置请使用 Android 安装版');return;")
js=js.replace("function backup(){","function backup(){toast('预览仅使用内存中的示例数据');return;")
js=js.replace("function sync(){","function sync(){toast('请在 Android 上使用同步');return;")

js='const memory={value:null,getItem(){return this.value},setItem(k,v){this.value=v}},brandURL='+json.dumps(logos)+';\n'+js
demo=(root/'tools/preview.cjs').read_text(encoding='utf-8-sig').split('await p.evaluate(()=>{')[1].split('commit(rows,true);draw()')[0]
js+="""
function seed(){
""" +demo+"""
commit(rows,true);currentId='';draw()
}
seed()
setCfg({skin:'sketch',theme:'light'})
document.querySelectorAll('#showcase button').forEach(button=>button.onclick=()=>{
 if(activeSheet)closePanel()
 let a=button.dataset.demo
 if(a==='theme')setCfg({theme:dark()?'light':'dark'})
 if(a==='pig'){jump(3);dailyPig()}
 if(a==='shops'){pivot=today();range='month';jump(2);shopList(true)}
 if(['ticket','letter','jade','silk','express','sketch'].includes(a)){setCfg({skin:a});jump(0)}
 if(a==='fresh'){memory.value=null;currentId='';load();tab=0;draw(true)}
 if(a==='seed'){memory.value=null;load();tab=0;seed();setCfg({skin:'sketch',theme:'light'})}
})
"""
html=html.replace('</body>','''<aside id="showcase"><h3>票夹 4.1.0</h3><p>示例数据仅在当前页面有效。手机权限、识别与备份请用安装版。</p><button data-demo="pig">每日猪猪</button><button data-demo="shops">商户排行</button><button data-demo="ticket">纸票</button><button data-demo="letter">信笺</button><button data-demo="jade">青瓷</button><button data-demo="silk">云锦</button><button data-demo="express">晴海</button><button data-demo="sketch">手绘本</button><button data-demo="theme">日 / 夜</button><button data-demo="fresh">空账本</button><button data-demo="seed">重置</button></aside><script>'''+js.replace('</script>','<\\/script>')+'</script></body>')
(root/'交付').mkdir(exist_ok=True)
(root/'交付/票夹-4.1.0-交互预览.html').write_text(html,encoding='utf-8')
