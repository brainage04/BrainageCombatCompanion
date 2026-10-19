# Changelog

## Unreleased

- Correct the first-person swing translation and yaw sine phases to the historical client equations. This does not by itself establish full item-pose or combat parity.

## 1.0.0

- Add automatically selected BM 26.2, 1.8 and 1.7 presentation, using an explicit versioned server capability payload.
- Add block-hit/sword poses, held-item swings/positions, HUD-only cooldown hiding, armour hurt tint, bow/rod/eating poses, snappy render-only sneaking, legacy hurt tilt and sound presentation.
- Keep unknown/non-BM connections cosmetic-only, with every cosmetic defaulting off and all gameplay permissions cleared on reconnect/world replacement.
- Share the nested protocol mod with BM; keep reach, picking, miss delays, mining and movement unchanged.
