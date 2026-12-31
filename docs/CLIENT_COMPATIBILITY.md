# LiteStrike Lite + Full client compatibility

## One game, two clients

Lite and Full are separate Android APKs, not separate games. Both are built from the same Java source set and use the same protocol constants in `ClientProtocol`.

| Property | Lite | Full |
|---|---|---|
| Android application ID | `com.litestrike.mobile.lite` | `com.litestrike.mobile.full` |
| Game ID | `litestrike` | `litestrike` |
| Protocol version | `1` | `1` |
| Player profile schema | `player-profile-v1` | `player-profile-v1` |
| Match schema | `match-v1` | `match-v1` |
| Rating schema | `rating-v1` | `rating-v1` |
| Main difference | Fewer render columns, reduced bot update cost | Denser render columns and extra wall detail |

## Online compatibility rule

When multiplayer services are implemented, both clients must connect to the same service environment and share:
- account identity and player profile;
- rating and world leaderboard;
- queue and matchmaking rules;
- room and match identifiers;
- authoritative match results.

A client edition must never create a separate rating ladder. Matchmaking should only separate players when a future gameplay or protocol version is genuinely incompatible, not because one player installed Lite and another installed Full.

## Local connectivity

Bluetooth and Wi-Fi Direct will be transport options for nearby private matches. Those transports should use the same room and match message formats as online play, so Lite and Full clients can join the same local room. The required Android runtime permissions will be added only with that feature.

## Current implementation boundary

The shared identifiers and the two APK build variants are present. The online backend, account login, cloud profile persistence, rating service, cross-client matchmaking, Bluetooth and Wi-Fi Direct transport are not present yet. Offline play currently works independently on each device.
