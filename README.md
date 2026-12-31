# LiteStrike — two Android clients, one game

LiteStrike has two installable Android clients built from the same source code:

- **LiteStrike Lite** — lower rendering load for weaker devices.
- **LiteStrike Full** — denser visuals on stronger devices.

Both clients share one account system and one game identity. A player can sign in from either client and use the same profile and rating. The variants are not separate games.

## Current prototype

- Offline 2.5D arena prototype.
- Training matches with simple bots.
- Touch controls.
- No network is needed for offline training.

## Shared account system

The Android app includes email/password registration and sign-in using Supabase Auth. Both clients use the same Supabase project, so the same email account resolves to the same server-side user ID in Lite and Full.

Before account login works, configure a Supabase project:

1. Create a free Supabase project.
2. Run `supabase/migrations/001_shared_accounts.sql` in its SQL Editor.
3. Copy the Project URL and the **publishable** key from the project's Connect dialog.
4. Add repository variables `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` under **Settings → Secrets and variables → Actions → Variables**.

For a local Gradle build, pass the same values through `-PSUPABASE_URL=...` and `-PSUPABASE_PUBLISHABLE_KEY=...`, or put them in the developer's untracked `~/.gradle/gradle.properties`.

Until configured, offline play remains available and account login displays that the backend is not configured. Never put a Supabase secret key or service-role key in the Android app.

Supabase currently lists a $0 Free plan with 50,000 monthly active users, 500 MB database space and 5 GB egress; free projects pause after one week of inactivity. This is suitable for development/testing, not a promise of always-on production hosting. See the [Supabase pricing page](https://supabase.com/pricing).

## Cross-client account guarantee

- Lite and Full use the same Supabase project URL and publishable key.
- Both builds use the same auth provider and profile schema.
- The server-side user ID, not the installed edition, identifies a player.
- Passwords are sent only to the Auth HTTPS endpoint and are never saved in app preferences.
- Access and refresh tokens are encrypted with an Android Keystore AES key before being stored locally.
- Player rating is not writable by the client through the profile table.

## Multiplayer status

The shared account foundation is present. Internet matchmaking, ranked matches, global leaderboard, real-time match authority, Bluetooth and Wi-Fi Direct sessions are still future milestones. Supabase Realtime supports authenticated low-latency Broadcast messages, but a competitive game still needs server-side match validation; clients must not be trusted to award rating or declare winners.

## Build

GitHub Actions runs unit tests and builds both variants:

- `assembleLiteDebug`
- `assembleFullDebug`

The Lite APK is checked against the 100 MiB target. Both APKs are uploaded as separate workflow artifacts for seven days after a successful run.

The project uses JDK 17, Gradle 8.7 and Android SDK 35.
