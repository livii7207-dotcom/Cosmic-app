# Cosmic account server (Supabase) — setup

Cosmic accounts, profile/garage sync, Google sign-in and email
sign-in run on Liv's Supabase project:
`https://azhqheldbqndxdeymtlv.supabase.co`

The app ships only the project URL + **publishable** key. That key
is made to ship in client apps; row-level security protects each
account's rows. **Never** put the service-role / secret key in the
app, in chat, or in this repo — it bypasses row-level security.
The database password also never goes in the app or chat.

## 1. Create the tables (one paste)

1. Supabase dashboard → your Cosmic project → **SQL Editor**.
2. Open `supabase/schema.sql` in this repo, copy the whole file.
3. Paste, tap **Run**. "Success" = tables + RLS policies + the
   new-account profile trigger are in. Safe to run again.

Until this is done, sign-in can succeed but sync honestly reports
"Cloud tables aren't set up yet".

## 2. Email sign-in

Supabase dashboard → **Authentication → Providers → Email**: on
(it is on by default). Decide **Confirm email**:

- On (default): new email accounts must tap the confirmation link
  Supabase emails them before they can sign in. The app says so.
- Off: email accounts work immediately. Easier while testing.

## 3. Google sign-in

The app already gets a Google ID token on the phone (Credential
Manager, Liv's Google Cloud project) and exchanges it with
Supabase. Supabase must trust that token:

1. Google Cloud Console → APIs & Services → Credentials →
   **Cosmic Web** client → copy the **client secret**. The secret
   goes only into the Supabase dashboard in the next step — never
   into the app or chat.
2. Supabase dashboard → **Authentication → Providers → Google**:
   enable it.
3. **Client ID**: paste the Web client ID
   (`163879363887-vu206hehf1itm0evqrrue0foj2sethl6.apps.googleusercontent.com`).
4. **Client Secret**: paste the secret from step 1.
5. **Authorized Client IDs**: add BOTH ids, comma-separated —
   the Web ID above and the Android ID
   (`163879363887-di56qhg68kc4hlqi5q266bh1hi7jrufo.apps.googleusercontent.com`).
   Android ID tokens are issued for the Android client, so
   Supabase must list it or the exchange is rejected.
6. Save. Google changes can take a few minutes to propagate.

If the Google provider is not enabled yet, the app falls back
honestly: Google name/email are kept as a local profile and the
note says cloud sign-in isn't enabled in Supabase yet.

## 4. Passkeys (honest status)

A passkey needs a **relying-party domain** Cosmic controls, with:

1. A domain (e.g. `cosmic.example.com`) serving
   `/.well-known/assetlinks.json` naming package
   `com.orion.vehiclediagnostics` and the release signing
   certificate SHA-256 fingerprint.
2. Server endpoints that issue the WebAuthn challenge and verify
   the response (Supabase Edge Functions can host these), storing
   the credential public key per account.
3. Android Credential Manager `CreatePublicKeyCredentialRequest` /
   `GetPublicKeyCredentialOption` wiring in the app against those
   endpoints.

None of that exists yet, so the Profile passkey row says exactly
that instead of faking a passkey. Google + email accounts are the
real sign-in paths today; passkeys slot in once a domain exists.

## What syncs

- `profiles`: display name + email for the account.
- `garage_vehicles`: saved vehicles (nickname, VIN, year,
  description, last DTC count / battery volts / readiness).
- `scan_reports`: saved scan/VIN reports (codes, summary).

Sync pushes this phone's rows up and pulls rows saved from another
phone down. It never deletes local data. Saved keys, ORION chats
and credits do **not** sync.
