# MonoOffice Development Roadmap & Status

## Version 1.0.0 (Current — Full Suite)
- [x] MonoOffice Design System (Mono Dark `#101010`, OLED Black, Mono Light `#F7F7F7`, Warm Paper, High Contrast, Corner Geometry, UI Density, 7 Accent Presets + Custom Hex Color Picker, Bundled Fonts)
- [x] Adaptive Dashboard & Categorized 20-App Launcher (Phone + Tablet responsive layouts)
- [x] Local SQLite Metadata Store (Room v2) + DataStore Preferences + Atomic ZIP Package Storage
- [x] Mono Writer (Rich formatting, paragraphs, lists, tables, page settings, undo/redo, regex find & replace, autosave, recovery, local ODT/DOCX import, ODT/PDF/MD/TXT export)
- [x] Mono Sheets (Virtualized grid, recursive-descent formula engine with 35+ functions, circular reference detection, number/currency/percent formatting, charts, CSV/TSV I/O)
- [x] Mono Slides (Slide deck editor, text/shape elements, themes, speaker notes, full-screen presenter mode)
- [x] Mono Notebook (Sections, pages, checklists, and stylus/touch ink canvas)
- [x] Mono PDF (Local `PdfRenderer` viewer with zoom, page navigation, and local ink/highlight overlay)
- [x] Mono Tasks, Mono Math (scientific calculator, unit converter, `y=f(x)` grapher), Mono Files, Local Backup & Restore
- [x] Full Productivity & M365-Style Local Suite: Mono Mail (offline drafts/outbox + `.eml`), Mono Calendar (month grid + `.ics`), Mono Contacts (groups + `.vcf`), Mono Planner (Kanban), Mono Project (Gantt timeline), Mono Forms (survey builder + CSV), Mono Draw (diagram editor + SVG/PNG), Mono Whiteboard (sticky notes + ink), Mono Publisher (templates + PDF), Mono Database (isolated SQLite workbench), Mono Automate (local workflow runner), Mono Loop (modular block pages)

## Upcoming Phases
- [ ] Rust/UniFFI native layout & shaping acceleration bridge
- [ ] Full ODF/OOXML round-trip preservation for embedded images, styles, and pivot tables
