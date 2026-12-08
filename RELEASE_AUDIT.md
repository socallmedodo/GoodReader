# GoodReader Android — Finalization Audit

Audit date: 2026-12-08  
Working branch: `release/android-finalization`  
Baseline: `feature/premium-reader-v2`

## Scope

This audit reflects source inspection. It does not claim that every device-specific scenario has been manually verified. The release candidate must still be exercised on physical Android hardware.

## Implemented capabilities confirmed in source

- User-initiated file import through Android's Storage Access Framework; automatic library scanning is not used.
- Local library with book covers, title search, progress persistence, folders, bulk selection, moving and removing entries.
- Reader settings for page/scroll mode, font families, custom TTF/OTF fonts, margins, line spacing, page warmth, brightness, themes and keep-screen-on.
- Text pagination, text selection, color highlights, chapter navigation, EPUB internal links and footnote dialogs.
- PDF page rendering with pinch zoom and pan.
- Reading position, a per-book bookmark, text search, and saved notes attached to selected passages.
- Quote-story editor and sharing flow.
- GoodReader Insight connection to the deployed Cloudflare Worker.
- Offline reading without a required account or reading server.

## Finalization changes in this branch

- Pagination runs on `Dispatchers.Default` instead of synchronously in the composable, reducing the risk of UI stalls for long texts.
- Foreground reading time is persisted in the book model and a configurable daily goal is tracked separately. The daily counter rolls over at local midnight and pauses when the app is backgrounded.
- Library sorting supports recent activity, title, author and reading progress; users can edit titles and author names even when source metadata is missing.
- Folders can be renamed and deleted; deleting a folder returns its books to the root library rather than deleting them.
- Saved bookmark actions include jump, update and remove.
- In-book search supports Find Next, wrap-around and explicit no-result feedback.
- Imports validate file extensions against the actual supported-format list before persisting a URI permission.
- Highlights can be exported as Markdown for selected text-based books.
- Selected-text notes are persisted with their source offsets; the library includes a global notes archive that can reopen the originating passage.
- Global library settings expose default reader mode, theme, text size, keep-screen-on, and About information.
- ZIP backup/restore covers library metadata, folders, reading settings, AI endpoint and custom fonts, with size and schema validation.
- Unit tests cover library sorting, time formatting, persisted book data, legacy data defaults and malformed stored JSON.
- Android version is now `1.2.0` (versionCode `3`); the release build type uses a configurable permanent signing key and keeps minification disabled for the first stable release.
- CI runs `testDebugUnitTest`, always uploads a debug APK, and compiles the release variant on every run. Before permanent signing secrets exist, a temporary CI-only key validates the release build but its APK is never uploaded; when all four permanent secrets are configured, CI uploads the signed release APK.
- The workflow has read-only repository permissions. Only the internet permission is declared in the Android manifest; cleartext HTTP traffic is disabled.

## Known product limitations (not hidden)

1. Backup contains library metadata and settings, **not the original EPUB/PDF/DOCX files**. Keep separate copies of the original documents; a restored library on another device may require re-importing its books.
2. PDF has no text search, OCR, text selection, highlight or annotation support yet.
3. EPUB extraction preserves chapter order, table of contents and supported internal text links, but does not reproduce embedded images or complex CSS/page layout.
4. DOCX is text extraction only; complex formatting, tables and images are not reconstructed.
5. Folders are currently flat; nested folders are not implemented.
6. Only one saved location/bookmark is supported per book.
7. Insight provides generated explanations, not live web search or guaranteed fact checking.
8. There is no user account, cloud sync, or cross-device library synchronization.

## Automated checks

The branch's GitHub Actions workflow runs:

```bash
gradle testDebugUnitTest assembleDebug
```

The CI result and uploaded APK should be checked for the latest branch commit before sharing a candidate build.

## Signing and distribution

See [RELEASE_SIGNING.md](RELEASE_SIGNING.md) for generating a permanent signing key, storing it in GitHub Actions secrets, and safely migrating from a debug install. The release APK is intentionally not published to a public store by CI.

## Manual release checklist

- [ ] Configure the four signing secrets and verify CI produces both debug and signed release APK artifacts.
- [ ] Before the first release-key install, export a fresh in-app backup and keep original source books; uninstall the debug-signed build, install the signed release APK, restore metadata, and re-import source files if needed.
- [ ] Install subsequent release builds over the previous release-signed build; verify no data loss.
- [ ] Import one PDF, EPUB, DOCX and TXT from different Android document providers; edit titles/authors and verify author search and sorting.
- [ ] Confirm unsupported file extensions are rejected with a clear message.
- [ ] Open a large EPUB/TXT and verify the UI remains responsive while pagination runs.
- [ ] Test Arabic/Persian RTL, mixed Persian/Latin paragraphs, punctuation and custom fonts.
- [ ] Test page and scroll modes, change font/spacing/theme, close and reopen the book, and verify position.
- [ ] Test EPUB table of contents, chapter navigation, internal links and footnotes.
- [ ] Test highlight add/change, quote-story share, Markdown export, selected-text note creation, global notes archive navigation/deletion, and backup/restore.
- [ ] Test bookmark save, jump, update and remove.
- [ ] Test search Find Next, wrap-around and no-result feedback.
- [ ] Test PDF zoom/pan, first/last page and progress restore.
- [ ] Test Insight with network available, network disconnected, and a rate-limit response.
- [ ] Set a daily reading goal, accumulate reading time, background the app and confirm tracking pauses; verify the goal rolls over on the next local date.
- [ ] Repeat key flows on at least one smaller device and one newer Android version.

## Release policy

This branch is intentionally separate from `main` and `feature/premium-reader-v2`. Do not merge it into the main working branch until the candidate build passes CI and the physical-device checklist has been exercised.

## Performance hotfix 1.2.1

- Coalesces rapid reading-position events and persists them separately from the full library JSON.
- Persists reading-time counters separately, avoiding a full library rewrite on the periodic reading timer.
- Skips full text pagination while the reader is in continuous-scroll mode.
- Memoizes library sorting, filtering, recent-book, and notes-archive projections so unrelated recompositions do not repeat those calculations.
- Progress and reading-time sidecar fields remain in the same SharedPreferences file and are therefore included in the existing backup/restore flow.
- CI verifies unit tests and both Debug and Release compilation. Runtime smoothness still requires verification on physical devices and varies with book size, device hardware, and Android version.
