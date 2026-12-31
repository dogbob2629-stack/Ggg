# LiteStrike — two Android clients, one game

LiteStrike has two installable Android clients built from the same source code:

- **LiteStrike Lite** — lower rendering load for weaker devices.
- **LiteStrike Full** — denser ray rendering and extra visual details.

Both clients share the same game identity and protocol contract. They are intended to use the same player accounts, ranking, matchmaking, rooms and match servers. Installing one does not remove the other because they have separate Android application IDs.

## Current playable prototype

- Offline 2.5D FPS arena rendered with Android Canvas and ray casting.
- Training against bots with basic movement and attacks.
- Duel, training and arena entry points.
- Four prototype weapon classes: pistol, rifle, sniper rifle and shotgun.
- Touch controls for movement, looking, firing, reloading and changing weapon.
- No network access or special device permissions are needed for offline play.

## Shared-client compatibility

See `docs/CLIENT_COMPATIBILITY.md` for the shared protocol contract. The online backend, account sync, world ranking, cross-client matchmaking, Bluetooth and Wi-Fi Direct matches are not implemented yet. The two APKs are compatible client variants by design; they are not yet connected to a live multiplayer server.

## Build

GitHub Actions runs unit tests and builds both variants:

- `assembleLiteDebug`
- `assembleFullDebug`

The Lite APK is checked against the 100 MiB target. Both APKs are uploaded as separate workflow artifacts for seven days after a successful run.

The project uses JDK 17, Gradle 8.7 and Android SDK 35. No paid services or external game engine are required.
