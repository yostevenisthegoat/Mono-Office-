# MonoOffice Architecture

## Module Layers (`com.example.monooffice`)
- `core/designsystem`: Centralized Mono Dark / Mono Light / System theme tokens, accent palette, and bundled typography (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`, `Merriweather`).
- `core/model`: Original structured document, spreadsheet, presentation, and notebook models.
- `core/database`: Room SQLite database for document metadata, folders, version history, local tasks, and backup records.
- `core/preferences`: DataStore Preferences for theme mode, accent color, font scale, reduced motion, autosave interval, and default page size.
- `core/storage`: Atomic file I/O, `.modoc`/`.mosheet`/`.moslide`/`.monote` ZIP packaging with SHA-256 checksums, crash recovery snapshots, Storage Access Framework import/export, and `.mobackup.zip` backup & restore.
- `engines/monodoc`: Rich text document engine, selection formatting, undo/redo, regex find/replace, paginated print rendering, ODT/DOCX/PDF export & import.
- `engines/monosheet`: Virtualized sparse-grid spreadsheet engine, recursive-descent formula parser, dependency graph with circular-reference detection, 35+ functions, CSV/TSV I/O.
- `engines/monoslide`: Slide deck engine, layout presets, canvas shapes/text boxes, speaker notes, and full-screen presenter mode.
- `features/*`: Dashboard, App Launcher, Mono Writer, Mono Sheets, Mono Slides, Mono Notebook, Mono PDF, Mono Tasks, Mono Math, Mono Files, Settings & Backup.
