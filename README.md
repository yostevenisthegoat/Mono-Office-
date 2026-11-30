# 📱 MonoOffice

**Your Office. Your Device. Your Data.**  
100% Free • Open Source • Offline-First • Zero Ads • Zero Cloud Dependencies

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/Platform-Android_7.0%2B-green.svg)](#%EF%B8%8F-tech-stack--requirements)
[![Offline First](https://img.shields.io/badge/Network-100%25_Offline-brightgreen.svg)](#%EF%B8%8F-tech-stack--requirements)

---

## 📖 About The App

**MonoOffice** is an original, free, open-source, offline-capable office productivity suite for Android built from the ground up with Kotlin and Jetpack Compose.

Unlike cloud-locked office suites, MonoOffice keeps every document, spreadsheet, presentation, notebook, publication, and database **100% on your device**. The APK declares **zero `INTERNET` permission**, contains **no advertisements, no subscriptions, no mandatory accounts, and no telemetry**, and stores documents in open, versioned ZIP package formats (`.modoc`, `.mosheet`, `.moslide`, `.monote`, `.mopub.zip`) and local SQLite `.db` files with SHA-256 integrity verification.

### Key Benefits
- **100% Local & Private:** All editing, formula calculation, PDF/video rendering, spellchecking, SQL execution, and backups happen directly on your Android device.
- **No Lock-In:** Import and export standard open formats locally via Android Storage Access Framework (DOCX, DOC, ODT, RTF, TXT, Markdown, CSV, TSV, PDF, PNG, MP4, SQLite `.db`).
- **Custom Mono Design System:** Customize Theme Mode (System / Dark / Light), Surface Style (Classic Mono, OLED Black, Warm Paper, High Contrast), Corner Geometry (Sharp, Balanced, Soft), UI Density, and Accent Presets + Custom `#RRGGBB` Hex Picker.
- **Multi-Document Workspace Tabs:** Switch quickly across open documents and apps on phones and tablets.

---

## ✨ Core Features (6 Focused Local Apps)

1. **📝 MonoDocs (`.modoc`)**
   - Rich document creation & editing with Undo/Redo, Regex Find & Replace, Word/Char/Page count, Styles, Font/Color/Effects, Format Painter, Lists, Multi-Column Layouts, Headers/Footers, Page Numbers, Cover Pages, Watermarks, Tables, Pictures, Equations, WordArt, Footnotes/Endnotes, Citations, Bibliography, Cross-References, Index, Track Changes, Threaded Comments, Document Compare, Offline Spelling/Grammar/Thesaurus, TTS Read Aloud, Mail Merge, Form Controls, Macros, PDF/DOCX/ODT/RTF/TXT export, Print, Password Lock, and Digital Signature Seal.

2. **📊 MonoSheet (`.mosheet`)**
   - Multi-sheet workbooks with 55+ Excel-compatible functions (`SUM`, `IFS`, `SUMIFS`, `COUNTIFS`, `XLOOKUP`, `INDEX/MATCH`, `DATEDIF`, `STDEV`, `FV/PV/NPV`), Named Ranges, Custom Functions, Fill Series, Flash Fill, Text-to-Columns, Remove Duplicates, Subtotals, Data Validation, Conditional Formatting, Merge Cells, Freeze Panes, Pivot Tables, Goal Seek, 1-Variable Data Tables, Scenarios, 6 Chart types, Track Changes, Formula Auditing, PDF & CSV/TSV I/O, and Sheet Protection.

3. **🎞️ MonoSlides (`.moslide`)**
   - Multi-aspect presentation deck builder with 6 Themes, Slide Master, 18 element types (Text, Shapes, Arrows, Stars, Callouts, Tables, Charts, SmartArt, WordArt, Equations, 3D Wireframe, Audio/Video/Images), Transitions (Morph, Fade, Wipe, Split, Zoom), Object Animations, Presenter Timer & Rehearsal Coach, Slide Recording, Custom Shows, Vector PDF Handouts, PNG Archive, and local MP4 video export.

4. **📓 MonoNotes (`.monote`)**
   - Hierarchical Section Groups, Sections, Pages & Subpages, Ink/Pencil/Highlighter Drawing with Shape Recognition, Audio Memos, Document Scan Enhancement, PDF Printout Import, Inline Math Solver (`=expr`), `[[WikiLinks]]`, Page Templates, Version History, Recycle Bin, Offline Glossary Translation, Export to MonoDocs/PDF/Markdown, and Section Password Lock.

5. **📰 MonoPublish (`.mopub.zip`)**
   - Interactive 2D Desktop Publishing Canvas with 19 Print Templates, Rulers/Gridlines/Bleed Guides, CMYK Soft-Proof Preview, Linked Text Flow across chained boxes, Preflight Checker, Offline Spellcheck, Master Pages, Color/Font Schemes, Mail Merge from CSV/MonoSheet/MonoData, Vector PDF with Commercial Crop & Registration Marks, PNG ZIP, and Password Lock.

6. **🗄️ MonoData (`.db`)**
   - Multi-database local SQLite studio with Navigation Pane, 5 Relational Templates (Inventory, CRM, Orders, Library, Projects), Datasheet with Filter/Sort/Validation/Calculated Fields/Attachments, Table Designer, Interactive ER Relationship Diagram, Visual Query Builder + Parameterized SQL Console, Forms & Subforms, Grouped Summary Reports + PDF/Print, Macros, User Roles, Compact & Repair, Split FE/BE ZIP, Backup/Restore, and Password Lock.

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
