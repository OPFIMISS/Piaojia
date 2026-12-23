# Piaojia · 票夹

[简体中文](README.md) · English　|　[Download Android 3.0.0](https://github.com/OPFIMISS/Piaojia/releases/download/v3.0.0/Piaojia-3.0.0.apk) · [Releases](https://github.com/OPFIMISS/Piaojia/releases)

Piaojia turns WeChat Pay and Alipay transactions into a browsable collection of receipts. The ledger and OCR run locally. Everyday bookkeeping works offline without an account. The app interface is in Simplified Chinese.

[Version 4.5.0](docs/releases/4.5.0.md) keeps the verified payment-merchant recognition path, records the evidence used for a merchant, clarifies Alipay payments made with a bound bank card, and adds local Daily Piglet card export and sharing. Service connection activity is visible after an update. The download above points to the public 3.0.0 release.

<p align="center">
<img src="docs/images/v4-home.png" width="31%" alt="Overview"> <img src="docs/images/v4-almanac.png" width="31%" alt="Lunar calendar"> <img src="docs/images/v4-wallet.png" width="31%" alt="Wallet">
</p>

<p align="center">
<img src="docs/images/sketchbook.png" width="31%" alt="Sketchbook"> <img src="docs/images/shop.png" width="31%" alt="Merchant receipts"> <img src="docs/images/piglet.png" width="31%" alt="Daily Piglet">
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

Screenshots use a fictional ledger. Choose from six themes. Sketchbook puts day and night illustrations on the receipt and keeps your wallpaper visible.

## Getting started

Install the APK on Android 8.0 or later with an ARM64 or ARMv7 processor. Install over an earlier release with the same signature to keep your ledger and preferences. Export an encrypted backup before uninstalling or switching phones.

1. Open the robot icon on the overview. Notification access can record completed automatic payments from the alert alone, including charges with no visible payment screen. The optional accessibility service reads WeChat and Alipay results. Piaojia can match later notification updates and fields that appear at different times in the same payment window.
2. On Android 14 and later, payment-window OCR and early recognition are separate opt-ins. Images stay in memory. Unmatched results expire within five seconds. A scan already linked to a payment can finish within 15 seconds of the original entry. Window OCR can only complete an existing payment.
3. Run the on-device recognition check from the automatic capture panel. The local log keeps the last 100 processing steps and omits merchant names, amounts, notification text and images. Open a receipt to see its log. You can pause logging, clear it or copy a redacted report.
4. Choose silent capture, a compact banner or quick category editing. Hold to pause and swipe up to dismiss. System notifications provide a fallback.

After an update or reboot, open **钱包 → 自动记账** to check each service. If a granted service stays disconnected, tap **重试连接**. **复制诊断** copies a report without ledger data. If Android still has not bound the accessibility service, re-enable **票夹 · 支付结果** in system settings. Protected windows, hidden alerts and background restrictions can prevent capture.

For bank alerts, enable **钱包 → 自动记账 → 银行短信通知** separately. This device-only option is off by default. It uses new bank notifications from the default SMS app without accessing the inbox or requesting SMS permissions. Matching wallet and bank alerts can be combined. Uncertain duplicates go to review.

## Filling in missing merchants

- Open a receipt and choose **快速补商户**. When a payment page provides a clear merchant but no verifiable amount, the suggestion stays in memory for up to ten minutes. You can also pick a recent merchant or one you paid the same amount. Confirm the name before saving.
- Choose **自动记账 → 待补商户 → 从官方账单补商户** for extracted WeChat or Alipay CSV and XLSX statements. Piaojia checks the channel, direction, amount and transaction ID. When an ID is missing, both sides must have a single match within 90 seconds. Confirming a selection preserves the time, amount and any category you chose.
- A screenshot can fill a missing merchant directly when the date, minute, amount and direction uniquely match a captured receipt and the channels are compatible. A time without a date can only match an unambiguous entry from today. Already named or manually edited receipts are protected.

## Ledger balances

Balances are calculated locally. By default, a ¥2 card payment through Alipay reduces the Alipay ledger balance from ¥20 to ¥18. The card balance stays unchanged. WeChat Pay follows the same rule. Direct card charges still go to the card account.

Choose the account for each wallet in **钱包 → 扣款规则**, or select **按付款方式** to follow the detected funding method. Rules apply to future expenses and refunds. Under **钱包 → 核对绑卡支出**, preview each eligible card payment before moving it to a wallet. Use **待分配账户** for entries without an account.

## Features

In [3.9.1](docs/releases/3.9.1.md), pull down at the top of the overview to see today’s net spending and entry count. Hold the slime or tap **＋ → 今日小票** for a daily receipt. Swipe between days, fill in missing merchants or add an entry for that day. The **＋** menu can draft a new expense from frequent merchants in the past 30 days. It is recorded only when you save.

- Review screenshots, long images, CSV and XLSX statements before import. PP-OCRv4 reads text and PP-OCRv6 Small checks uncertain results.
- The overview shows the last seven calendar days of posted entries. The calendar shows 14 days ending today or on a selected past date, including across month and year boundaries.
- Rank merchants by payment count or net spending. Browse receipts, see linked refunds and start a new entry from a previous payment.
- Open **钱包 → 每日猪猪** for a daily PigHub sticker. Collect all 346 before repeats, set a home companion or decorate a receipt from the last seven days.
- Merchant rules can match a name substring, so a rule such as `XX Water → Water fee` keeps later payments from the same company in that category.
- Automatic and manual merchant icons include QQ Music, PayPal, Pinduoduo, Taobao, JD, Railway 12306, Meituan, Ele.me and DiDi.
- Search transactions, track category budgets, refunds and transfers. Set a default currency and record actual CNY amounts for reports.
- Schedule phone bills, rent, utilities and subscriptions. Link an existing payment or enter the actual cost when it varies.
- Use biometric locking, hidden balances, home-screen widgets and an illustrated daily fortune with a 30-day history.

## Privacy and building

The ledger stays in private app storage. Imports read selected files only. LAN sync, WebDAV backups and AI providers are optional. Review content before sending an AI request. Keep your backup password safe. CSV exports are plain text.

The [PigHub](https://pighub.top/#/) stickers work offline. The package includes 346 cached stickers. See the [image credits](app/src/main/assets/licenses/PigHub.txt) and the maintainable [catalog](tools/pighub-catalog.json). The project only forwards images for display and local caching. It does not represent PigHub or any image author and makes no ownership claim. Tapping **今日客串** requests one image from the site without sending ledger data. The separate site link opens the system browser.

Install JDK 17 and Android SDK 36. Run `./gradlew :app:assembleDebug` or `gradlew.bat :app:assembleDebug` on Windows. Local builds use a separate signing key. Run `python tools/package-preview.py` for the offline demo.

[Third-party notices](app/src/main/assets/licenses/NOTICE-3.0.txt) · [Licenses](app/src/main/assets/licenses). Thanks to PaddleOCR, RapidOCR, ONNX Runtime, Lucide, Simple Icons, LobeHub Icons and IconLibrary. Logos belong to their respective owners.
