# GoodReader Insight backend

This folder contains the Cloudflare Worker that keeps the Gemini API key off-device.

## One-time setup

1. Create a Cloudflare account and open **Workers & Pages**.
2. Create a Worker named `goodreader-insight`, or connect this repository through **Workers Builds** and set the Worker root directory to `backend`. The configuration is in `wrangler.jsonc`.
3. Create a Gemini API key in Google AI Studio: https://aistudio.google.com/apikey
4. In Cloudflare, open the Worker > **Settings** > **Variables and Secrets** > **Add**. Add a secret named `GEMINI_API_KEY` and paste the Gemini key there. Do not put that key into GitHub, source files, Gradle properties, or the Android app.
5. Deploy the Worker. Its public address will look like `https://goodreader-insight.<your-workers-subdomain>.workers.dev`.
6. In GoodReader, tap **Ask AI** on selected text and paste that HTTPS address when the app asks for the service URL.

## What is sent

GoodReader sends only the selected text (maximum 700 characters), the book title, and up to 1,600 characters from around the selection. It does not upload the book. The Worker calls Gemini with `store: false`, requests Google Search grounding, and returns a short explanation with available source links.

## Abuse and cost controls

The Worker applies a per-IP Cloudflare rate limit (8 requests per 60 seconds), rejects oversized input, and keeps the Gemini key in a Cloudflare secret. Cloudflare documents this rate-limit binding as approximate and local to each Cloudflare location, not a strict global quota. Also set usage alerts or limits for the Gemini project and review usage in Google AI Studio.

The Worker is public and the app currently has no user-account system or device attestation. The rate limiter and input limits reduce casual abuse but are not equivalent to strong per-user authentication. Do not treat the endpoint as immune to deliberate abuse.

## Privacy

The Worker does not log prompts or answers. Gemini Interactions requests use `store: false` so this app does not request server-side interaction history. Google Search grounding citations are shown as source links in the app.
