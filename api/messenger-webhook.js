// XOVA Collection — Meta Messenger webhook endpoint.
// Secrets are server-only Vercel Environment Variables. Never expose them to the browser.
const crypto = require("crypto");

const SUPABASE_URL = process.env.SUPABASE_URL || "https://lgncfjgqvztwzuytwsic.supabase.co";

function reply(res, status, body, type = "application/json; charset=utf-8") {
  res.statusCode = status;
  res.setHeader("Content-Type", type);
  res.setHeader("Cache-Control", "no-store");
  res.end(type.startsWith("text/") ? String(body) : JSON.stringify(body));
}
function safeEqual(a, b) {
  const left = Buffer.from(String(a || ""));
  const right = Buffer.from(String(b || ""));
  return left.length === right.length && crypto.timingSafeEqual(left, right);
}
async function readRawBody(req) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > 1024 * 1024) throw new Error("Webhook body too large.");
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}
async function storeEntries(entries, rawBody) {
  const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!serviceKey) throw new Error("Supabase server credentials are not configured.");
  const rows = entries.map((entry, index) => ({
    event_key: crypto.createHash("sha256").update(rawBody).update(":").update(String(index)).digest("hex"),
    object_type: "page",
    page_id: String(entry.id || ""),
    payload: entry,
    received_at: new Date().toISOString()
  }));
  if (!rows.length) return;
  const response = await fetch(SUPABASE_URL + "/rest/v1/messenger_webhook_events?on_conflict=event_key", {
    method: "POST",
    headers: {
      // Supabase sb_secret_* keys are API keys, not JWTs: send only via apikey.
      apikey: serviceKey,
      "Content-Type": "application/json",
      Prefer: "resolution=ignore-duplicates,return=minimal"
    },
    body: JSON.stringify(rows)
  });
  if (!response.ok) {
    // Keep upstream response details private; they may contain internal configuration data.
    throw new Error("Webhook event storage failed with status " + response.status + ".");
  }
}

module.exports = async function handler(req, res) {
  if (req.method === "GET") {
    const verifyToken = process.env.META_VERIFY_TOKEN;
    const mode = req.query?.["hub.mode"];
    const token = req.query?.["hub.verify_token"];
    const challenge = req.query?.["hub.challenge"];
    if (!verifyToken) return reply(res, 503, { error: "Webhook verification is not configured." });
    if (mode === "subscribe" && safeEqual(token, verifyToken) && challenge) {
      return reply(res, 200, challenge, "text/plain; charset=utf-8");
    }
    return reply(res, 403, { error: "Webhook verification failed." });
  }

  if (req.method !== "POST") {
    res.setHeader("Allow", "GET, POST");
    return reply(res, 405, { error: "GET or POST required." });
  }

  const appSecret = process.env.META_APP_SECRET;
  if (!appSecret) return reply(res, 503, { error: "Webhook signature verification is not configured." });

  try {
    const raw = await readRawBody(req);
    const supplied = req.headers["x-hub-signature-256"];
    const expected = "sha256=" + crypto.createHmac("sha256", appSecret).update(raw).digest("hex");
    if (!safeEqual(supplied, expected)) return reply(res, 401, { error: "Invalid webhook signature." });

    let body;
    try { body = JSON.parse(raw.toString("utf8")); }
    catch { return reply(res, 400, { error: "Invalid JSON payload." }); }
    if (body.object !== "page" || !Array.isArray(body.entry)) {
      return reply(res, 200, { received: true, ignored: true });
    }

    const expectedPageId = process.env.META_PAGE_ID;
    const entries = expectedPageId
      ? body.entry.filter(entry => String(entry.id || "") === String(expectedPageId))
      : body.entry;
    if (expectedPageId && entries.length !== body.entry.length) {
      return reply(res, 403, { error: "Webhook contains an unexpected Page ID." });
    }
    await storeEntries(entries, raw);
    return reply(res, 200, { received: true, stored: entries.length });
  } catch {
    // Return 5xx so Meta can retry delivery; do not expose internal errors or message payloads.
    return reply(res, 500, { error: "Webhook processing failed. Please retry later." });
  }
};

// Vercel must leave the request body as a raw stream for signature verification.
module.exports.config = { api: { bodyParser: false } };
