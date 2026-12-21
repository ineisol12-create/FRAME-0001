// Vercel serverless function. Keep OPENAI_API_KEY in Vercel Environment Variables only.
export const config = { api: { bodyParser: { sizeLimit: "12mb" } } };

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", process.env.ALLOWED_ORIGIN || "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "POST") return res.status(405).json({ error: "Use POST." });
  if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: "AI backend is not configured yet. Add OPENAI_API_KEY in Vercel → Project Settings → Environment Variables." });
  const { image, prompt } = req.body || {};
  if (typeof image !== "string" || !/^data:image\/(png|jpeg|webp);base64,/.test(image)) return res.status(400).json({ error: "Upload a PNG, JPEG or WebP image first." });
  if (image.length > 10_500_000) return res.status(413).json({ error: "Image is too large. Try a smaller image or video frame." });
  const safePrompt = typeof prompt === "string" ? prompt.slice(0, 4000) : "Gently enhance and naturally expand this photograph while preserving its original scene.";
  try {
    const response = await fetch("https://api.openai.com/v1/images/edits", {
      method: "POST",
      headers: { "Authorization": `Bearer ${process.env.OPENAI_API_KEY}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        model: "gpt-image-2.6-flare",
        images: [{ image_url: image }],
        prompt: safePrompt,
        quality: "high",
        size: "auto",
        output_format: "png"
      })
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
