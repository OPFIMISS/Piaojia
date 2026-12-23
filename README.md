# 票夹 · Piaojia

简体中文 · [English](README.en.md)　｜　[下载 Android 3.0.0](https://github.com/OPFIMISS/Piaojia/releases/download/v3.0.0/Piaojia-3.0.0.apk) · [所有版本](https://github.com/OPFIMISS/Piaojia/releases)

票夹把微信、支付宝的付款结果整理成一张张可以翻看的小票。账本和文字识别留在手机上，日常记账无需注册或联网。

[4.5.0 更新说明](docs/releases/4.5.0.md) · 保留已验证的支付商户识别链路，账单详情显示商户依据，支付宝绑定银行卡的记账关系更清楚。每日猪猪支持手绘文案、保存和分享卡片，自动记账服务增加连接活动诊断。页首 APK 链接指向已公开发布的 3.0.0。

<p align="center">
<img src="docs/images/v4-home.png" width="31%" alt="概览与每日猪猪"> <img src="docs/images/v4-almanac.png" width="31%" alt="农历与节气"> <img src="docs/images/v4-wallet.png" width="31%" alt="钱包与资金账户">
</p>

<p align="center">
<img src="docs/images/sketchbook.png" width="31%" alt="手绘本"> <img src="docs/images/shop.png" width="31%" alt="商户小票"> <img src="docs/images/piglet.png" width="31%" alt="每日猪猪">
</p>
<p align="center">
<img src="docs/images/coast.png" width="31%" alt="晴海 / Coast"> <img src="docs/images/night.png" width="31%" alt="星夜 / Night"> <img src="docs/images/letter.png" width="31%" alt="信笺 / Letter">
</p>
<p align="center">
<img src="docs/images/calendar.png" width="31%" alt="日历 / Calendar"> <img src="docs/images/report.png" width="31%" alt="报告 / Reports"> <img src="docs/images/bills.png" width="31%" alt="周期账单 / Recurring bills">
</p>
<p align="center">
<img src="docs/images/merchant.png" width="31%" alt="补充商户 / Merchant correction"> <img src="docs/images/fortune.png" width="31%" alt="每日一签 / Fortune"> <img src="docs/images/draw.png" width="31%" alt="宜忌 / Daily suggestions">
</p>

以上为演示账本。在「钱包 → 设置 → 外观与个性」可选纸票、信笺、青瓷、云锦、晴海和手绘本。手绘本的早市与夜市插画随明暗模式切换，保留自定义壁纸。

## 安装与自动记账

支持 Android 8.0 及以上的 ARM64、ARMv7 手机。下载 APK 后直接覆盖安装同签名旧版，保留账本和主题。换机或卸载前，请在「钱包 → 数据与备份」导出加密备份。

1. 点概览右上角机器人，按需开启通知记账和无障碍记账。允许支付应用显示通知详情。已实际扣费的免密支付、自动代扣和支付分通知可独立入账，无需打开支付结果页面。票夹也会核对后续通知和同一支付窗口分次出现的收款方、金额与完成标志。
2. Android 14 及以上可单独开启「支付窗口识图」，并选择是否「提前识别支付成功页」。这两项默认关闭。图像只在本机内存处理。尚未匹配的识图结果最多等候 5 秒，已匹配原账的任务可在入账后 15 秒内完成。识图只补原账。
3. 在「自动记账 → 识别自检」运行本机样张。账单详情可查看本笔识别日志。「商户识别日志」保留最近 100 条本机处理记录，可暂停、清空或复制脱敏诊断。日志不含商户名、金额、通知原文和图片。
4. 可选静默、顶部小票或悬浮编辑。按住小票暂停，上滑收起。未授权悬浮窗时可改发系统通知。

覆盖安装或重启后，打开「钱包 → 自动记账」可查看两条服务的连接状态。显示「已授权 · 连接中」时请稍等。持续未连接时可点「重试连接」，再点「复制诊断」取得脱敏状态。若系统一直未绑定无障碍，可在系统设置重新启用「票夹 · 支付结果」。受保护窗口、隐藏通知和系统后台限制可能导致漏记。

只有银行卡短信时，可以另行开启「钱包 → 自动记账 → 银行短信通知」。该选项默认关闭，只处理系统默认短信应用新发出的银行交易通知，无需读取短信权限，不访问收件箱。银行卡和支付应用都发来通知时，票夹会尝试匹配原账。无法区分的同额交易进入「待确认」。

## 补充商户

[识别链路与回归检查](docs/merchant-recognition.md) · [已验证的 3.9.1 源码](https://github.com/OPFIMISS/Piaojia/tree/v3.9.1)

- 单笔可点「商户待补充 → 快速补商户」。支付成功页只读到明确商户、未能核对金额时，候选仅在内存保留最多 10 分钟。历史同额商户和最近交易供参考，选定后需确认保存。
- 多笔可到「自动记账 → 待补商户 → 从官方账单补商户」，选择解压后的微信或支付宝 CSV、XLSX。票夹先核对渠道、收支方向和金额，再核对交易号。缺少可比交易号时，仅列出相差不超过 90 秒且双方都唯一的匹配。勾选后只更新原账，保留时间、金额和已选分类。
- 普通截图、多选和长截图都能补全已有自动账。截图与唯一原账的日期、分钟、金额和收支方向一致，且渠道不冲突时，直接补上缺少的商户。只有时分时，仅自动匹配当天且在账本中没有歧义的记录。已有商户、手动修改和冲突候选不会被覆盖。

## 账本余额

首页和钱包显示本地账本余额。默认情况下，支付宝绑卡付 2 元，支付宝从 20 元变成 18 元，银行卡账本余额不变。微信支付同理。单独刷卡仍记到银行卡。

在「钱包 → 扣款规则」可分别指定微信、支付宝的记账账户，也可选「按付款方式」。规则只影响后续支出和退款。旧版自动记在银行卡上的绑卡消费，可从「钱包 → 核对绑卡支出」逐笔预览、保存。仍未指定账户的流水可在「待分配账户」中处理。

## 日常功能

[3.9.1 交互更新](docs/releases/3.9.1.md) · 在概览顶部下拉，查看今日净支出和笔数。长按史莱姆或点「＋ → 今日小票」，可左右滑动查账、补商户或补记当天的消费。「＋」面板也能从近 30 天的常用商户起草一笔新账，保存后才入账。

- 在本机识别截图、长图，导入 CSV 或 XLSX，核对后批量入账。PP-OCRv4 初读，PP-OCRv6 Small 按需复核。
- 首页列出近 7 天的已入账记录，日历默认列出近 14 天。选择过去的日期可查看截至当天的 14 天流水，跨月和跨年连续显示。
- 「报告 → 商户排行」可按付款次数或净支出排序，点进店铺查看小票、关联退款或再记一笔。
- 「钱包 → 每日猪猪」每天拆一张 PigHub 贴纸。346 款集齐前不重复，贴纸簿可查看「好结局」系列，可以设为首页伙伴，也可以贴到近 7 天的小票上。
- 在「钱包 → 设置 → 分类与规则 → 商户规则」中输入商户全称或关键词，后续名称包含该文字的支付会自动归入对应分类，例如设置「XX水利 → 水费」后可持续归类。
- 自动匹配和手动选择支持 QQ 音乐、PayPal、拼多多、淘宝、京东、铁路 12306、美团、饿了么、滴滴等常用应用。
- 支持搜索、分类预算、收支报告、退款和账户互转。可设置默认原币，按实际人民币金额汇总。
- 话费、房租、水电和订阅可按期提醒，金额不固定时支持登记实付或关联已有支出。
- 支持应用锁、生物识别、金额隐藏、桌面小组件和每日一签。签簿保留近 30 天的宜忌。

## 隐私与构建

账本位于应用私有目录。图片导入只读取所选文件。局域网同步、WebDAV 和 AI 服务均为可选功能。AI 请求发送前会展示内容。备份密码由你保管，CSV 是明文。

每日猪猪使用 [PigHub](https://pighub.top/#/) 图片，内置 346 张贴纸离线可用。[图片来源清单](app/src/main/assets/licenses/PigHub.txt) 和可维护目录 [tools/pighub-catalog.json](tools/pighub-catalog.json) 随源码提供。项目只作图片转发展示与本地缓存，不代表 PigHub 或任何图片原作者，不主张图片权利。只有点击「今日客串」才会向该站点请求当日图片，请求不含账本数据。点击站点链接会打开系统浏览器。

使用 JDK 17、Android SDK 36，在项目目录运行 `./gradlew :app:assembleDebug`，Windows 使用 `gradlew.bat :app:assembleDebug`。自编译版本使用自己的签名。运行 `python tools/package-preview.py` 生成离线演示。

[第三方资源与许可](app/src/main/assets/licenses/NOTICE-3.0.txt) · [许可证目录](app/src/main/assets/licenses)。感谢 PaddleOCR、RapidOCR、ONNX Runtime、Lucide、Simple Icons、LobeHub Icons 及 IconLibrary。品牌标志归各自权利人所有。
