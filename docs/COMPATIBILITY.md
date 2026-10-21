# Other servers

All cosmetics default OFF. Settings can enable individual visual/sound categories and select a 1.7 or 1.8 style, but never enable gameplay changes. Item animation uses the player's actual swing; discarded item-use clicks do not create a separate cosmetic swing.

On non-BM servers, reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics are vanilla. Explicit BM legacy agreements enable only the adaptations documented in [Automatic BM modes](MODES.md). Nonempty offhand/shield HUD information is preserved. Vanilla already hides an empty offhand HUD, so there is no misleading no-op toggle for it. Modern items without a historical equivalent keep their normal use presentation. Legacy visual presets do not promise pixel identity with an old game's resource pack.

The settings screen fits its row heights and spacing to the current GUI viewport. Cosmetic toggles, the sound-download preference, Reset and Done remain visible without overlapping at compact GUI scales.

## Vanilla client fix

On every server the companion also fixes one vanilla 26.2 renderer bug: a chunk unloaded and reloaded within one renderer update could stay cached but never render again. `ClientChunkCache.Storage.onChunkRemoved` and `onChunkAdded` (mixin `ClientChunkCacheStorageMixin`) now make the last event in the active update buffer win. This only affects which loaded chunks the section graph knows about; it changes no gameplay, networking or input behaviour.
