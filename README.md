# Brainage Combat Companion

An original Fabric 26.4.1 client companion for Skyport Minigames (Skyport).

## Features

- [Automatic BM modes](docs/MODES.md) – BM's `skyport_minigames:combat_mode` values are `0` (`26.3`) and `1` (`1.7`). The current player's resolved active-match mode selects the presentation automatically. Duel overrides game overrides world. Lobbies, spectators and players outside active matches stay modern.

- [Other servers](docs/COMPATIBILITY.md) – All cosmetics default OFF.
- JEI, when installed, labels BM's server recipes **Skyport Minigames**, even without the full BM mod on the client. Without JEI this compatibility hook does nothing. An installed BM mod's own display name and all other recipe namespaces are left unchanged.

- Menu cursor – When a server closes a screen and opens another within a second (BM reopening a menu after its sign input, or a server that closes one chest menu before opening the next), the cursor stays where it was instead of moving to the middle of the window. This applies on every server and changes nothing else about input.

- Long chat auto-split – Chat messages accept up to 1016 characters and split on word boundaries into at most 4 signed vanilla chat messages (`<= 256` characters each) on every server. Slash commands stay at Minecraft's 256-character input limit and pass straight through vanilla handling. On servers speaking the combat protocol, a leading `!` shout prefix is copied onto continuation chunks.

## Getting started

### Dependencies

- Minecraft 26.4.1
- Fabric Loader 0.20.0 or newer with Fabric API
- Java 25 or newer
- Skyport Minigames on the server for automatic BM modes (optional on other servers).

Install on the client.

## Commands

No commands yet.

Mod Menu is optional, and an unbound, rebindable settings key is available in Controls.

## Configuration

All cosmetics default OFF. Settings can enable individual 1.7 visual and sound categories, and never enable gameplay changes.

[Other-server settings](docs/COMPATIBILITY.md).

## Compatibility

The server remains authoritative. A `skyport_minigames:client_combat` payload is trusted as BM's own capability message (there is no handshake): only that payload can enable the gameplay adaptations, and every one of them stays a presentation or prediction hint the server overrides. See [other servers](docs/COMPATIBILITY.md). The one other payload that changes how the game plays is `skyport_minigames:boat_drop_speed` (below): it only affects your own boat in a BM Ice Boat Racing race, and only while the server says the whole race can use it.

On non-BM servers, reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics stay vanilla. Explicit active legacy BM agreements enable the scoped selection, movement, prediction, input and shape adaptations described below, while unsupported clients retain native prediction and dimensions.

In a BM Ice Boat Racing race with `boat_collision` off, your own boat passes through the other boats of that race and the racers in them, without bumping or shoving them. It reads only the scoreboard teams the server sends: a boat joins BM's numeric `bm_<match>_<team>` team only when boat collision is off. Player collision rules remain vanilla and do not control this boat-only opt-out. Other servers, other matches and every other entity retain vanilla collisions.

In a BM Ice Boat Racing race whose `boat_air_drag` setting is below 100 and in which every racer has the Companion, your own boat keeps its speed through the air: BM sends a `skyport_minigames:boat_drop_speed` payload (percentage and a race-active flag) and the Companion applies that share of the loss vanilla's air drag would cost the boat: 0 keeps the take-off speed for the whole fall (no drag and no lurch on landing), 50 half the loss, 99 about vanilla, 100 is vanilla. A boat that hits a wall in the air goes back to vanilla for that fall. One racer without the Companion leaves the whole race on the server's landing refund, so nobody keeps a drop that a vanilla client beside them loses. Nothing else changes, and on any other server or in any other game the payload is never sent.

See [Automatic BM modes](docs/MODES.md) and [other servers](docs/COMPATIBILITY.md).

## Documentation

- [Automatic BM modes](docs/MODES.md)
- [Other servers](docs/COMPATIBILITY.md)
- [Development](docs/DEVELOPMENT.md)
- [Comparison index](evidence/INDEX.md)

MIT, original implementation. OldAnimations, OverflowAnimations, Vidalia/Animatium, Combat Control and Nostalgic Tweaks were researched for feature scope and safety boundaries only. No implementation or assets were copied from them. Historical game sound assets are not bundled and are downloaded from Mojang only when the player switches downloads on.
