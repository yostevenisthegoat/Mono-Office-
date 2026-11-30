# MonoOffice Development Roadmap & Status

## Version 0.1.0 (Current)
- [x] MonoOffice Design System (Mono Dark `#101010`, Mono Light `#F7F7F7`, accent tokens, bundled fonts)
- [x] Adaptive Dashboard & Categorized App Launcher (Phone + Tablet responsive layouts)
- [x] Local SQLite Metadata Store + DataStore Preferences + Atomic ZIP Package Storage
- [x] Mono Writer (Rich formatting, paragraphs, lists, tables, page settings, undo/redo, regex find & replace, autosave, recovery, local ODT/DOCX import, ODT/PDF/MD/TXT export)
- [x] Mono Sheets (Virtualized grid, recursive-descent formula engine with 35+ functions, circular reference detection, number/currency/percent formatting, charts, CSV/TSV I/O)
- [x] Mono Slides (Slide deck editor, text/shape elements, themes, speaker notes, full-screen presenter mode)
- [x] Mono Notebook (Sections, pages, checklists, and stylus/touch ink canvas)
- [x] Mono PDF (Local `PdfRenderer` viewer with zoom, page navigation, and local ink/highlight overlay)
- [x] Mono Tasks, Mono Math (scientific calculator, unit converter, `y=f(x)` grapher), Mono Files, Local Backup & Restore

## Upcoming Phases
- [ ] Rust/UniFFI native layout & shaping acceleration bridge
- [ ] Full ODF/OOXML round-trip preservation for embedded images, styles, and pivot tables
- [ ] Additional Mono Suite modules (Calendar, Contacts, Mail IMAP/SMTP, Forms, Planner, Database, Draw, Publisher, Project, Automate)
