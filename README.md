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
- **Unified Minimalist Design:** Built with Mono Dark (`#101010`), Mono Light (`#F7F7F7`), System Theme, and customizable accent tokens for phones, foldables, and tablets.

---

## ✨ Core Features

- **📝 Mono Writer (`.modoc`)**
  - Rich text span formatting (Bold, Italic, Underline, Strikethrough, Font Family, Size, Color, Highlight).
  - Headings, Quotes, Code blocks, Alignment, Line Spacing, Bulleted & Numbered lists, Indentation, and editable Tables.
  - Page Size (`A4`, `Letter`, `Legal`), Portrait/Landscape, Margins, Headers/Footers, Page Numbers, Review Comments, Read-Only mode, Regex Find & Replace, Undo/Redo, Autosave, Crash Recovery, and Version History.
  - Local ODT/DOCX/MD/TXT import and PDF/ODT/MD/TXT export.
- **📊 Mono Sheets (`.mosheet`)**
  - Virtualized sparse-grid spreadsheet renderer with multi-sheet tabs, frozen header rows, and column sorting.
  - Original recursive-descent formula engine supporting 35+ functions (`SUM`, `AVERAGE`, `MIN`, `MAX`, `MEDIAN`, `COUNT`, `COUNTA`, `COUNTIF`, `IF`, `IFERROR`, `AND`, `OR`, `NOT`, `XOR`, `ROUND`, `SQRT`, `POWER`, `VLOOKUP`, `PMT`, text/date functions), cross-sheet references, and circular-reference detection (`#CIRC!`).
  - Built-in Column, Line, and Pie charts plus CSV/TSV import & export.
- **🎞️ Mono Slides (`.moslide`)**
  - Multi-slide deck editor with themes, layout presets, text boxes, shapes, speaker notes, and full-screen Presenter Mode with slide timer and transitions.
- **📓 Mono Notebook (`.monote`)**
  - Sections, pages, checklists, page backgrounds (Blank, Ruled, Grid, Dot Grid), and freehand touch/stylus ink canvas.
- **📄 Mono PDF**
  - Local `PdfRenderer` viewer with SAF file opening, zoom, page rotation, page navigation, and freehand highlight ink overlay.
- **✅ Mono Tasks & 🧮 Mono Math**
  - Local SQLite task manager with priorities, categories, and progress tracking.
  - Scientific expression evaluator, unit converter, and `y = f(x)` canvas function plotter.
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
