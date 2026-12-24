# ORION AI key security

Current state (2026-12-23): the Gemini key is supplied only through the
Codemagic `AI_API_KEY` secret (injected into gradle.properties at build
time; no literal key in the repo or build files) and compiled into
BuildConfig. Requests send it in the `x-goog-api-key` header, never in
the URL, and the shared HTTP client has no logging interceptor, so the
key, chat contents, VINs and diagnostic data are not written to Logcat.

Limit: any key compiled into an APK can be extracted by someone who
examines the APK. Header-vs-URL and no-logging stop casual leaks, not
extraction.

Next step (needs Liv's go-ahead and accounts): move Gemini calls behind
an authenticated backend proxy, e.g. a Supabase Edge Function holding
the key as a server secret, with the app sending the user's Cosmic
session token instead. Then remove AI_API_KEY from Codemagic, rotate
the old key in Google AI Studio, and restrict the new server key.
Until then, keep the Codemagic secret set or ORION cloud chat/voice
will report the key is not set in the build (local ORION still works).
