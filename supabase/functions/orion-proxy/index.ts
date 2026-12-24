// Cosmic ORION proxy — Supabase Edge Function.
//
// The Gemini API key lives ONLY here, as the Supabase secret
// GEMINI_API_KEY. The app never contains it: it sends the Cosmic
// publishable key (apikey header) plus, when signed in, the user's
// Cosmic session token (Authorization: Bearer …). Guests (no Cosmic
// account) still get ORION, with a stricter rate limit, matching how
// the app worked before the proxy.
//
// Nothing from a request or response body is logged: no key, no
// chat, no VIN, no diagnostics. Only the model allowlist below can
// be called, output tokens are clamped server-side, and upstream
// status/Retry-After are passed through so the app's existing
// 429/fallback handling keeps working.
//
// Deploy: docs/orion-proxy-setup.md. verify_jwt must be OFF for this
// function (supabase/config.toml) because guest calls carry the
// publishable key, not a user JWT; this function does its own checks.

const ALLOWED_MODELS = new Set([
  "gemini-2.5-flash",
  "gemini-2.5-flash-lite",
  "gemini-flash-lite-latest",
  "gemini-3.8-flash-tts",
]);

const MAX_BODY_BYTES = 15 * 1024 * 1024; // attachments/audio inline parts
const MAX_OUTPUT_TOKENS = 8192;
const GUEST_PER_MINUTE = 20;
const USER_PER_MINUTE = 60;

// Best-effort in-memory rate limit (per warm instance). It blunts
// abuse; it is not a billing guarantee.
const hits = new Map<string, number[]>();

function rateLimited(id: string, limit: number): boolean {
  const now = Date.now();
  const recent = (hits.get(id) ?? []).filter((t) => now - t < 60_000);
  recent.push(now);
  hits.set(id, recent);
  if (hits.size > 5000) hits.clear();
  return recent.length > limit;
}

function jsonError(status: number, message: string): Response {
  return new Response(JSON.stringify({ error: { message } }), {
    status,
    headers: { "content-type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204 });
  if (req.method !== "POST") return jsonError(405, "POST only");

  const geminiKey = Deno.env.get("GEMINI_API_KEY") ?? "";
  if (!geminiKey) {
    return jsonError(503, "ORION proxy is not configured yet (missing server secret).");
  }

  // App identity: publishable key in the apikey header.
  const apikey = req.headers.get("apikey") ?? "";
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
  const apikeyOk =
    apikey.length > 0 &&
    (apikey === anonKey || apikey.startsWith("sb_publishable_"));
  if (!apikeyOk) return jsonError(401, "Missing or invalid app key.");

  // Optional Cosmic account session. A real user JWT is validated
  // against Supabase Auth; guests fall back to per-IP limits.
  const auth = req.headers.get("authorization") ?? "";
  const bearer = auth.toLowerCase().startsWith("bearer ")
    ? auth.slice(7).trim()
    : "";
  let identity: string;
  let limit: number;
  if (bearer && bearer !== apikey && bearer.split(".").length === 3) {
    const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
    const check = await fetch(`${supabaseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey || apikey, authorization: `Bearer ${bearer}` },
    }).catch(() => null);
    if (!check || !check.ok) return jsonError(401, "Cosmic session expired — sign in again.");
    const user = await check.json().catch(() => ({}));
    identity = `user:${user.id ?? "unknown"}`;
    limit = USER_PER_MINUTE;
  } else {
    const ip = (req.headers.get("x-forwarded-for") ?? "unknown")
      .split(",")[0].trim();
    identity = `guest:${ip}`;
    limit = GUEST_PER_MINUTE;
  }
  if (rateLimited(identity, limit)) {
    return new Response(
      JSON.stringify({ error: { message: "Too many ORION requests — wait a minute." } }),
      {
        status: 429,
        headers: { "content-type": "application/json", "retry-after": "60" },
      },
    );
  }

  const declared = Number(req.headers.get("content-length") ?? "0");
  if (declared > MAX_BODY_BYTES) return jsonError(413, "Request too large.");
  const text = await req.text();
  if (text.length > MAX_BODY_BYTES) return jsonError(413, "Request too large.");

  let payload: { model?: unknown; request?: unknown };
  try {
    payload = JSON.parse(text);
  } catch {
    return jsonError(400, "Body must be JSON.");
  }
  const model = typeof payload.model === "string" ? payload.model : "";
  if (!ALLOWED_MODELS.has(model)) return jsonError(400, "Model not allowed.");
  const request = payload.request as Record<string, unknown> | null;
  if (!request || typeof request !== "object") {
    return jsonError(400, "Missing request.");
  }
  const contents = request.contents;
  if (!Array.isArray(contents) || contents.length === 0 || contents.length > 40) {
    return jsonError(400, "Invalid contents.");
  }

  // Forward only known Gemini fields; clamp spend server-side.
  const forward: Record<string, unknown> = { contents };
  if (request.system_instruction) {
    forward.system_instruction = request.system_instruction;
  }
  const gen = (request.generationConfig ?? {}) as Record<string, unknown>;
  const clampedGen: Record<string, unknown> = { ...gen };
  const maxTokens = Number(gen.maxOutputTokens ?? 2048);
  clampedGen.maxOutputTokens = Math.min(
    Math.max(Number.isFinite(maxTokens) ? maxTokens : 2048, 1),
    MAX_OUTPUT_TOKENS,
  );
  const thinking = gen.thinkingConfig as Record<string, unknown> | undefined;
  if (thinking && typeof thinking === "object") {
    const budget = Number(thinking.thinkingBudget ?? 0);
    clampedGen.thinkingConfig = {
      thinkingBudget: Math.min(Math.max(Number.isFinite(budget) ? budget : 0, -1), 8192),
    };
  }
  forward.generationConfig = clampedGen;
  // Google Search grounding only; no other tools pass through.
  if (Array.isArray(request.tools) &&
      request.tools.some((t) => t && typeof t === "object" && "google_search" in t)) {
    forward.tools = [{ google_search: {} }];
  }

  const upstream = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
    {
      method: "POST",
      headers: {
        "content-type": "application/json",
        "x-goog-api-key": geminiKey,
      },
      body: JSON.stringify(forward),
    },
  ).catch(() => null);
  if (!upstream) return jsonError(502, "Could not reach the AI service.");

  const headers = new Headers({ "content-type": "application/json" });
  const retryAfter = upstream.headers.get("retry-after");
  if (retryAfter) headers.set("retry-after", retryAfter);
  return new Response(await upstream.text(), {
    status: upstream.status,
    headers,
  });
});
