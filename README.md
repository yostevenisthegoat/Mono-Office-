# 📱 MonoOffice

**Your Office. Your Device. Your Data.**  
100% Free • Open Source • Offline-First • Zero Ads • Zero Cloud Dependencies

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/Platform-Android_7.0%2B-green.svg)](#%EF%B8%8F-tech-stack--requirements)
[![Offline First](https://img.shields.io/badge/Network-100%25_Offline-brightgreen.svg)](#%EF%B8%8F-tech-stack--requirements)

---

## 📖 About The App

**MonoOffice** is an original, free, open-source, offline-capable office productivity suite for Android built from the ground up with Kotlin and Jetpack Compose.

Unlike cloud-locked office suites, MonoOffice keeps every document, spreadsheet, presentation, notebook, task, and backup **100% on your device**. The core APK declares **zero `INTERNET` permission**, contains **no advertisements, no subscriptions, no mandatory accounts, and no telemetry**, and stores documents in open, versioned ZIP package formats (`.modoc`, `.mosheet`, `.moslide`, `.monote`) with SHA-256 integrity verification.

### Key Benefits
- **100% Local & Private:** All document editing, formula calculation, PDF rendering, and backups happen directly on your Android device.
- **No Lock-In:** Import and export standard open formats locally via Android Storage Access Framework (ODT, DOCX text extraction, CSV, TSV, Markdown, TXT, PDF).
- **Custom Mono Design System:** Customize Theme Mode (System / Dark / Light), Surface Style (Classic Mono, OLED Black, Warm Paper, High Contrast), Corner Geometry (Sharp, Balanced, Soft), UI Density, and Accent Presets + Custom `#RRGGBB` Hex Picker.

---

## ✨ Core Features (23 Local Suite Apps)

- **📝 Mono Writer Pro (`.modoc`) & 📰 Mono Publisher Pro & 🧩 Mono Loop**
  - Word processor with Track Changes (Accept/Reject diffs), Threaded Comments, Auto Table of Contents, Styles Gallery, Header/Footer, Footnotes, Word Count, Mail Merge (`{{Field}}` from Contacts/CSV), ODT/DOCX import, and DOCX/ODT/PDF/MD/TXT export.
  - Multi-page print layout studio (`Mono Publisher`) with vector multi-page PDF export, plus modular block workspace pages in `Mono Loop`.
- **📊 Mono Sheets Pro (`.mosheet`) & 🗄️ Mono Database & 🗂️ Mono Lists**
  - Spreadsheet with 35+ formulas, cross-sheet references, Freeze Panes, Sort & AutoFilter, Data Validation dropdowns, Conditional Formatting & Data Bars, Pivot Table Summaries, Goal Seek Solver, Cell Notes, Charts, and CSV/TSV I/O.
  - Isolated local SQLite workbench (`Mono Database`) and structured `Mono Lists` tracker with Issue/Inventory/Expense templates and Grid/Board/Gallery views + CSV export.
- **🎞️ Mono Slides Pro (`.moslide`) & 🎨 Mono Draw Pro & 🖍️ Mono Whiteboard**
  - Presentation editor with Slide Master branding, SmartAlign snap guides, Presenter Mode with live timer, slide reordering, and 16:9 vector PDF handouts export.
  - Vector diagrammer (`Mono Draw`) with Snap-to-Grid, Swimlane bands, Layer visibility, SVG/PNG export, plus freehand `Mono Whiteboard`.
- **📓 Mono Notebook Pro (`.monote`) & 📄 Mono PDF Pro & 📷 Mono Lens**
  - Notebook with cross-notebook Search, Tags, Audio Memo recording/playback, checklists, ink canvas, and Markdown/PDF page export.
  - Local `PdfRenderer` + `PdfDocument` Pro suite: Merge PDFs, Split/Extract pages, Page Organizer (reorder/rotate), Digital Handwritten Signature stamps, fillable form text boxes, and flattened PDF export.
  - `Mono Lens` CameraX document scanner + photo picker with crop/rotation/B&W scan enhancement and multi-page PDF export.
- **🎬 Mono Clipchamp**
  - 100% local video trimmer & storyboard tool using native Android `MediaExtractor` / `MediaMuxer` with timeline thumbnail strip, title card overlay, trimmed MP4 export, and Storyboard PDF export.
- **📬 Mono Mail Pro, 📅 Mono Calendar Pro & 📇 Mono Contacts Pro**
  - Offline mailbox with automated Inbox Rules, custom Email Signatures, and `.eml` I/O; Day/3-Day/Agenda/Month Calendar with local reminder alarms and `.ics` I/O; Address Book with Duplicate Merge and `.vcf` vCard 3.0 I/O.
- **✅ Mono Tasks, 📋 Mono Planner Pro, 📈 Mono Project Pro, 📝 Mono Forms, ⚙️ Mono Automate & 🧮 Mono Math**
  - SQLite tasks, Kanban Planner with column WIP limits & card checklists, Gantt Project with Critical Path highlighting & CSV export, offline survey builder, local workflow automation, and scientific calculator/plotter.
- **📁 Mono Files & Local Backup/Restore**
  - Folder organization, search, Trash recovery, and verified `.mobackup.zip` backup/restore via Storage Access Framework.

---

## 📥 Quick Download & Installation

1. Open the **[GitHub Releases](../../releases/latest)** page for this repository.
2. Under **Assets**, download the latest **`MonoOffice-v*.apk`** file directly to your Android device.
3. Enable **Install Unknown Apps** on Android (one-time setup):
   - **Option A:** Tap the downloaded `.apk` file in your browser or Files app, then tap **Settings** when prompted and toggle **Allow from this source** ON.
   - **Option B:** Open **Android Settings → Apps → Special app access → Install unknown apps**, select your browser or file manager, and enable **Allow from this source**.
4. Tap **Install** to install MonoOffice and launch it completely offline.

---

## 🛠️ Tech Stack & Requirements

- **Minimum Android Version:** Android 7.0 Nougat (`minSdk = 24`)
- **Target / Compile SDK:** Android 16 (`targetSdk = 36`, `compileSdk = 36`)
- **UI & Architecture:** Kotlin, Jetpack Compose, Material 3, MVVM + Repository Pattern, Navigation Compose
- **Local Persistence:** Room (SQLite), Android DataStore Preferences, Atomic ZIP Packages + SHA-256 checksums, Storage Access Framework
- **Build Toolchain:** Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Temurin JDK `17`

---

## 📄 License

MonoOffice is open-source software licensed under the **[Apache License 2.0](LICENSE)**.
