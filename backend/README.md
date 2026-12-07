# GoodReader Insight backend

This folder contains the Cloudflare Worker for GoodReader's Ask AI feature. It uses Cloudflare Workers AI directly; no Gemini key or other model-provider API key is required.

## One-time setup

1. Create or sign in to a Cloudflare account: https://dash.cloudflare.com/
2. Open **Workers & Pages** and create a Worker named `goodreader-insight`, or connect this repository through Workers Builds.
3. If connecting the repository, set the root directory to `backend`. Wrangler configuration is in `wrangler.jsonc`.
4. Ensure **Workers AI** is enabled for the account. The Worker uses the `AI` binding declared in `wrangler.jsonc`; do not create or paste an API key.
5. Deploy the Worker.
6. Its public address will look like `https://goodreader-insight.<your-workers-subdomain>.workers.dev`.
7. The Android app is preconfigured with the project's deployed Worker URL. Users normally do not need to enter or change the address. If you deploy a different Worker hostname, update the app's `DEFAULT_AI_WORKER_URL` or use the optional server settings.

## Model

The Worker uses `@cf/google/gemma-4-26b-a4b-it` through the native Workers AI binding. The model can be changed in `backend/src/index.js` without changing the Android app API.

## What is sent

GoodReader sends only the selected text (maximum 700 characters), the book title, and up to 1,600 characters from around the selection. It does not upload the book. The Worker does not intentionally log or store prompts or answers and responds with `cache-control: no-store`. The selected passage is transmitted to Cloudflare Workers AI for inference.

## Web search and citations

This version provides model-generated explanations only. It does not perform live internet search and therefore returns an empty sources list. Do not treat answers about current events or obscure factual references as externally verified. A separate search provider can be added later without changing the Android client contract.

## Abuse and usage controls

The Worker applies a per-IP Cloudflare rate limit (8 requests per 60 seconds) and rejects oversized input. Workers AI has a daily free Neurons allocation; the amount and model-specific availability can change. Check the current Cloudflare pricing and model catalog before relying on a particular allowance:
- https://developers.cloudflare.com/workers-ai/platform/pricing/
- https://developers.cloudflare.com/workers-ai/models/

The rate limiter is approximate and location-local, not a strict global quota. The endpoint is public and the app currently has no user-account system or device attestation. These controls reduce casual abuse but do not prevent deliberate abuse.

## Privacy

No provider API key is embedded in the Android app or stored in this repository. The Worker does not log prompts or answers. Only the selected passage and short surrounding context are sent for inference.

## Deployment

Cloudflare Workers Builds should use the `feature/premium-reader-v2` production branch and `/backend` as the root directory.


App integration: the Android client is preconfigured to use `https://goodreader-insight.dz-dadmehr.workers.dev`. The app sends only the selected passage, a short nearby context and the book title.
