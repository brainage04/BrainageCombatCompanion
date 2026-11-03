# Other servers

All cosmetics default OFF. Settings can enable individual visual/sound categories and select a 1.7 or 1.8 style, but never enable gameplay changes. Item animation uses the player's actual swing; discarded item-use clicks do not create a separate cosmetic swing.

On non-BM servers, reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics are vanilla. Explicit BM legacy agreements enable only the adaptations documented in [Automatic BM modes](MODES.md); one of them is input-facing: an agreed 1.7 match takes the 1.7 client's use-while-mining rule, while agreed 1.8 and 26.2 matches keep 26.3's input unchanged. Nonempty offhand/shield HUD information is preserved. Vanilla already hides an empty offhand HUD, so there is no misleading no-op toggle for it. Modern items without a historical equivalent keep their normal use presentation. Legacy visual presets do not promise pixel identity with an old game's resource pack.

The settings screen fits its row heights and spacing to the current GUI viewport. Cosmetic toggles, the sound-download preference, Reset and Done remain visible without overlapping at compact GUI scales.

## Trust model

The companion trusts a server's `skyport_minigames:client_combat` payload because it arrived on the registered channel; there is no handshake and no authentication. A BM server uses it to mirror classic combat. Any other server - hostile, or a minigame server that happens to use the same channel - can ask for the legacy adaptations described in [Automatic BM modes](MODES.md). The server remains authoritative, so the worst outcome is client- and server-side prediction disagreeing on that server (rubber-banding), and the `noAttackCooldown` flag only removes this client's own charge check, never the server's validation. The one other payload, `skyport_minigames:boat_drop_speed` (percentage and active flag, shared protocol 1.5.0), only makes the client hold its own Ice Boat Racing boat's speed in the air, capped at 3.6 blocks a tick, and the server's own movement checks still apply; a server that sends it can make that boat faster or slower in the air and nothing else. No payload can read files, send data or run code. Cosmetics stay under the player's own settings; a server cannot change them.

## Always-on hooks

These are not cosmetics and run on every server:

- **Vanilla chunk-cache fix** (below).
- **Historical critical sprite**: a small resource pack supplies one extra sprite pixel for the crit particle. The sprite is generated from the installed vanilla texture when a resource reload needs it, and a failed generation only logs and keeps the modern sprite.
- **Entity shader patch**: the 1.8 hurt-tint weight is patched into the loaded entity shader text. If a Minecraft update changes the patched line, the mod logs one warning and keeps the modern weight.

## Legacy sounds

Historical attack, hurt, throw and pickup audio is never bundled. It is downloaded from Mojang's official servers only when the player switches **Legacy sound downloads** on; the default is off, and a server cannot turn it on. Enabling it downloads once, verifies every sample against Mojang's own index digest and then activates it from the local cache on any server. While the setting is off, an existing verified cache is still used, and without a cache the modern samples stay. The download contacts `piston-meta.mojang.com` and `resources.download.minecraft.net`.

## Vanilla client fix

On every server the companion also fixes one vanilla 26.3 renderer bug: a chunk unloaded and reloaded within one renderer update could stay cached but never render again. `ClientChunkCache.Storage.onChunkRemoved` and `onChunkAdded` (mixin `ClientChunkCacheStorageMixin`) now make the last event in the active update buffer win. This only affects which loaded chunks the section graph knows about; it changes no gameplay, networking or input behaviour.

## JEI recipe attribution

JEI is optional. Its Fabric [mod-name helper](https://github.com/mezz/JustEnoughItems/blob/26.3/Fabric/src/main/java/mezz/jei/fabric/platform/ModHelper.java) reads installed Fabric mod metadata and otherwise only capitalizes the namespace's first letter. The companion's optional `@Pseudo` mixin supplies **Skyport Minigames** solely for `skyport_minigames` when Skyport Minigames is not installed on the client. It has no JEI class dependencies, is skipped when JEI is absent, and does not alter names obtained from installed Skyport metadata or any other namespace.

## BM race boat prediction

A boat on a numeric `bm_<match>_<team>` team passes through another boat of the same match and its rider without shoving them, as BM's server does for Ice Boat Racing with `boat_collision` off. Boat membership signals this independent setting; the team's player collision rule stays `always`. A server without such boat membership sees vanilla boat collisions. Other matches, non-boat entities and nonnumeric team names retain vanilla collisions.
