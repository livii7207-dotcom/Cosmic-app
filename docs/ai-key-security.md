# ORION AI key security

Current state (2026-12-23, proxy built): the app contains no
Gemini key at all — no BuildConfig field, no URL parameter, no
header, no HTTP logging at any level. ORION cloud (chat, vision,
attachments, Diagnose by Sound, natural voice) calls the Cosmic
Supabase Edge Function `supabase/functions/orion-proxy`, which
holds `GEMINI_API_KEY` as a Supabase secret and forwards to
Google. The app sends the publishable key plus the Cosmic
session token when signed in; guests keep ORION with a stricter
rate limit. Setup steps Liv must do once:
docs/orion-proxy-setup.md.

Until Liv deploys the function and sets the secret, ORION cloud
reports the proxy still needs setup; local ORION still works.
That is deliberate: shipping the old in-APK key path "just in
case" would keep the extractable key alive.

After the proxy is proven on her phone: delete `AI_API_KEY`
from Codemagic, rotate the Gemini key (new key into the Supabase
secret, prove, delete old), because the old key was inside
earlier APKs and rotation is what makes those copies useless.
The Codemagic injection script in codemagic.yaml is harmless
meanwhile — nothing compiles the value into the app anymore —
and can be removed in the same cleanup.
