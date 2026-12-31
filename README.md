# LiteStrike — two Android clients, one game

LiteStrike has two installable Android clients built from the same source code:

- **LiteStrike Lite** — lower rendering load for weaker devices.
- **LiteStrike Full** — denser visuals on stronger devices.

Both clients share one account system and one game identity. A player can sign in from either client and use the same profile and rating. The variants are not separate games.

## Android device compatibility

The app is built as a pure-Java Android APK with `minSdk 23` (Android 6.0/API 23) and no native CPU-specific libraries, so the same APK can run on supported 32-bit and 64-bit Android devices. This includes Android phones from Redmi, POCO, Samsung, Motorola and other manufacturers that meet the Android version and hardware requirements. Lite uses a fixed low rendering budget; Full automatically reduces its render-column budget on lower-memory devices. Actual compatibility still depends on the device running Android 6.0 or newer, available memory, graphics drivers and available storage; no developer can guarantee every Android device ever made.

## Current prototype

- Offline 2.5D arena prototype.
- Training matches with simple bots.
- Touch controls.
- No network is needed for offline training.

## Shared username/password accounts

The Android clients use a username and password. Players do not need to enter an email address. A Supabase Edge Function securely maps the chosen username to an internal, non-deliverable authentication address; that address is never shown in the game. The service-role key stays on the server and is never included in either APK.

Both clients must use the same Supabase project. This makes the Supabase user ID the shared identity for Lite and Full.

### Backend setup

1. Create one Supabase project.
2. Run supabase/migrations/001_shared_accounts.sql in the SQL Editor.
3. Run supabase/migrations/002_username_accounts.sql in the SQL Editor.
4. Deploy the username-auth Edge Function from supabase/functions/username-auth.
5. Set Android build variables SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in GitHub Actions repository variables.

For local Gradle builds, pass those same values through -PSUPABASE_URL=... and -PSUPABASE_PUBLISHABLE_KEY=..., or use the developer's untracked ~/.gradle/gradle.properties.

The Edge Function uses the project's server-side SUPABASE_SERVICE_ROLE_KEY and SUPABASE_ANON_KEY environment values. Never copy a service-role key into Android, GitHub Actions build variables, or source code. The function has verify_jwt = false because it is the public registration/login entry point; it validates input and performs privileged user creation only on the server.

First registration/login requires internet. The app encrypts the returned access and refresh tokens with Android Keystore and stores them locally. That lets the device retain the signed-in profile identity when offline; online matches and leaderboard access still require internet. A local cached session is not proof that a network request is authenticated until its token is refreshed or validated.

Until the Supabase project and function are configured, offline play remains available and account login reports that the backend is not configured.

## Cross-client account guarantee

- Lite and Full use the same Supabase project URL and publishable key.
- Both builds use the same authentication endpoint and profile schema.
- The server-side user ID, not the installed edition, identifies a player.
- Passwords are sent only over HTTPS and are never saved in app preferences.
- Access and refresh tokens are encrypted with an Android Keystore AES key before being stored locally.
- Player rating is not writable by the client through the profile table.

## Multiplayer status

The shared account foundation is present. Internet matchmaking, ranked matches, global leaderboard, real-time match authority, Bluetooth and Wi-Fi Direct sessions are still future milestones. Competitive match results and rating changes must be validated server-side; clients must not be trusted to award rating or declare winners.

## Build

GitHub Actions runs unit tests and builds both variants:

- testLiteDebugUnitTest and testFullDebugUnitTest
- assembleLiteDebug
- assembleFullDebug

The Lite APK is checked against the 100 MiB target. Both APKs are uploaded as separate workflow artifacts for seven days after a successful run.

The project uses JDK 17, Gradle 8.7 and Android SDK 35.


### Matchmaking queue database foundation

After the account migrations, apply `supabase/migrations/003_matchmaking_queue.sql` in the same Supabase project. It creates a private queue-ticket table and authenticated RPCs to join, inspect and cancel a ticket. The server derives the player ID from the Supabase access token; clients cannot read or write queue rows directly. Repeated request IDs are idempotent, and a database uniqueness rule plus per-user transaction lock prevents one account from holding multiple waiting tickets.

This is the database foundation only. It does not yet pair players, create rooms, run a live queue worker, or start network matches. Do not advertise online matchmaking as available until the trusted matcher and live integration are deployed and tested.


### Server-side match pairing foundation

Migration `004_matchmaking_match_claim.sql` adds a private match table and an atomic RPC for a trusted service-role worker. A worker can claim exactly two teams for a selected mode and team size (1v1 through 5v5); concurrent workers use row locks with `SKIP LOCKED`, so the same queue ticket cannot be assigned twice. The function returns player IDs and team assignments only to the trusted worker. A continuously running worker, room transport and authoritative game server are still required before online matches can be played.
