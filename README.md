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

## ✨ Core Features (20 Local Suite Apps)

- **📝 Mono Writer (`.modoc`) & 📰 Mono Publisher & 🧩 Mono Loop**
  - Word processor with rich text spans, tables, headings, lists, page layout (`A4`/`Letter`/`Legal`), regex Find & Replace, Undo/Redo, Version History, ODT/DOCX import, and PDF/ODT/MD/TXT export.
  - Print layout studio (Newsletter, Flyer, Brochure, Card templates) with vector PDF export, plus modular block workspace pages in Mono Loop.
- **📊 Mono Sheets (`.mosheet`) & 🗄️ Mono Database**
  - Virtualized spreadsheet with 35+ formula functions, cross-sheet references, circular-reference detection (`#CIRC!`), Column/Line/Pie charts, and CSV/TSV I/O.
  - Isolated local SQLite workbench (`Mono Database`) with visual table builder, row editor, SQL runner, and CSV export.
- **🎞️ Mono Slides (`.moslide`) & 🎨 Mono Draw & 🖍️ Mono Whiteboard**
  - Multi-slide presentation editor with Presenter Mode, vector Flowchart/Org/Mind-Map/UML diagrammer (SVG & PNG export), and freehand sticky-note Whiteboard.
- **📓 Mono Notebook (`.monote`) & 📄 Mono PDF**
  - Multi-section notebook with checklists, grid/ruled pages, stylus ink, plus a local `PdfRenderer` viewer with zoom and highlight annotations.
- **📬 Mono Mail, 📅 Mono Calendar & 📇 Mono Contacts**
  - Offline local mailbox/outbox (`.eml` import/export), interactive Month/Agenda calendar (`.ics` import/export), and searchable group address book (`.vcf` vCard 3.0 import/export).
- **✅ Mono Tasks, 📋 Mono Planner, 📈 Mono Project, 📝 Mono Forms, ⚙️ Mono Automate & 🧮 Mono Math**
  - SQLite task lists, Kanban boards, Canvas Gantt scheduling with milestones & dependencies, offline survey builder + CSV export, local workflow automation, and scientific calculator/plotter.
- **📁 Mono Files & Local Backup/Restore**
  - Folder organization, file-type filtering, search, sorting, Trash recovery, and verified `.mobackup.zip` backup/restore via Storage Access Framework.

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
