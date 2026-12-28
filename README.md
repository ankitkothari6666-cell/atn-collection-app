# ATN Collection App

॥ श्री अरिहंतः नमः ॥

Mobile collection receipt app with **Cash Denomination Counter**, **Tally Matching**, **Online / UPI & Cheque**, **Party Book / Phonebook**, **WhatsApp Share**, **PDF Print**, **CSV Export**, **JSON Backup**, and optional **Google Sheet Sync**.

## Download Android App (APK)

- **Download Page (Recommended):** [ATN Collection Download Page](https://ankitkothari6666-cell.github.io/atn-collection-app/download.html)
- **Direct APK Download (v9.1):** [ATN-Collection.apk](https://ankitkothari6666-cell.github.io/atn-collection-app/ATN-Collection.apk)
- **Live Web App (Browser / iPhone):** https://ankitkothari6666-cell.github.io/atn-collection-app/

### Android Install Steps
1. Tap the **Download ATN-Collection.apk** link above on your Android phone.
2. Open the downloaded `.apk` file.
3. If prompted, allow **Install unknown apps** for your browser / Files app.
4. Tap **Install**.
5. Open **ATN Collection**, go to **सेटिंग**, set your name, and optionally paste your Google Apps Script URL (`CLOUD_SHEET_URL`).

## Features
- Locked auto-incrementing receipt numbers
- Cash counter with `₹500, ₹200, ₹100, ₹50, ₹20, ₹10, ₹5, ₹1` steppers + Extra Cash
- Live Tally reconciliation (`Matched` / `अधिक` / `कम`)
- Online / UPI and Cheque (with date)
- Built-in **Party Book** (auto-saves every party + `.vcf` import) + native Android Phonebook picker
- One-tap WhatsApp receipt & collector summary sharing
- Native Android Print / Save as PDF report and CSV export
- Collector / Date / Party search filters
- JSON Backup Export / Import
- Works completely offline (optional Google Sheet sync)

## Building the APK
Set `KEYSTORE_PASS` in your environment and run:
```bash
KEYSTORE_PASS=your_password ./build.sh
```
