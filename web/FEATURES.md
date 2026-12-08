# GoodReader Web feature implementation

This web/PWA companion is isolated from the Android application.

## Implemented in this branch
- Local EPUB and PDF import and reading
- Local IndexedDB storage for books, reading preferences, annotations, notes and bookmarks
- EPUB text selection, searching, table of contents navigation, saved CFI-based highlights and notes
- PDF selectable text layer, document search, outline navigation, page-based highlights and notes
- Per-book reading progress and bookmarks
- Reading controls: font family, font size, line spacing, page/text colors, brightness, paginated or scrolling flow, automatic or manual RTL/LTR direction
- Library search, folders, multi-select and bulk deletion
- Full local backup export and restore
- Quote-card sharing for selected passages with text/background/font options and a marker highlight
- Installable PWA shell and service-worker precaching

## Storage and privacy
Book files and reader data stay in this browser profile on this device using IndexedDB. They are not uploaded to a server by the app. Browser storage may be cleared or evicted, so users should export backups and keep original files.

## Build
Run `npm install` and `npm run build` inside this directory.

Build validation: strict TypeScript fixes applied; CI verification running.
