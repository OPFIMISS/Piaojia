# Piaojia · 票夹

[简体中文](README.md) · English　|　[Download Android 3.0.0](https://github.com/OPFIMISS/Piaojia/releases/download/v3.0.0/Piaojia-3.0.0.apk) · [Releases](https://github.com/OPFIMISS/Piaojia/releases)

Piaojia turns WeChat Pay and Alipay transactions into a browsable collection of receipts. The ledger and OCR run locally. Everyday bookkeeping works offline without an account. The app interface is in Simplified Chinese.

<p align="center">
<img src="docs/images/coast.png" width="31%" alt="晴海 / Coast"> <img src="docs/images/night.png" width="31%" alt="星夜 / Night"> <img src="docs/images/letter.png" width="31%" alt="信笺 / Letter">
</p>
<p align="center">
<img src="docs/images/calendar.png" width="31%" alt="日历 / Calendar"> <img src="docs/images/report.png" width="31%" alt="报告 / Reports"> <img src="docs/images/bills.png" width="31%" alt="周期账单 / Recurring bills">
</p>
<p align="center">
<img src="docs/images/merchant.png" width="31%" alt="补充商户 / Merchant correction"> <img src="docs/images/fortune.png" width="31%" alt="每日一签 / Fortune"> <img src="docs/images/draw.png" width="31%" alt="宜忌 / Daily suggestions">
</p>

Screenshots use a fictional ledger. Choose between five themes, including a coastal train journey with day and night illustrations.

## Getting started

Install the APK on Android 8.0 or later with an ARM64 or ARMv7 processor. Install over an earlier release with the same signature to keep your ledger and preferences. Export an encrypted backup before uninstalling or switching phones.

1. Open the robot icon on the overview. Notification access reads transaction alerts. The optional accessibility service reads payment results from WeChat and Alipay. Matching events are combined when possible.
2. Android 14 and later support optional payment-window OCR. Early recognition requires separate consent. Images are processed in memory on the device. A merchant and amount can be held for up to five seconds to match an entry. A window image alone cannot create a charge.
3. Open an incomplete receipt, choose a payment screenshot, edit the merchant and tap **保存到原账** to update the original entry. The amount, time, account and existing category stay intact.
4. Choose silent capture, a compact banner or quick category editing. Hold to pause and swipe up to dismiss. System notifications provide a fallback.

Android may retain permission without reconnecting the accessibility service after an update. If it stays disconnected, re-enable **票夹 · 支付结果** in system settings. Protected windows, hidden alerts and background restrictions can prevent capture.

## Features

- Review screenshots, long images, CSV and XLSX statements before import. PP-OCRv4 reads text and PP-OCRv6 Small checks uncertain results.
- Browse the calendar, search transactions, track category budgets, refunds and transfers. Set a default currency and record actual CNY amounts for reports.
- Schedule phone bills, rent, utilities and subscriptions. Link an existing payment or enter the actual cost when it varies.
- Use biometric locking, hidden balances, home-screen widgets and an illustrated daily fortune with a 30-day history.

## Privacy and building

The ledger stays in private app storage. Imports read selected files only. LAN sync, WebDAV backups and AI providers are optional. Review content before sending an AI request. Keep your backup password safe. CSV exports are plain text.

Install JDK 17 and Android SDK 36. Run `./gradlew :app:assembleDebug` or `gradlew.bat :app:assembleDebug` on Windows. Local builds use a separate signing key. Run `python tools/package-preview.py` for the offline demo.

[Third-party notices](app/src/main/assets/licenses/NOTICE-3.0.txt) · [Licenses](app/src/main/assets/licenses). Thanks to PaddleOCR, RapidOCR, ONNX Runtime, Lucide, Simple Icons, LobeHub Icons and IconLibrary. Logos belong to their respective owners.
