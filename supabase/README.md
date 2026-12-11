# Squads, sync and Google sign-in backend (Supabase free tier)

Everything except squads and cloud backup works offline with no server. To turn them on:

1. Create a free project at supabase.com.
2. **SQL Editor:** run every file in `migrations/` in name order
   (`20261211000000_init.sql`, then `20261212000000_day_deeds.sql`), or `supabase link` +
   `supabase db push` with the CLI.
3. **Authentication → Sign In / Providers:**
   - **Allow anonymous sign-ins: on.** Every install starts as an anonymous account.
   - **Allow manual linking: on.** Needed so "Continue with Google" upgrades that anonymous
     account in place (same user id, squads and history kept).
   - **Google: enabled.** Client ID = your *Web* OAuth client ID; Client Secret = its secret.
     Leave "Skip nonce check" off (the app sends a nonce).
4. **Google Cloud Console → APIs & Services** (one project for both clients):
   - OAuth consent screen: app name, support email; add your testers while it's in Testing.
   - Credentials → Create OAuth client ID → **Web application** (no origins or redirects
     needed for the Android flow). This ID goes in the app *and* in Supabase.
   - Credentials → Create OAuth client ID → **Android**: package `app.wakt`, and the SHA-1 of
     every key that signs the app (debug: `keytool -list -v -keystore ~/.android/debug.keystore
     -storepass android -alias androiddebugkey`; add the release / Play signing SHA-1 later).
     The app never uses this ID directly; Google checks the signature against it.
5. **App config:** copy `.env.example` to `.env` at the repo root (git-ignored) and fill in
   `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` (Project Settings → API Keys → Publishable key,
   `sb_publishable_…`) and `GOOGLE_WEB_CLIENT_ID`. The **secret key** (`sb_secret_…`) is for
   servers and the CLI only: never put it in the app config (the build refuses one).
   Environment variables of the same names override `.env`; `local.properties` is the fallback.
6. Rebuild and install. Settings → Account shows "Continue with Google", and the Squads tab
   offers "Create a squad" and "Join with a code".

## Accounts and sync

- First launch signs in anonymously. "Continue with Google" calls `linkIdentityWithIdToken`,
  so the same account gains a Google identity.
- If that Google account already exists (reinstall, second phone), the app signs in to it
  instead. Squads switch to that account's, every local day is uploaded to it, and its
  history is merged into the phone (`IbadahRepository.mergeRemoteHistory`): a prayer already
  marked on the phone keeps its status, a day that already has deeds keeps them.
- Each account's own history is pulled once (`SquadSync.restoreHistory`); after that the
  15-minute sync only pushes.
- Sign out returns to a fresh anonymous account. Nothing logged on the phone is deleted.

## What the server enforces

- XP, heatmap levels and profile totals are **computed by triggers** from raw prayer
  statuses and deed counts, with the same caps and 1.5x rule as `XpEngine.kt`. Clients
  can't write `total_xp`, `level`, `lifetime_xp` or `season_xp`.
- Squads are invisible to non-members; the only way in is `join_squad(code)`. Max 15
  members, max 10 squads per person.
- Squadmates see each other's profile and **only the last 7 days** of logs (the strip on
  member cards). Older history stays private.
- Nudges: only between members of the same squad, at most **one per sender, recipient and
  wakt** (unique key). Only the recipient can mark one seen.
- Leaving a squad removes access to its members' data immediately.

## Testing the SQL without a Supabase project

`tests/run_local.sh` starts a throwaway Postgres 17 container, adds a minimal stand-in for
Supabase's `auth` schema and roles (`tests/supabase_stub.sql`), applies the migration and
runs `tests/rls_test.sql`. It prints `ALL RLS TESTS PASSED` on success.

## Nudge delivery

There's no push service (that would need Firebase Cloud Messaging plus a server function).
Reminders are fetched by the app's sync, which runs:

- at the start of every wakt and at the "ending soon" alarm (exact alarms, so on time),
- every 15 minutes in the background (Android's minimum),
- when the app opens and a few seconds after any check-in.

So a nudge sent mid-wakt typically arrives within 15 minutes. Reminders for a wakt that has
already ended, or a prayer already logged, are marked seen without a notification.

## Running the full stack locally (what development uses)

```sh
npx supabase start -x studio,imgproxy,storage-api,edge-runtime,logflare,vector,supavisor,mailpit,postgres-meta,realtime
adb reverse tcp:54321 tcp:54321      # phone reaches the stack at 127.0.0.1:54321
```

Put `supabase.url=http://127.0.0.1:54321` and the printed `PUBLISHABLE_KEY` in `local.properties`
(`supabase.publishableKey=`).
For Google sign-in against the local stack, copy `supabase/.env.example` to `supabase/.env`
(the CLI loads it) and restart the stack.

To test sign-in and restore without touching your real history, install a side-by-side copy:
`./gradlew :app:installDebug -Psandbox` (package `app.wakt.sandbox`). It's signed with the same
debug key, but Google matches package name too, so add a second Android OAuth client for
`app.wakt.sandbox` with the same SHA-1.
Debug builds allow plain HTTP to 127.0.0.1 only (`app/src/debug/res/xml/network_security_config.xml`);
release builds still require HTTPS. `adb reverse` resets when the phone reconnects. Stop the stack
with `npx supabase stop`.
