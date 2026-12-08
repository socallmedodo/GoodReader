# GoodReader Web (PWA)

This is the browser-based companion to the native Android app. It is intentionally isolated under `web/`; it does not change the Android project.

## Current scope

- Installable PWA shell (Add to Home Screen on iOS Safari and Android browsers)
- Local EPUB and PDF import
- Local browser storage using IndexedDB; book files are not uploaded
- Initial EPUB.js and PDF.js reading surfaces
- Light/dark appearance toggle

This is an early foundation, not feature parity with the Android app yet. Highlights, notes, search, table of contents, reading-position sync/export, richer typography controls, and accessibility/mobile QA remain planned work.

## Local development

```bash
cd web
npm install
npm run dev
```

## Production build

```bash
npm run build
```

The generated static site is in `web/dist`.

## Cloudflare Pages deployment

Create a Cloudflare Pages project named `goodreader-web`, with production branch `main` (or choose a different project/branch and update the workflow accordingly).

Add these GitHub Actions repository secrets:

- `CLOUDFLARE_API_TOKEN`: Cloudflare API token with permission to edit/deploy Pages projects.
- `CLOUDFLARE_ACCOUNT_ID`: Cloudflare account ID.

Then run the **Deploy GoodReader Web** workflow manually from the GitHub Actions tab. The workflow deploys a preview from `feature/web-pwa`; production deployment should wait until the web app has passed device testing and changes are merged to the selected production branch.

## iPhone installation

Once deployed to HTTPS, open the site in Safari, tap Share, then **Add to Home Screen**. iOS PWA storage is browser-managed and can be evicted by the operating system; keep original book files backed up elsewhere.


Direct-upload package workflow is available in GitHub Actions.

Package workflow artifact path corrected.
