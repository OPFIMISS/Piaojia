# 票夹 · Piaojia

简体中文 · [English](README.en.md)　｜　[下载 Android 3.0.0](https://github.com/OPFIMISS/Piaojia/releases/download/v3.0.0/Piaojia-3.0.0.apk) · [所有版本](https://github.com/OPFIMISS/Piaojia/releases)

票夹把微信、支付宝的付款结果整理成一张张可以翻看的小票。账本和文字识别留在手机上，日常记账无需注册或联网。

<p align="center">
<img src="docs/images/coast.png" width="31%" alt="晴海 / Coast"> <img src="docs/images/night.png" width="31%" alt="星夜 / Night"> <img src="docs/images/letter.png" width="31%" alt="信笺 / Letter">
</p>
<p align="center">
<img src="docs/images/calendar.png" width="31%" alt="日历 / Calendar"> <img src="docs/images/report.png" width="31%" alt="报告 / Reports"> <img src="docs/images/bills.png" width="31%" alt="周期账单 / Recurring bills">
</p>
<p align="center">
<img src="docs/images/merchant.png" width="31%" alt="补充商户 / Merchant correction"> <img src="docs/images/fortune.png" width="31%" alt="每日一签 / Fortune"> <img src="docs/images/draw.png" width="31%" alt="宜忌 / Daily suggestions">
</p>

以上为演示账本。可在「钱包 → 设置 → 外观与个性」选择纸票、信笺、青瓷、云锦或晴海。

## 安装与自动记账

支持 Android 8.0 及以上的 ARM64、ARMv7 手机。下载 APK 后直接覆盖安装同签名旧版，保留账本和主题。换机或卸载前，请在「钱包 → 数据与备份」导出加密备份。

1. 点概览右上角机器人，按需开启通知记账和无障碍记账。允许支付应用显示通知详情。通知带来金额，支付结果页可提供商户，同一笔交易会尝试合并。
2. Android 14 及以上可在「支付窗口识图」单独开启「提前识别支付成功页」并保存。此项默认关闭。窗口图像只在本机处理，商户和金额最多暂存 5 秒等候匹配，图片不会独立生成支出。
3. 商户缺失时点开原账，选「从截图补商户」，核对名称后点「保存到原账」。保留时间、金额、账户和已选分类。
4. 可选静默、顶部小票或悬浮编辑。按住小票暂停，上滑收起。未授权悬浮窗时可改发系统通知。

覆盖安装后会自动复查授权与服务连接。若一直显示「已授权 · 未连接」，请在系统无障碍设置重新启用「票夹 · 支付结果」。受保护窗口、隐藏通知和系统后台限制可能导致漏记。

## 日常功能

- 在本机识别截图、长图，导入 CSV 或 XLSX，核对后批量入账。PP-OCRv4 初读，PP-OCRv6 Small 按需复核。
- 日历、搜索、分类预算、收支报告、退款和账户互转。可设置默认原币，按实际人民币金额汇总。
- 话费、房租、水电和订阅可按期提醒，金额不固定时支持登记实付或关联已有支出。
- 支持应用锁、生物识别、金额隐藏、桌面小组件和每日一签。签簿保留近 30 天的宜忌。

## 隐私与构建

账本位于应用私有目录。图片导入只读取所选文件。局域网同步、WebDAV 和 AI 服务均为可选功能。AI 请求发送前会展示内容。备份密码由你保管，CSV 是明文。

使用 JDK 17、Android SDK 36，在项目目录运行 `./gradlew :app:assembleDebug`，Windows 使用 `gradlew.bat :app:assembleDebug`。自编译版本使用自己的签名。运行 `python tools/package-preview.py` 生成离线演示。

[第三方资源与许可](app/src/main/assets/licenses/NOTICE-3.0.txt) · [许可证目录](app/src/main/assets/licenses)。感谢 PaddleOCR、RapidOCR、ONNX Runtime、Lucide、Simple Icons、LobeHub Icons 及 IconLibrary。品牌标志归各自权利人所有。
