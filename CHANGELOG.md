# Changelog

## Unreleased

- Fix a vanilla 26.2 client bug where a chunk removed and reloaded within one renderer update stays in the chunk cache but is dropped from the section occlusion graph and never renders again (seen as permanently missing walls after teleports). `ClientChunkCache.Storage.onChunkRemoved`/`onChunkAdded` now cancel the opposite pending event in the active update buffer, so the last event wins. Render-only; always active, independent of server and cosmetic settings.

## 1.0.0

- Add automatically selected BM 26.2, 1.8 and 1.7 presentation, using an explicit versioned server capability payload.
- Add block-hit/sword poses, held-item swings/positions, HUD-only cooldown hiding, armour hurt tint, bow/rod/eating poses, snappy render-only sneaking, legacy hurt tilt and sound presentation.
- Keep unknown/non-BM connections cosmetic-only, with every cosmetic defaulting off and all gameplay permissions cleared on reconnect/world replacement.
- Share the nested protocol mod with BM; keep reach, picking, miss delays, mining and movement unchanged.
