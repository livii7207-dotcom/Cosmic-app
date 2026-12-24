# ORION proxy setup (one time, Liv)

ORION cloud now calls the Cosmic server proxy instead of Google
directly. The Gemini key lives only on the server. Until these
steps are done, ORION cloud says the proxy still needs setup;
local ORION and every car function still work.

Do these in order. The key is pasted ONLY into Supabase — never
into chat, never into the repo.

1. Open your Supabase project (Cosmic) → **Edge Functions**.
2. **Deploy a new function** → name it exactly `orion-proxy`.
   Paste the whole contents of
   `supabase/functions/orion-proxy/index.ts` from this repo.
3. In that function's settings, turn **Verify JWT OFF**
   (guest ORION has no user token; the function does its own
   checks). Deploy.
4. Go to **Edge Functions → Secrets** (or Project Settings →
   Edge Functions → Secrets) and add:
   - Name: `GEMINI_API_KEY`
   - Value: your Gemini API key (the same one Codemagic has as
     `AI_API_KEY` today — copy it from Google AI Studio if you
     don't have it handy).
5. Run the newest signed Cosmic build, open ORION, ask one
   question signed out (guest) and one signed in. Both should
   answer. Also tap Listen on a reply to prove the voice.
6. Only AFTER step 5 works:
   - In Codemagic, delete the `AI_API_KEY` environment secret
     (the app no longer compiles any key in).
   - In Google AI Studio, create a NEW Gemini key, put the new
     one in the Supabase secret from step 4, prove ORION again,
     then delete the OLD key. The old key was inside earlier
     APKs, so deleting it is what makes those copies useless.
   - Optional: restrict the new key in Google Cloud to the
     Generative Language API only.

What the proxy enforces: model allowlist (chat + voice models
only), output-token clamp, 15 MB body cap, rate limit
(guests 20/min per IP, signed-in 60/min per account), no logging
of bodies, keys, chat, VINs or diagnostics. Upstream 429s pass
through, so ORION's existing quota message still shows.

Honest limit: the publishable key in the app can be copied, so a
determined person could call the proxy as a "guest" within the
rate limit. The Gemini key itself cannot be extracted anymore.
If abuse ever shows up, the next step is requiring a Cosmic
account for cloud ORION — that would end guest ORION, so it is
Liv's call, not a silent change.
