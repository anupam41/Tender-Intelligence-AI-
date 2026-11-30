# 🚀 Tender Intelligence AI (Tender Radar)

[![Android SDK](https://img.shields.io/badge/Android-SDK%2035-brightgreen.svg)](https://developer.android.com)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![OpenRouter AI](https://img.shields.io/badge/AI-OpenRouter%20%2F%20GPT%20%2F%20Claude-blue.svg)](https://openrouter.ai)
[![Room DB](https://img.shields.io/badge/Database-Room%20SQLite-yellow.svg)](https://developer.android.com/training/data-storage/room)
[![WorkManager](https://img.shields.io/badge/Sync-WorkManager-purple.svg)](https://developer.android.com/topic/libraries/architecture/workmanager)
[![OCR](https://img.shields.io/badge/OCR-Google%20ML%20Kit-red.svg)](https://developers.google.com/ml-kit)

**Tender Intelligence AI** is a native, high-performance Android prototype and intelligence workspace designed for discovering, filtering, parsing, and analyzing Indian industrial equipment tenders (GeM & industrial fabrication/heat transfer contracts).

---

## ✨ Core Features

1. **Intelligent GeM Tender Discovery**
   - Multi-batch equipment scanning across official GeM public bid listings.
   - Rigorous filtering pipeline for equipment categories (Heat Exchangers, Condensers, Coolers, Pressure Vessels, Tube Bundles, Heaters, etc.).
   - Negative keyword rejection and automatic deadline/status verification.

2. **Advanced Document & PDF Reader with OCR**
   - Built-in PDF parsing via Apache PDFBox for Android.
   - **OCR Fallback**: Automatically processes scanned PDFs and image-based specifications using Google ML Kit Text Recognition.

3. **AI-Powered Technical Assessment**
   - Seamless integration with **OpenRouter AI** (GPT-4o, Claude 3.5 Sonnet, Llama 3, etc.) for deep technical scope and compliance analysis.
   - Structured evaluations including relevance verdicts, scope breakdown, fabrication fit, missing specifications, risks, and quotation recommendations.
   - Secure API key management backed by **Android KeyStore** and AES/GCM encryption (`OmniSecret`).

4. **Robust Storage & Background Sync**
   - Structured local database powered by **Room SQLite** for shortlists and AI review records.
   - Background periodic checks and deadline tracking via Android **WorkManager** (`TenderSyncWorker`).

5. **Professional Reports & Exports**
   - Standards-based WordprocessingML `.docx` report generation without third-party dependencies (`TenderWordExport`).
   - CSV export for spreadsheets and offline review.

---

## 🛠️ Technology Stack

- **Language:** Java 17
- **Platform:** Android SDK 35 (Min SDK 26)
- **PDF & OCR:** Apache PDFBox, Google ML Kit Text Recognition
- **Database & Sync:** Android Room, WorkManager
- **AI Integration:** OpenRouter API over HTTPS
- **UI & Theme:** Material Design 3, Dynamic Color Support, WebView

---

## 📂 Project Structure

```text
Tender-Intelligence-AI/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/tenderintelligence/ai/
│   │   │   │   ├── MainActivity.java
│   │   │   │   ├── GemBrowserActivity.java
│   │   │   │   ├── TenderSearch.java
│   │   │   │   ├── TenderFilter.java
│   │   │   │   ├── TenderDetails.java
│   │   │   │   ├── PdfTenderReader.java
│   │   │   │   ├── EquipmentKeywords.java
│   │   │   │   ├── TenderWordExport.java
│   │   │   │   ├── TenderEntity.java
│   │   │   │   ├── TenderDao.java
│   │   │   │   ├── TenderDatabase.java
│   │   │   │   └── TenderSyncWorker.java
│   │   │   ├── res/
│   │   │   └── AndroidManifest.xml
│   │   └── test/
│   │       └── java/com/tenderintelligence/ai/
│   │           ├── EquipmentKeywordsTest.java
│   │           ├── TenderFilterTest.java
│   │           └── TenderDetailsTest.java
├── docs/
│   ├── ROADMAP.md
│   └── HTML_MIGRATION_AUDIT.md
└── build.gradle
```

---

## 🚀 Building & Testing

### Running Unit Tests
```bash
./gradlew test
```

### Building Debug APK
```bash
./gradlew assembleDebug
```
Download the `app-debug.apk` artifact from the build output directory and install on an Android device (Android 8.0+).

---

## 📄 License & Disclaimer

- AI models provide provisional assistance; users must independently verify full buyer technical specifications, drawings, eligibility criteria, and closing dates on official portals (GeM / CPPP) prior to quotation.
- Never commit raw API keys to version control.
