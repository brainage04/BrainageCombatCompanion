# Changelog

## 1.0.0

- Add automatically selected BM 26.2, 1.8 and 1.7 presentation, using an explicit versioned server capability payload.
- Add block-hit/sword poses, held-item swings/positions, HUD-only cooldown hiding, armour hurt tint, bow/rod/eating poses, snappy render-only sneaking, legacy hurt tilt and sound presentation.
- Keep unknown/non-BM connections cosmetic-only, with every cosmetic defaulting off and all gameplay permissions cleared on reconnect/world replacement.
- Share the nested protocol mod with BM; keep reach, picking, miss delays, mining and movement unchanged.
- Predict BM Ice Boat Racing's `boat_collision` off on the client: your boat passes through the other boats of your race (BM `bm_<match>_<team>` teams with collision rule `never`) and the racers in them; every other collision stays vanilla.
