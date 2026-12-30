# MZS — Watch. Listen. Together.

A private Android app for two built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Hilt**, **Media3 (ExoPlayer)**, **Supabase** (Auth, Postgrest, Realtime, Storage, Edge Functions), **LiveKit**, and **Firebase Cloud Messaging (FCM)**.

## Architecture
- `app/src/main/kotlin/com/mzs/app/ui/` — Compose screens, reusable components, theme, navigation (`Splash`, `Login`, `Pair`, `Main` 4-tab shell, `NowPlaying`, `MusicLibrary`, `MovieHub`, `MoviePlayer`, `Call`, `IncomingCall`).
- `app/src/main/kotlin/com/mzs/app/domain/` — Domain models, repository interfaces, and pure Kotlin sync/formatting utilities.
- `app/src/main/kotlin/com/mzs/app/data/` — Supabase repositories, local SQLite `RecentMoviesDatabase`, `AppPreferences`, Media3 playback/sync controllers, LiveKit `CallController`, FCM push handling, and foreground services.
- `app/src/main/kotlin/com/mzs/app/di/` — Hilt dependency injection modules.
- `supabase/` — Idempotent SQL schemas (Phases 2–8) and Deno Edge Functions (`livekit-token`, `send-push`).

## Prerequisites
- JDK 17
- Android SDK 37.2 (`compileSdk 37.2`, `targetSdk 37`, `minSdk 26`)
- Supabase project + Supabase CLI
- LiveKit Cloud project (or self-hosted LiveKit server)
- Firebase project (for FCM push notifications only)

## 1. Local Configuration (`local.properties`)
Copy `local.properties.example` to `local.properties` (gitignored) and fill in:
```properties
sdk.dir=<path-to-android-sdk>
SUPABASE_URL=https://<your-project>.supabase.co
SUPABASE_ANON_KEY=<your-anon-key>
LIVEKIT_URL=wss://<your-project>.livekit.cloud
```
Never put `service_role`, `LIVEKIT_API_SECRET`, Firebase service account JSON, or keystores in source code or Git.

## 2. Supabase Database & Storage Setup
Run these SQL scripts in order inside **Supabase Dashboard → SQL Editor**:
1. `supabase/schema.sql` (Profiles, Rooms, RLS, Pairing)
2. `supabase/schema_phase3.sql` (`last_seen`, public `avatars` bucket)
3. `supabase/schema_phase4.sql` (`messages`, `message_reactions`, Realtime, private `chat-media` bucket)
4. `supabase/schema_phase5.sql` (`songs`, `queue`, RPCs, Realtime, private `music` bucket)
5. `supabase/schema_phase6.sql` (`watch_sessions`, Realtime)
6. `supabase/schema_phase7.sql` (`call_sessions`, Realtime)
7. `supabase/schema_phase8.sql` (`fcm_tokens`, RLS)

## 3. Supabase Edge Functions & Secrets
```powershell
supabase login
supabase link --project-ref <YOUR_SUPABASE_PROJECT_REF>

# Phase 7: LiveKit token service
supabase secrets set `
  LIVEKIT_API_KEY="<YOUR_LIVEKIT_API_KEY>" `
  LIVEKIT_API_SECRET="<YOUR_LIVEKIT_API_SECRET>" `
  LIVEKIT_URL="wss://<YOUR_PROJECT>.livekit.cloud"
supabase functions deploy livekit-token

# Phase 8: FCM HTTP v1 push sender
$sa = Get-Content -Raw "<PATH_TO_FIREBASE_SERVICE_ACCOUNT.json>"
supabase secrets set FCM_SERVICE_ACCOUNT_JSON="$sa" WEBHOOK_SECRET="<RANDOM_LONG_SECRET>"
supabase functions deploy send-push
```
In **Supabase Dashboard → Database → Webhooks**, create HTTP `POST` webhooks pointing to `https://<YOUR_PROJECT_REF>.supabase.co/functions/v1/send-push` with header `x-webhook-secret: <RANDOM_LONG_SECRET>` on:
- `messages` (`INSERT`)
- `call_sessions` (`INSERT`, `UPDATE`)
- `watch_sessions` (`INSERT`)
- `songs` (`INSERT`)

## 4. Firebase Setup (FCM Only)
1. Register Android package `com.mzs.app` in Firebase Console.
2. Download `google-services.json` and place it at `app/google-services.json` (gitignored).
3. The app builds cleanly even before `google-services.json` is added (the `google-services` plugin is applied conditionally).

## 5. GitHub Actions CI Secrets
Add these secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `LIVEKIT_URL`
- `GOOGLE_SERVICES_JSON_BASE64` (base64 of `app/google-services.json`)

To encode `google-services.json` in PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json"))
```

## 6. Signed Release APK
1. Generate a keystore outside your repo (or gitignored):
```powershell
keytool -genkeypair -v -keystore mzs-release.jks -alias mzs -keyalg RSA -keysize 2048 -validity 10000
```
2. Add the signing values to `local.properties`:
```properties
KEYSTORE_FILE=C:\\path\\to\\mzs-release.jks
KEYSTORE_PASSWORD=<store-password>
KEY_ALIAS=mzs
KEY_PASSWORD=<key-password>
```
3. Build the R8-minified signed APK:
```powershell
.\gradlew.bat assembleRelease --no-daemon
```
Output: `app/build/outputs/apk/release/app-release.apk`.

## Tests
```powershell
.\gradlew.bat testDebugUnitTest --no-daemon
```
