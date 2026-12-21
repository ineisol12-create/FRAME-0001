# FRAME / 0001

A responsive workspace for discovering low-view videos and archive photographs, reviewing frames, and applying a nostalgic film treatment.

## Current features
- Public-index video discovery restricted to verified public counts from 0–99 views; videos with unknown counts are skipped.
- Internet Archive photo search filtered by fewer than 100 downloads (downloads are not views).
- Local image/video upload and frame capture.
- Manual film controls, aspect-ratio presets, subtitle controls and export.
- AI edit preview UI, uploadable style-reference images, mood presets, and a secure serverless endpoint at `/api/edit` for image enhancement and outpainting.
- Five-frame automatic photo batches, per-image regeneration, and another five alternative options from the same source moments.
- Optional face filtering when the browser supports the native Face Detection API; otherwise manual review is required.

## Enable AI editing (required)
The AI endpoint must run on a serverless host; GitHub Pages cannot execute server-side API routes.

1. Import this repository into Vercel: https://vercel.com/new
2. In Vercel Project Settings → Environment Variables, add `OPENAI_API_KEY` with an API key from https://platform.openai.com/api-keys
3. Deploy the project on Vercel. The Vercel deployment serves both the site and `/api/edit`.
4. Open the Vercel deployment URL and use **AI enhance + expand**.

Keep the API key only in Vercel Environment Variables. Never paste it into `index.html`, GitHub files, or a public chat. Image editing uses the OpenAI Images API; API usage may incur charges according to the account's current pricing and limits.

## Limitations
- Public video search services can be rate-limited or unavailable; view-count metadata is not exposed consistently by every source.
- Archive photo downloads are only a rough low-activity signal, not view counts.
- Browser face filtering depends on native Face Detection API support and is not guaranteed on every device. Manually review every frame.
- AI outpainting can plausibly reconstruct missing surroundings, but generated details are not guaranteed to match the original scene exactly. Always compare and approve the result.
- Keep source links and creator attribution, and only use media you have permission to edit.
