// Stable ids preserve the 3.3 diary and receipt decorations. Sources are in licenses/PigHub.txt.
const piglets=[
['跳伞猪','降落地点，就选你的手心吧。','风有点大，抓紧啦！','精准着陆。'],
['猪睡觉','睡前最后一件事，关灯。','再睡五分钟，就五分钟。','嘘，星星也在午休。'],
['猪画画','今天的小票，背面画了一颗星。','铅笔借你，橡皮我先收着。','悄悄画下了你刚才的笑。'],
['猪吃饭','趁热吃，最后一勺最香。','给你留了碗底那颗玉米。','一碗见底，再添半碗！'],
['黄金猪','捡到一枚硬币，正好买一颗糖。','叮！听见存钱罐的回声了吗？','今天负责保管你的小愿望。'],
['猪听音乐','把耳机分你一边，一起走到副歌。','这段前奏我会哼。','下一首，点一场夏天的雨。'],
['苹果猪','一天一个，今天轮到我。','头顶这片叶子是真的。','咔嚓，谁咬了一口？'],
['猪学习','上次读到的那一页，夹着一片银杏叶。','读完这一段就走，真的。','可以靠过来一点，一起看。'],
['出猪车','上车吧，去哪儿？','下一站，去没走过的那条街。','今天可以用橘子付车费。'],
['猪喝咖啡','闻到豆子的香味了吗？','你的那杯，少冰。','我已经醒了，真的。'],
['萝卜猪','我在土里睡了个好觉。','拉一下叶子试试？','啵，出来了！'],
['猪糖画','趁糖还是热的，画一只小猪。','耳朵这里最脆。','给你多画一个卷尾巴。'],
['柠檬猪','一片就够泡一整壶。','酸得眼睛都眯起来了。','加点蜂蜜，刚刚好。'],
['猪开心','刚才路上，踩到了最脆的那片落叶。','再来一片。','咔嚓！'],
['猪烤棉花糖','外面微焦，里面软绵绵。','别急，吹一吹。','小心，沾到鼻尖了。'],
['猪发呆','刚刚一朵云长得好像你。','飘走了。','下一朵会像谁呢？'],
['珍猪奶茶','珍珠沉底了，先摇一摇。','小口喝，别着急。','最后一颗怎么也吸不上来。'],
['西瓜猪','冰箱里还有半个夏天。','中间这一勺留给你。','籽要吐到小碟子里。'],
['猪克力','拆开糖纸的时候，轻一点。','这一格是榛果味。','口袋里太热，我要化啦。'],
['猪摸鱼','鱼说今天它也想休息。','一起游去窗边吧。','嘘，鱼睡着了。'],
['猪上课','坐后排也听得见。','同桌，到哪一页了？','铃响了，去走廊晒晒太阳。'],
['猪思考','今天的难题，萝卜怎么吃？','切成片，还是切成丁？','想好了，煮汤！'],
['猪打工','今天的安全帽有点大。','帮我扶一下。','收工，回家吃饭！'],
['猪包','刚出笼，请小心烫手。','掀开盖子，雾气跑出来了。','这道褶子是我的刘海。'],
 ["期末猪","复习计划写满了三页。","先从第一页开始。","书签就用这张小票吧。"],
 ["猪偷看","谁在外面拆零食？","我只露个鼻子。","好香，再探一点。"],
 ["购物猪","购物车里有颗小红心。","结账前先数一数。","今天的袋子我来拎。"],
 ["猪没钱","抖了抖口袋。","叮当！","还有一枚游戏币。"],
 ["核桃猪","这颗核桃有点硬。","请让一让，我要开壳了。","一人一半，分好了。"],
 ["月猪","今晚的月亮会哼哼。","仔细看左边的坑。","那是我的鼻孔。"],
 ["手绘猪","一笔勾出圆肚皮。","再点两下鼻尖。","尾巴记得打个卷。"],
 ["趴趴猪","地板凉丝丝的。","翻个面。","这边也凉快。"],
 ["爱心猪包","猜猜里面什么馅？","掰开有点烫。","是红豆味的心。"],
 ["果冻猪","轻轻碰一下。","晃呀晃呀。","头顶的樱桃差点掉了。"],
 ["护士小猪","今天眨眼休息过吗？","跟我一起看窗外。","树梢有一只小鸟。"],
 ["假日猪","零食、汽水、软垫。","还差一样。","你也坐过来吧。"],
 ["红包猪","红包里有个小秘密。","摸摸看，硬硬的。","好运硬币一枚！"],
 ["猪籽军舰","海苔围好，准备起航。","前方发现酱油海。","靠岸啦，递一下筷子。"],
 ["猪坐飞机","我特意选了靠窗座。","快看机翼下面！","田野像一床格子被。"],
 ["情人节猪","我带了两束花。","一束给你。","另一束也给你。"],
 ["猪约会","我比约好的时间早到了。","路边有家小花店。","挑了这朵，喜欢吗？"],
 ["猪想下班","闹钟怎么走得这么慢？","离下班还有一小格。","我先把包背好。"],
 ["叠叠猪","最底下那只还醒着吗？","嘘，上铺刚睡。","呼噜声也会叠起来。"],
 ["猪吃面","这根面条好长。","吸溜，吸溜。","怎么还在碗里！"],
 ["程序猪","刚刚少打了一个括号。","补上，运行。","好耶，今天准点下班。"],
 ["读书猪","书里夹了一张旧车票。","那次坐了好久的车。","刚好读完一整本。"],
 ["小厨猪","围裙系好，开火！","你来帮我尝尝咸淡。","再撒一把葱花。"],
 ["猪福你","门口少了一点红。","往左一点，贴好啦。","福到你家了。"],
 ["墨镜猪","太阳太大啦。","借你戴一会儿。","咦，天又亮了。"],
 ["口琴猪","我只会吹四个音。","哆、咪、嗦、哆。","剩下的你来哼。"],
 ["炸鸡猪","这一桶闻起来好香。","咔嚓，小心掉渣。","最大的鸡腿留给你。"],
 ["猪生根","床好像有魔法。","躺下就长根了。","浇点水会长出枕头吗？"],
 ["螃蟹猪","我会横着走了。","左挪两步。","哎，跟螃蟹撞上了。"],
 ["排球猪","接好这一球！","怎么越飞越高？","云朵帮忙垫回来了。"],
 ["猪堡","面包帽子有点松。","帮我扶着生菜。","谢谢，芝士没滑走。"],
 ["竹节猪","竹子今天又长高一节。","我也量量身高。","耳朵要算进去哦。"],
 ["摄影猪","看镜头，三、二、一。","再来一张，刚才我眨眼了。","这次把你笑的样子拍到了。"],
 ["山地车猪","上坡时我推车。","下坡时风推我。","车铃叮叮，拐弯啦。"],
 ["猪猪支付","请出示付款蹄。","滴，收到一个摸摸。","找你两声哼哼。"],
 ["祈福猪","今天的愿望要小声说。","我用耳朵接住了。","给它盖个蹄印。"],
 ["礼花猪","准备拉开彩带。","砰！","咦，尾巴也混进去了。"],
 ["揣手猪","我的手藏起来啦。","左边没有。","右边暖烘烘。"],
 ["摩托猪","头盔扣好了吗？","沿着海边慢慢开。","前面有个看日落的地方。"],
 ["起床猪","被子已经掀开一角。","一只蹄子落地了。","好，今天正式开始。"],
 ["健身猪","一、二、三，举起来！","再坚持一秒。","放下，喝口水。"],
 ["烧烤猪","炭火刚刚好。","这串多撒一点孜然。","趁热，吹一吹再吃。"],
 ["蜗牛猪","背着小房子出门。","走得慢也没关系。","随时都能到家。"],
 ["喝汤猪","锅盖在咕嘟咕嘟地跳。","舀一勺看看。","萝卜煮透啦。"],
 ["生日猪","蜡烛已经点好了。","闭眼，许个愿。","呼！蛋糕切大块一点。"],
 ["看戏猪","第一排还有个空位。","瓜子分你一把。","呀，主角登场了！"],
 ["麋鹿猪","角上挂了两颗铃铛。","晃一下左耳。","听，右边也响了。"],
 ["练琴猪","这个和弦按了好久。","慢慢换到下一拍。","终于连起来了！"],
 ["出差猪","车票收在包的侧兜。","回程带点什么？","就买车站那盒酥饼吧。"],
 ["充电猪","电量只剩一格。","摸一下，多一格。","满电，拔线出发！"],
 ["起飞猪","跑道尽头是一朵云。","再助跑两步。","脚底的影子变小啦！"],
 ["作业猪","草稿纸翻到背面。","最后一道题会了。","写完名字再交卷。"],
 ["圣诞猪","红帽子的尖尖歪了。","帮我把白球捋出来。","好啦，去送礼物。"],
 ["抱抱猪","今天可以抱一下吗？","再抱紧一点。","好，换我抱抱你。"],
 ["回家猪","远远看见一扇亮着的窗。","鞋子放门口。","我回来啦！"],
 ["碰杯猪","今天喝冰柠檬水。","杯口轻轻碰一下。","叮，敬今天！"],
 ["射箭猪","眯起一只眼。","拉弓，瞄准。","正中那颗红苹果！"],
 ["上学猪","书包带子调短一点。","文具盒装好了吗？","走吧，校门口见。"],
 ["圣诞树猪","树顶的星星还差一点。","你帮我扶住梯子。","亮啦，快许愿！"],
 ["葡萄猪","这一串里藏着一只猪。","会动的那颗。","被发现啦！"],
 ["软云猪","今天云朵很低。","伸手摸摸看。","软得像刚晒好的棉被。"],
 ["韭菜猪","头顶长出绿色刘海。","修短一点点就好。","怎么又长回来了？"],
 ["水晶猪","把我放在窗边。","阳光穿过耳朵。","墙上多了一条小彩虹。"],
 ["芋饺猪","芋头捣成绵绵的泥。","捏好边，别漏馅。","浮起来就能捞啦。"],
 ["木马猪","挑了那匹粉色小马。","转到你面前就挥手。","嗨，又见面啦！"],
 ["猪累了","借你的手心靠一靠。","现在只想听听风。","嗯，缓过来一点了。"],
 ["青梅猪","杯底有一颗青梅。","吸管碰到它了。","最后一口最酸。"],
 ["论文猪","先读摘要。","翻到文末看了一眼。","参考文献比我还长。"],
 ["扫帚猪","扫帚今天有点不听话。","说好去月亮那边的。","怎么停在面包店门口了？"],
 ["丸子猪","竹签上一共三颗。","中间那颗最软。","别挤，我要滑下来啦。"],
 ["莓莓蛋糕猪","草莓尖尖朝上。","再挤一圈奶油。","鼻尖也沾到一点。"],
 ["提拉米猪","可可粉轻轻撒。","阿嚏！","糟糕，桌上也铺了一层。"],
 ["猪芙蕾","刚出炉时最高。","快拿勺子来。","哎呀，悄悄矮了一截。"],
 ["通勤猪","地铁门开了。","车窗里有只打哈欠的猪。","原来是我呀。"],
 ["气球猪","抓住这根线。","今天风有点调皮。","系个蝴蝶结就放心啦。"],
 ["叉腰猪","叉着腰想了半天。","忘了要说什么。","算了，先摆个帅气的姿势。"],
 ["云猪点赞","今天的赞从天上来。","接住了吗？","再送一朵小云。"],
 ["彩虹云猪","刚刚路过一场太阳雨。","背上多了七种颜色。","最喜欢耳朵边的那抹黄。"],
 ["电话猪","喂，听得到吗？","这边正在下小雨。","把雨声也传给你听。"],
 ["青提猪","冰箱里藏了一串青提。","脆脆的，咔嚓。","再冰一会儿更好吃。"],
 ["闹海猪","海浪把我托起来啦。","浪尖上能看见灯塔。","哗啦，又落回水里。"],
 ["潜水猪","潜水镜戴好了。","水底有颗发亮的小石头。","捡起来，是枚贝壳。"],
 ["奖杯猪","今天的奖杯颁给你。","获奖感言想好了吗？","掌声我来负责。"],
 ["许愿池猪","往池子里投一枚硬币。","叮咚。","涟漪一圈圈跑远了。"],
 ["星夜猪","今晚的星星有点卷。","我蘸了些蓝色。","把夜空画到窗边。"],
 ["烤鱼猪","鱼皮刚烤得焦脆。","挤两滴柠檬汁。","小心鱼刺哦。"],
 ["三文猪寿司","米饭捏成小团子。","披一件橙色条纹外套。","坐好，传送带要转了。"],
 ["玫瑰猪","花店最后一支红玫瑰。","刺已经帮你剪掉了。","放进杯子里养几天吧。"],
 ["比心猪","左边半颗心。","右边半颗心。","拼起来，送给你。"],
 ["茶包猪","热水刚刚倒好。","看茶叶一点点舒展开。","闻到香味了吗？"],
 ["椰子猪","椰子里有海风的味道。","摇一摇，咕咚。","插两根吸管一起喝。"],
 ["云上猪","这朵云刚好够我趴着。","边上还能挤一挤。","一起飘到山那边吧。"],
 ["游泳猪","水花溅到耳朵上了。","划两下，蹬一下。","到池边啦，击个掌！"],
 ["唱歌猪","试音，一二三。","下一句轮到你。","副歌我们一起唱吧。"],
 ["星环猪","绕着我转的都是小星星。","有一颗跑慢了。","等等它，一起走。"],
 ["暴富猪","刚做了一个金灿灿的梦。","枕头底下摸到一枚硬币。","梦还剩这么一点点。"],
 ["干劲猪","今天先做哪件小事？","把袖子卷起来。","完成一件，打个勾！"],
 ["中秋猪","把月饼切成四块。","月亮也来分一块吧。","桌上留着你最爱吃的馅。"],
 ["魔法猪","魔杖轻轻一挥。","咦，变出了一根萝卜。","这次想变的是蛋糕呀。"],
 ["玉子烧猪","蛋液薄薄铺一层。","卷起来，再铺一层。","切开有好多道金边。"],
 ["叠叠乐猪","下边的站稳哦。","上边的坐好哦。","现在我们比围墙还高！"],
 ["懒腰猪","前蹄往前伸。","后蹄往后蹬。","尾巴也要舒展一下。"],
 ["猪卖部","一颗糖，一张贴纸。","今天的小票给你。","背面还有我的签名。"],
 ["双皮奶猪","勺子轻轻碰一下。","奶皮颤了两下。","这口甜度刚刚好。"],
 ["好结局·萝卜","胡萝卜堆里有个坑。","我试过了，刚好躺下。","咔嚓，是枕头的声音。"],
 ["好结局·热饭","米饭焖好了。","锅底有一圈金黄的锅巴。","给你盛上最脆的那块。"],
 ["好结局·小王国","今天的早朝取消啦。","国王在晒被子。","晚上会有太阳的味道。"],
 ["好结局·篝火","还剩一根小树枝。","添进去，火又亮了。","走吧，能看清脚下的路了。"],
 ["好结局·看见","我看见你悄悄做的事啦。","那天多留了一盏灯。","回家的时候好暖和。"],
 ["好结局·花开","昨天还是小小的花苞。","今天开了一朵。","凑近点，闻到春天了吗？"],
 ["好结局·遇见","拐角有个脚步声。","嗒，嗒，和我一样慢。","一起走吧。"],
 ["停车猪","车筐里多了张小纸条。","糟了，停歪了。","这就挪一下！"],
 ["日记猪","第一行写天气晴。","第二行写遇见了你。","剩下半页画个大太阳。"],
 ["织毛衣猪","毛线团滚下去了。","拉回来一看。","已经绕了自己三圈。"],
 ["挡路猪","这条路暂时封闭。","要交一颗糖。","好啦，给你让路。"],
 ["来电猪","铃声响到第三遍。","喂？","我还以为是闹钟呢。"],
 ["泪花猪","风把沙子吹进眼睛了。","借我一张纸巾。","好啦，两边都擦干了。"],
 ["黑客猪","键盘噼里啪啦。","屏幕上只有一行字。","今晚吃什么？"],
 ["简笔猪","画个圆圈。","添上两只尖耳朵。","轮到你画尾巴。"],
 ["不赖猪","刚刚那一下我看见了。","挺漂亮的！","再来一次给我瞧瞧。"],
 ["饼干猪","小袋子沙沙响。","番茄味还是葱香味？","两种都来一点。"],
 ["园丁猪","一铲土，一粒种。","拿小木牌写上日期。","明年再来量身高。"],
 ["砖头猪","头顶有点沉。","请帮忙接一下。","这是新家的第一块砖。"],
 ["躺平猪","今天和地毯融为一体。","你也躺一下。","从这里看天花板好高。"],
 ["绅士猪","领结打正了。","衣角也抚平了。","请问能邀你跳支舞吗？"],
 ["矮脚猪","草长到我下巴啦。","踮起脚尖。","这下能看见小路了。"],
 ["金翅猪","翅膀刚晒干。","轻轻一扇。","掉下一片金色的羽毛。"],
 ["龙猪","鳞片擦得亮亮的。","云里绕一圈。","尾巴尖沾到了雨。"],
 ["泡芙云猪","棉花糖的味道从哪来？","哦，是我的耳朵。","今天刚晒过太阳。"],
 ["松露猪","鼻尖贴着地面走。","就在这棵树下。","找到一颗小黑松露！"],
 ["放风筝猪","抓紧绳子。","风筝怎么往下飞？","原来是我上天了。"],
 ["雨云猪","云朵装满了水。","滴答，漏了一小滴。","正好给小草浇水。"],
 ["桑拿猪","石头上洒点水。","呼，好热。","出去喝口凉茶。"],
 ["古典猪","坐好，别动。","画家还在调颜色。","我的鼻子要用玫瑰红。"],
 ["小黄历猪","今天宜散步。","明天宜睡懒觉。","后天的那页先留白。"],
 ["毕业帽猪","学士帽戴稳啦。","等我数到三。","一起往天上扔！"],
 ["油画猪","眼睛跑到耳朵旁边了。","换个角度看。","嗯，这边也挺像我。"],
 ["素描猪","线条绕过了鼻尖。","有一点儿痒。","画完记得签名。"],
 ["珍珠猪","海底有一颗发光的珍珠。","贝壳慢慢打开。","我在里面打了个哈欠。"],
 ["萝卜幽灵猪","萝卜地里飘来一阵风。","是谁在偷吃叶子？","嘘，留一片给我。"],
 ["门缝猪","进去还是出来呢？","先把肚子收好。","好险，差一点卡住。"],
 ["觉醒猪","觉得耳朵有点烫。","摸一下试试。","噼啪，一小粒电火花！"],
 ["汤圆猪","一锅汤圆浮起来。","哪颗藏着黑芝麻？","鼻尖沾黑的那颗。"],
 ["天秤猪","左边一块糖。","右边两颗枣。","再加一个吻就平啦。"],
 ["宝瓶猪","小瓶子里藏了一汪星光。","倒出一点。","窗台上亮起一条银河。"],
 ["天蝎猪","尾巴尖要翘高。","小心别碰着。","我用它勾住了月亮。"],
 ["狮子猪","鬃毛梳到一半。","听我吼一声！","哼……今天嗓子有点小。"],
 ["巨蟹猪","两只钳子举起来。","一只夹面包。","一只给你剥橘子。"],
 ["射手猪","远处有颗流星。","朝着它拉满弓。","把愿望送过去啦。"],
 ["双子猪","左边说早安。","右边说晚安。","今天整天都有人陪。"],
 ["金牛猪","金色的角闪闪发亮。","有只蜗牛爬上来了。","让它搭一程吧。"],
 ["室女猪","麦穗已经熟透了。","留一束扎成花。","剩下的磨面粉做面包。"],
 ["摩羯猪","今天想爬一座山。","半路遇到小溪。","尾巴先下去游一圈。"],
 ["白羊猪","软软的卷毛里。","藏了一朵小雏菊。","刚才打滚时粘上的。"],
 ["小飞猪","扇一下耳朵。","刚好飞过篱笆。","降落在一片花丛里。"],
 ["万圣猪","黑帽子，尖尖顶。","敲敲门，给糖吗？","南瓜篮子还空着呢。"],
 ["快递猪","货架上有一份包裹。","取件码是哼哼哼。","请当面签收我。"],
 ["纸箱猪","箱子里有点黑。","戳两个小洞。","这下可以看风景了。"],
 ["信鸽猪","信绑在脚边。","迎着风跑两步。","今天也会准时送达。"],
 ["摇滚猪","音箱开到第三格。","吉他手准备好了吗？","一起摇尾巴！"],
 ["退勤猪","工牌摘下来。","脚步就变轻了。","回家路上买个烤红薯。"],
 ["太鼓猪","咚咚，咔！","刚才敲快了半拍。","再听一次前奏。"],
 ["走丢猪","这里原来有一只猪。","试试摇晃零食袋。","嘿，我又出现了。"],
 ["冒泡猪","咕噜咕噜。","最大的泡泡里有条小鱼。","啵，游走了。"],
 ["美梦猪","梦见碗里有座小山。","山顶是一颗煎蛋。","翻个身，接着吃。"],
 ["鲜虾猪","米饭上铺一只虾。","海苔系个小腰带。","蘸一点点酱油。"],
 ["春猪","小草从蹄子边钻出来。","我站着没动。","怎么连背上也绿了？"],
 ["地球猪","绕着赤道跑一圈。","回到原地。","鞋底沾满了各地的泥。"],
 ["套娃猪","头顶站着一只小猪。","它头上还有一只。","最上面那位，风大吗？"],
 ["外星猪","来自很远的青苹果星。","地球的第一顿饭。","我想试试烤玉米。"],
 ["泡澡猪","热水放好啦。","泡泡堆到下巴。","再顶一团当帽子。"],
 ["麻辣烫猪","夹两块豆腐。","再加一把宽粉。","老板，微辣就好！"],
 ["心动猪","心里有个小鼓手。","你一靠近。","它就开始咚咚响。"],
 ["石墩猪","在街角站了一天。","今天数过了。","一共路过七只小狗。"],
 ["代码猪","最后一行写完了。","点击保存。","键盘底下掉出一粒饼干屑。"],
 ["贴贴猪","脸颊靠近一点。","再近一点。","好，暖和了。"],
 ["古代猪","竹简摊开这么长。","写了什么呀？","一份午饭菜单。"],
 ["大懒猪","枕头有点扁。","翻个面，再拍两下。","正合适，晚安。"],
 ["天使猪","光环刚擦亮。","暂时借你当台灯。","看完这页就睡哦。"],
 ["乌龟猪","绿壳背得稳稳当当。","外面下雨啦。","缩回去躲一会儿。"],
 ["跑步机猪","前方有一根胡萝卜。","我跑了整整一圈。","怎么还差一步呢？"],
 ["捏捏猪","耳朵可以轻轻捏。","脸颊也可以。","鼻子要留着呼吸呀。"],
 ["问号猪","刚刚想到一个问题。","等一下。","问题也忘了。"],
 ["弹琴猪","找到了中央的白键。","琴声往上爬。","又顺着黑键滑下来。"],
 ["种田猪","田埂上留了一排脚印。","顺着脚印走。","就能找到我的菜地。"],
 ["电台猪","这里是深夜电台。","今晚收到一封信。","信上说，早点休息。"],
 ["放假猪","今天可以慢慢吃早餐。","再给杯子续点牛奶。","太阳还没爬过窗台。"],
 ["点赞猪","拇指有点短。","只好把整只蹄子举起来。","这个赞够大吧！"],
 ["拱菜猪","白菜叶子层层叠叠。","最里面那一片。","是甜丝丝的。"],
 ["骰子猪","咕噜噜，停！","掷到几点？","那就奖励自己几颗糖。"],
 ["困困猪","眼皮又合上了。","我还听得见。","嗯……说到哪儿了？"],
 ["足球猪","球滚到草丛里。","尾巴一勾。","传给你啦，快射门！"],
 ["学车猪","座椅往前调调。","两只蹄子握好。","停稳了，刚好压线。"],
 ["降温猪","呼出去一小团白雾。","伸手接住。","消失得真快。"],
 ["饺子猪","肚子里装了好多馅。","捏紧边边。","醋碟已经准备好啦。"],
 ["欢迎猪","听到门外的脚步声。","赶紧站到门口。","欢迎回来！"],
 ["科研猪","试管里冒出小泡泡。","数到第七个。","溶液变成粉色啦。"],
 ["开会猪","大家围桌坐好。","今天只有一个议题。","午饭去哪里吃？"],
 ["瞌睡猪","透明的小泡泡。","跟着呼吸变大。","啪，醒了。"],
 ["上钩猪","鱼线那头动了一下。","快拉起来！","是只偷吃鱼饵的小猪。"],
 ["被窝猪","被角掖好了。","手脚都暖了。","留个小缝给尾巴。"],
 ["猪排饭","米饭上铺满酱汁。","旁边还有一撮卷心菜。","拌一下，开吃！"],
 ["纸牌猪","摸到一张红心。","我先把它藏好。","这张留给你。"],
 ["登山猪","石阶还剩十级。","到顶了！","山下的房子像小积木。"],
 ["融化猪","夏天太热了。","我正慢慢变成一摊。","快把我放进冰箱。"],
 ["竹笋猪","下过雨的泥土松松的。","脑袋往上一顶。","看见竹林啦。"],
 ["爬树猪","抱稳树干。","伸蹄够一下。","摘到最高那颗果子了。"],
 ["下班猪","电脑关好了。","工位收拾干净了。","外面的晚霞刚刚好。"],
 ["团圆猪","桌边多摆一副碗筷。","最后一道菜上桌。","人齐了，开饭！"],
 ["望月猪","月亮挂在树梢。","我挪了两步。","它也跟着我走。"],
 ["游戏猪","手柄分你一个。","这一关有点远。","一起跳就能过去。"],
 ["喝水猪","杯子里还剩半杯。","咕咚咕咚。","现在轮到你啦。"],
 ["毕耶猪","帽穗拨到另一边。","对着镜头笑一下。","毕耶！"],
 ["害羞猪","耳朵怎么热了？","是太阳晒的。","嗯，今天有点阴天。"],
 ["备考猪","台灯拧亮一格。","再记一个单词。","明早起来考考我。"],
 ["打滚猪","这堆落叶看起来很软。","扑通！","耳朵里进了一片秋天。"],
 ["钓鱼猪","浮漂轻轻晃了两下。","再等一会儿。","今天就钓一池晚霞。"],
 ["吃瓜猪","留了最甜的瓜心。","勺子递给你。","一起挖个小隧道。"],
 ["早八猪","书包已经背好了。","眼睛还没睁开。","靠着早饭的香味出门。"],
 ["许愿猪","蜡烛亮了一小会儿。","我把愿望藏在心里。","吹灭就生效啦。"],
 ["集邮猪","信封角落贴了座小城。","撕下来夹进册子。","下一站去哪儿？"],
 ["飞碟猪","夜空里有个粉色小点。","打开舱门。","送你一颗星星。"]
]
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
 return '<div class="pig-tools">'+cap('pigPin',was?'换回原伙伴':'设为首页伙伴','','soft')+cap('pigTickets','贴到小票',index)+'</div>'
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
 if(animate&&motionEnabled())$('.pig-print',layer)?.animate([{opacity:0,transform:'translateY(18px) rotate(-4deg)'},{opacity:1,transform:'translateY(-4px) rotate(1deg)',offset:.72},{transform:'none'}],{duration:390,easing:'ease-out'})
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
 panel('viewPig','初见这天','<div class="pig-desk">'+pigPicture(index,String(cfg.pigDiary.found[index]))+'</div>',cap('pigTickets','贴到小票',index),false,'','pigBook')
 $('.panel',layer).classList.add('pig-panel')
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
