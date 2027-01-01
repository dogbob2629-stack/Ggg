# LiteStrike Lite + Full client compatibility

## One game, two clients

Lite and Full are separate Android APKs built from the same source code:

| Property | Lite | Full |
|---|---|---|
| Android application ID | `com.litestrike.mobile.lite` | `com.litestrike.mobile.full` |
| Game ID | `litestrike` | `litestrike` |
| Protocol version | `1` | `1` |
| Profile schema | `player-profile-v1` | `player-profile-v1` |
| Rating schema | `rating-v1` | `rating-v1` |
| Main difference | Fewer render columns and reduced visual load | Denser render columns and extra wall detail |

## Real shared accounts

Both flavors compile the same `AuthClient` and `AuthSessionStore`. They authenticate against the same Supabase project. One username/password account therefore maps to the same server-side user ID in both clients; switching from Lite to Full does not create a second profile or a separate ladder.

Passwords are not written to local storage. Access and refresh tokens are encrypted using Android Keystore before being persisted. The app uses only the Supabase publishable key; no service-role or secret key belongs in a client build.

The account screen remains optional so offline training works before a backend is configured.

## Matchmaking wire contract

Both editions use `MatchmakingProtocol` to create the same versioned JSON queue request. The envelope carries the shared game ID, protocol version, request ID and payload schema. A queue request selects `casual` or `ranked` and a team size from 1 to 5. The client edition is intentionally not sent as a matchmaking field, so Lite and Full cannot accidentally be split into separate queues by their APK flavor.

Incoming server envelopes are checked for game ID, protocol version, a supported message type, request ID, payload presence and a 16 KiB size limit before being handed to game code. The authenticated server must identify players from the access token; it must never trust a player ID supplied in a queue payload.

The Android main menu now opens a matchmaking lobby. The lobby uses the authenticated queue RPC client to join, poll and cancel a ticket, and it pauses polling while the activity is not visible. This remains a client-side integration: the Supabase project must be configured and migrations 001–004 applied.

## Online play compatibility rule

Both clients must use the same account identity, player profile, rating, world leaderboard, queue, matchmaking rules, room IDs and authoritative match results.

A client edition must never create a separate rating ladder. Players should only be separated when a future gameplay or protocol version is genuinely incompatible, not because one player installed Lite and another installed Full.

## Local connectivity

Bluetooth and Wi-Fi Direct are planned as transport options for nearby private matches. Those transports should use the same room and match message formats as online play, so Lite and Full clients can join the same local room. The required Android runtime permissions will be added only with that feature.

## Current implementation boundary

Implemented: two Android client variants, shared username/password registration/login code, encrypted local session storage, an explicit refresh-token action, a shared profile schema migration, a validated edition-neutral matchmaking contract and an online lobby UI wired to queue join/status/cancel RPCs. Not yet implemented: a configured live backend project, trusted continuously running matchmaker worker, room transport, server-authoritative gameplay, global leaderboard synchronization, Bluetooth or Wi-Fi Direct transport. Offline training currently works independently on each device.


## Database queue foundation (migration 003)

Apply `supabase/migrations/003_matchmaking_queue.sql` after the two account migrations. It adds authenticated RPCs for joining, checking and cancelling a queue ticket. Tickets are keyed by the authenticated Supabase user ID, not the APK edition; Lite and Full therefore share the same queue namespace. The table is not directly readable or writable by client roles. A per-user transaction lock, idempotency key and partial unique index prevent duplicate waiting tickets.

The migration is not a complete matchmaking service: no worker currently groups tickets into 1v1–5v5 rooms, assigns a match ID, or streams room events. That remains a separate server-side milestone.


## Atomic match claiming (migration 004)

Apply `supabase/migrations/004_matchmaking_match_claim.sql` after migration 003. A trusted service-role worker can atomically claim exactly 2 × team_size waiting tickets for the requested mode and create a match record, assigning two teams. Concurrent claims use `FOR UPDATE SKIP LOCKED` to avoid assigning a player twice. The RPC is not executable by anonymous or authenticated client roles. This is a match-creation primitive, not a deployed worker or live game server.
