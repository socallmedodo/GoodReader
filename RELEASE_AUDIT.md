# GoodReader Android — Finalization Audit

Audit date: 2026-12-08  
Working branch: `release/android-finalization`  
Release candidate: `1.3.2` (`versionCode 7`)  
Baseline: `feature/premium-reader-v2`

## Scope and verification status

This is a source and CI audit. It does not claim that every device-specific flow has been manually verified. Physical-device checks remain required before calling the app fully validated.

## Capabilities retained in the release candidate

- User-initiated file import through Android's Storage Access Framework; no automatic storage scan.
- Local library with covers, search, editable title/author, progress, folders, bulk selection, moving, and removal.
- Reader settings for page/scroll mode, font families, custom TTF/OTF fonts, margins, line spacing, warmth, brightness, themes and keep-screen-on.
- Text pagination on `Dispatchers.Default`, selection, colour highlights, text notes, and quote-story sharing for EPUB and supported text-based formats.
- EPUB table of contents, supported internal text links, and footnote/endnote navigation.
- PDF page rendering through Android `PdfRenderer`, pinch zoom/pan, page navigation and progress restoration.
- Per-book highlights archive and Markdown export for text-based books (not PDF).
- Reading position, one saved bookmark per book, text search for text-based books, and a global notes archive.
- Reading time statistics and configurable daily reading goal.
- Local ZIP backup/restore for library metadata, folders, notes, highlights, settings, goals and custom fonts.
- GoodReader Insight connection to the deployed Cloudflare Worker.
- Offline reading without a required account or reading server.

## PDF scope for 1.3.2

The PDF text-interaction experiment has been removed from this release candidate after selection failed during device testing. The following are intentionally not included: PDF text extraction, selectable text overlay, PDF text search, PDF text highlights, PDF text notes, PDF highlight archive/export, OCR and PDF-to-text reflow.

The existing `PdfRenderer` page-image path remains. PDFs still support page rendering, pinch zoom/pan, page navigation, bookmarks/progress and the existing PDF page colour treatment. Removing PDFBox also reduces package dependencies and keeps normal PDF reading independent of text extraction.

Any PDF text annotation fields already present in an existing local backup are not forcibly deleted by this change; they are simply no longer shown or acted on by this version. EPUB and text-book highlights/notes are unaffected.

## Finalization changes in this branch

- Pagination runs in the background rather than synchronously in the composable.
- Reading progress and reading-time updates are coalesced/persisted separately to reduce repeated full-library writes.
- Foreground reading time is tracked with a configurable daily goal; it pauses when the app is backgrounded.
- Library sorting supports recent activity, title, author and progress; titles/authors are editable.
- Folders can be renamed and deleted; deleting a folder returns its books to the root library.
- Saved bookmark actions include jump, update and remove.
- In-book text search supports Find Next, wrap-around and no-result feedback for text-based books.
- Imports validate file extensions against the supported-format list before persisting a URI permission.
- Per-book highlight archive, individual highlight removal, Markdown export and selected-text notes remain available for text-based books.
- ZIP backup/restore validates size/schema and covers metadata, settings and custom fonts; source book files are not included.
- Unit tests cover library sorting, time formatting, persisted book data, legacy defaults, malformed JSON and highlight removal behavior.
- `minSdk = 26` (Android 8.0) is retained; `targetSdk = 36`.
- PDF rendering is kept on Android's `PdfRenderer`; PDFBox-Android has been removed.
- The manifest declares only the internet permission; document access uses the Storage Access Framework and cleartext HTTP traffic is disabled.
- CI runs unit tests and builds Debug and Release variants. The compatibility release workflow checks that the generated APK uses the same signing certificate as the existing test install.

## Known product limitations

1. Backup contains library metadata/settings, **not the original EPUB/PDF/DOCX files**. Keep separate copies of the original documents.
2. PDF is display-only in this release: no selectable/extracted text, in-PDF search, text highlights, notes, OCR or reflow.
3. EPUB extraction preserves chapter order, table of contents and supported internal text links, but does not reproduce embedded images or complex CSS/page layout.
4. DOCX is text extraction only; complex formatting, tables and images are not reconstructed.
5. Folders are flat; nested folders are not implemented.
6. Only one saved location/bookmark is supported per book.
7. Insight provides generated explanations, not live web search or guaranteed fact checking.
8. There is no user account, cloud sync or cross-device library synchronization.

## Automated checks

The release workflow runs:

```bash
gradle testDebugUnitTest assembleDebug
gradle assembleRelease
```

The compatibility release workflow additionally verifies the release APK's version and SHA-256 signing certificate before uploading artifacts. Check the latest Actions run and artifacts for the exact release commit before distribution.

## Signing and distribution

See [RELEASE_SIGNING.md](RELEASE_SIGNING.md). The compatibility APK uses the existing test-install signing certificate so it can update the current app without uninstalling it. That is suitable for this sideload/compatibility path, not a substitute for a protected permanent Play Store signing key. A public Play Store release requires the permanent signing key to be generated, backed up and configured in GitHub Actions secrets.

## Manual release checklist

- [ ] Install the candidate over the existing GoodReader app and verify the library, progress, bookmarks, notes, highlights and custom fonts remain.
- [ ] Import one PDF, EPUB, DOCX and TXT from different Android document providers; edit titles/authors and verify author search and sorting.
- [ ] Confirm unsupported file extensions are rejected with a clear message.
- [ ] Open a large EPUB/TXT and verify the UI remains responsive while pagination runs.
- [ ] Test Arabic/Persian RTL, mixed Persian/Latin paragraphs, punctuation and custom fonts.
- [ ] Test page and scroll modes, change font/spacing/theme, close and reopen the book, and verify position.
- [ ] Test EPUB table of contents, chapter navigation, internal links and footnotes.
- [ ] Test highlight add/remove, per-book highlight archive, quote-story share, Markdown export, selected-text note creation, global notes archive navigation/deletion, and backup/restore on text-based books.
- [ ] Test bookmark save, jump, update and remove.
- [ ] Test text search Find Next, wrap-around and no-result feedback.
- [ ] Test PDF opening, first/last page, swipes, pinch zoom/pan, page slider, brightness/theme and progress/bookmark restoration. Do not expect PDF text selection or search in this release.
- [ ] Test Insight with network available, disconnected and rate-limited responses.
- [ ] Set a daily reading goal, accumulate reading time, background the app and confirm tracking pauses.
- [ ] Repeat key flows on at least one smaller device and one newer Android version.

## Release policy

Do not merge this branch into `main` until the final candidate APK passes CI and the physical-device checklist has been exercised.
