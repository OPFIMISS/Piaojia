"""Create the small OFL font subsets used for silk headings and fortune slips."""
from pathlib import Path
import sys
from fontTools import subset
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.ttLib import TTFont

assets = Path(__file__).resolve().parents[1] / 'app/src/main/assets'
source = Path(sys.argv[1])
text = ''.join(p.read_text('utf-8-sig') for p in assets.glob('*.js') if p.name != 'icons.js')
text += '账册总览印金玉满堂银钱年月今日当期岁朝暮晖晨午晚夜天气支出收入结余已记待付待核对昨明天前后张笔来去记下第一选择收好今日签0123456789，。！？「」·¥￥.（）'
brush = (assets/'daily.js').read_text('utf-8-sig').split('const lotBook=')[1].split('function hasDraw')[0]
brush += '今昨明前后天日一二三四五六七八九十月小吉上吉中吉鹤来吉云锦记账簿签宜每日一签年月辰吉平安当日票夹'
for name, chars in [('brush', brush), ('serif', text)]:
    if name == 'serif':
        # Cover common Chinese merchant names in addition to all static copy.
        chars += ''.join(bytes((lead,trail)).decode('gb2312',errors='ignore') for lead in range(176,216) for trail in range(161,255))
        chars += 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'
    font = TTFont(source/(name+'.ttf'))
    opt = subset.Options()
    opt.layout_features = []
    opt.hinting = False
    keep = subset.Subsetter(options=opt)
    keep.populate(text=''.join(sorted(set(chars))))
    keep.subset(font)
    if name == 'serif':
        instantiateVariableFont(font,{'wght':650},inplace=True)
    for entry in font['name'].names:
        if entry.nameID in (1,3,4,6,16):
            entry.string=('PJ-'+name+'-Subset').encode(entry.getEncoding())
    font.flavor='woff2'
    font.save(assets/(name+'.woff2'))
    print(name, (assets/(name+'.woff2')).stat().st_size)
