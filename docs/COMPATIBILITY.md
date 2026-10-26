# Other servers

All cosmetics default OFF. Settings can enable individual visual/sound categories and select a 1.7 or 1.8 style, but never enable gameplay changes. Item animation uses the player's actual swing; discarded item-use clicks do not create a separate cosmetic swing.

On non-BM servers, reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics are vanilla. Explicit BM legacy agreements enable only the adaptations documented in [Automatic BM modes](MODES.md). Nonempty offhand/shield HUD information is preserved. Vanilla already hides an empty offhand HUD, so there is no misleading no-op toggle for it. Modern items without a historical equivalent keep their normal use presentation. Legacy visual presets do not promise pixel identity with an old game's resource pack.

The settings screen fits its row heights and spacing to the current GUI viewport. Cosmetic toggles, the sound-download preference, Reset and Done remain visible without overlapping at compact GUI scales.

## Legacy sounds

Historical attack, hurt, throw and pickup audio is never bundled. It is downloaded from Mojang's official servers only when the player switches **Legacy sound downloads** on; the default is off, and a server cannot turn it on. Enabling it downloads once, verifies every sample against Mojang's own index digest and then activates it from the local cache on any server. While the setting is off, an existing verified cache is still used, and without a cache the modern samples stay. The download contacts `piston-meta.mojang.com` and `resources.download.minecraft.net`.

## Vanilla client fix

On every server the companion also fixes one vanilla 26.3 renderer bug: a chunk unloaded and reloaded within one renderer update could stay cached but never render again. `ClientChunkCache.Storage.onChunkRemoved` and `onChunkAdded` (mixin `ClientChunkCacheStorageMixin`) now make the last event in the active update buffer win. This only affects which loaded chunks the section graph knows about; it changes no gameplay, networking or input behaviour.

## JEI recipe attribution

JEI is optional. Its Fabric [mod-name helper](https://github.com/mezz/JustEnoughItems/blob/26.3/Fabric/src/main/java/mezz/jei/fabric/platform/ModHelper.java) reads installed Fabric mod metadata and otherwise only capitalizes the namespace's first letter. The companion's optional `@Pseudo` mixin supplies **Brainage Minigames** solely for `brainage_minigames` when BM is not installed on the client. It has no JEI class dependencies, is skipped when JEI is absent, and does not alter names obtained from installed BM metadata or any other namespace.

## BM race boat prediction

A boat on a numeric `bm_<match>_<team>` team passes through another boat of the same match and its rider without shoving them, as BM's server does for Ice Boat Racing with `boat_collision` off. Boat membership signals this independent setting; the team's player collision rule stays `always`. A server without such boat membership sees vanilla boat collisions. Other matches, non-boat entities and nonnumeric team names retain vanilla collisions.
