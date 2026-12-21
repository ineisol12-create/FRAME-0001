// Vercel serverless function. Keep OPENAI_API_KEY in Vercel Environment Variables only.
export const config = { api: { bodyParser: { sizeLimit: "4mb" } } };

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", process.env.ALLOWED_ORIGIN || "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "POST") return res.status(405).json({ error: "Use POST." });
  if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: "AI backend is not configured yet. Add OPENAI_API_KEY in Vercel → Project Settings → Environment Variables." });

  const { image, styleReference, prompt } = req.body || {};
  const match = typeof image === "string" && image.match(/^data:image\/(png|jpeg|webp);base64,([A-Za-z0-9+/=]+)$/);
  if (!match) return res.status(400).json({ error: "Upload a PNG, JPEG or WebP image first." });
  const bytes = Buffer.from(match[2], "base64");
  if (bytes.length > 2.5 * 1024 * 1024) return res.status(413).json({ error: "Source image is too large. The editor automatically resizes uploads; try a smaller photo." });
  const refMatch = styleReference == null ? null : (typeof styleReference === "string" && styleReference.match(/^data:image\/(png|jpeg|webp);base64,([A-Za-z0-9+/=]+)$/));
  if (styleReference != null && !refMatch) return res.status(400).json({ error: "Style reference must be a PNG, JPEG or WebP image." });
  const refBytes = refMatch ? Buffer.from(refMatch[2], "base64") : null;
  if (refBytes && refBytes.length > 2.5 * 1024 * 1024) return res.status(413).json({ error: "Style reference is too large. Choose a smaller image." });

  const safePrompt = typeof prompt === "string" ? prompt.slice(0, 4000) : "Gently enhance and naturally expand this photograph while preserving its original scene.";
  try {
    const form = new FormData();
    form.append("model", "gpt-image-2.6-flare");
    form.append("prompt", safePrompt);
    form.append("quality", "high");
    form.append("size", "auto");
    form.append("output_format", "png");
    form.append("image[]", new Blob([bytes], { type: "image/" + match[1] }), "frame." + (match[1] === "jpeg" ? "jpg" : match[1]));
    if (refMatch && refBytes) form.append("image[]", new Blob([refBytes], { type: "image/" + refMatch[1] }), "style-reference." + (refMatch[1] === "jpeg" ? "jpg" : refMatch[1]));
    form.append("n", "1");

    const response = await fetch("https://api.openai.com/v1/images/edits", {
      method: "POST",
      headers: { "Authorization": `Bearer ${process.env.OPENAI_API_KEY}` },
      body: form
    });
    const data = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: data.error?.message || "Image editing request failed." });
    const result = data.data?.[0]?.b64_json;
    if (!result) return res.status(502).json({ error: "The image service returned no edited image." });
    return res.status(200).json({ image: result });
  } catch (error) {
    return res.status(500).json({ error: "Could not reach the image editing service." });
  }
}
