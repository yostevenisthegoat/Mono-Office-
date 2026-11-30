# MonoOffice Development Roadmap & Status

## Version 2.0.0 (Current — Full Microsoft Office & M365 Local Feature Parity)
- [x] **23 Ready Local Suite Apps**: Added **Mono Lens** (CameraX document scanner + multi-page PDF export), **Mono Lists** (Room-backed structured tables with Grid/Board/Gallery views & CSV export), and **Mono Clipchamp** (MediaExtractor/MediaMuxer video trimmer, timeline scrubber, title card overlay & storyboard PDF export)
- [x] **Shared Adaptive UI & In-Place Upgrades**: Unified `MonoCollapsibleRibbon`, Room v3 (`MIGRATION_2_3`) non-destructive upgrade path preserving all user documents, and persistent signing configuration (`versionCode = 4`, `versionName = "2.0.0"`)
- [x] **Mono Writer Pro**: Track Changes (review bar, Accept/Reject diffs), Threaded Comments, Auto Table of Contents, Styles Gallery, Header/Footer & Margins, Word Count & Reading Time, Footnotes, Mail Merge (`{{Field}}` placeholders from Contacts/CSV), and Clean DOCX Writer export
- [x] **Mono Sheets Pro**: Data Validation (list dropdowns & numeric rules), Conditional Formatting (color rules & progress data bars), Sort A–Z / Z–A & AutoFilter, Freeze Panes, Pivot Table Summaries, Goal Seek Solver, and Cell Notes
- [x] **Mono Slides Pro**: Slide Master Branding, SmartAlign Guides & Auto-Layout, Transition Metadata & Presenter Timer, Slide Reordering & Speaker Notes, and 16:9 Vector PDF Handouts Export
- [x] **Mono PDF Pro**: PDF Merge, Split & Page Extract, Page Organizer (reorder/rotate), Digital Handwritten Signature Pad (saved locally to Room), and Fillable Form Text Boxes with Flattened PDF Export
- [x] **Mono Notebook Pro**: Cross-Notebook Full-Text Search, Page Tags, Audio Memo Recording & Playback (`RECORD_AUDIO`), and Page Markdown/PDF Export
- [x] **Outlook & M365 Suite Pro**: Mail Rules Engine + Default Signatures, Calendar Day/3-Day/Agenda Timeline + Local Alarms (`POST_NOTIFICATIONS`), Contacts Duplicate Detection & Merge, Draw Snap-to-Grid + Swimlanes + Layers, Publisher Multi-Page Layout & Multi-Page PDF, Project Critical Path Analysis + CSV Export, and Planner Column WIP Limits + Card Checklists

## Version 1.1.0 (Foundation Preserved)
- [x] Persistent Signing Keystore in CI/CD (`debug.keystore.base64`), Custom Mono Design System, Atomic ZIP Packages + SHA-256 checksums, Local SQLite Room v2 -> v3 migration

## Upcoming Phases
- [ ] Rust/UniFFI native layout & shaping acceleration bridge
- [ ] Full ODF/OOXML round-trip preservation for embedded images and pivot caches
