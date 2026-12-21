// FRAME / 0001 — Cloudflare Workers AI (free-tier model only).
// No Meta/OpenAI fallback. Keep the Cloudflare token in Vercel environment variables.
export const config = { api: { bodyParser: { sizeLimit: "4mb" } } };

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", process.env.ALLOWED_ORIGIN || "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "POST") return res.status(405).json({ error: "Use POST." });

  const token = process.env.CLOUDFLARE_API_TOKEN;
  const accountId = process.env.CLOUDFLARE_ACCOUNT_ID;
  if (!token || !accountId) {
    return res.status(503).json({ error: "Cloudflare Workers AI is not fully configured. Check the two Cloudflare environment variables in Vercel." });
  }

  const { image, styleReference, prompt, width, height } = req.body || {};
  const decode = (value) => {
    if (typeof value !== "string") return null;
    const match = value.match(/^data:image\/(png|jpeg|webp);base64,([A-Za-z0-9+/=]+)$/);
    if (!match) return null;
    return { bytes: Buffer.from(match[2], "base64"), mime: "image/" + match[1] };
  };
  const raw = decode(image);
  const reference = decode(styleReference);
  if (!raw || !reference) return res.status(400).json({ error: "Upload both a raw photo and an inspiration image (PNG, JPEG or WebP)." });
  if (raw.bytes.length > 450000 || reference.bytes.length > 450000) {
    return res.status(413).json({ error: "Each AI reference image must be under 450 KB. The app should resize it automatically; try a smaller source image." });
  }

  const outWidth = Math.max(256, Math.min(1920, Math.round(Number(width) || 1024)));
  const outHeight = Math.max(256, Math.min(1920, Math.round(Number(height) || 1024)));
  const safePrompt = typeof prompt === "string" ? prompt.slice(0, 3500) : "Edit image 1 using image 0 as a visual style reference. Preserve the subject and composition, match the colour grade and extend the scene naturally.";

  try {
    const form = new FormData();
    form.append("prompt", safePrompt);
    form.append("input_image_0", new Blob([reference.bytes], { type: reference.mime }), "inspiration.jpg");
    form.append("input_image_1", new Blob([raw.bytes], { type: raw.mime }), "photograph.jpg");
    form.append("width", String(outWidth));
    form.append("height", String(outHeight));
    form.append("guidance", "3.5");

    // Klein 4B is a Cloudflare-hosted multi-reference image model.
    // It is intentionally the only provider/model used by this endpoint.
    const endpoint = `https://api.cloudflare.com/client/v4/accounts/${accountId}/ai/run/@cf/black-forest-labs/flux-2-klein-4b`;
    const response = await fetch(endpoint, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}` },
      body: form
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok || data.success === false) {
      const detail = data.errors?.[0]?.message || data.error?.message || "Cloudflare image generation failed.";
      return res.status(response.status || 502).json({ error: detail });
    }
    const result = data.result?.image || data.image;
    if (typeof result !== "string" || !result.length) {
      return res.status(502).json({ error: "Cloudflare returned no image. Please try once more later." });
    }
    return res.status(200).json({ image: result });
  } catch (error) {
    return res.status(502).json({ error: "Could not reach Cloudflare Workers AI. Please try again later." });
  }
}
