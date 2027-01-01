# RS AI Cloud Backend (Cloudflare Workers AI)

This folder contains the optional online Generative AI backend for the Android app.

## Deploy from the Cloudflare dashboard

An adult account owner should complete the account setup and review the provider's terms and usage limits.

1. Open https://dash.cloudflare.com/ and sign in.
2. Go to **Workers & Pages** and create a Worker named `rs-ai-voice-assistant`.
3. Open the Worker editor and replace its starter code with the contents of `src/index.js` in this folder.
4. Open the Worker **Settings → Bindings** and add a **Workers AI** binding with variable name exactly `AI`.
5. Save and deploy. The Worker URL will look like `https://rs-ai-voice-assistant.<your-subdomain>.workers.dev`.
6. In the RS AI app, open **AI**, paste that HTTPS URL into **Cloudflare Worker URL**, and tap **SAVE AI SERVER URL**.

No AI provider key is placed in the Android app. The Worker uses its server-side `AI` binding.

## Usage and privacy

- Workers AI currently lists a free allocation of 10,000 Neurons per day on the Free Workers plan. Availability and limits can change; check the current Cloudflare pricing page before use.
- The Worker does not save chat messages. It sends the text to Workers AI to generate a response.
- Do not send passwords, OTPs, payment details, private documents, or other sensitive information.
- This starter endpoint is public and has basic input-size checks, but does not yet include per-user authentication or custom rate limiting. Share the URL only with intended testers and monitor usage in the Cloudflare dashboard.
- If the free daily allocation is exceeded, requests may stop working until the allocation resets. Do not upgrade to a paid plan for this project without an adult reviewing the costs.

## Local Wrangler configuration

`wrangler.toml` declares the same Workers AI binding for deployments managed with Wrangler.
