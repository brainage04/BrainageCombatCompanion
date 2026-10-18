# Brainage Combat Companion

An original Fabric 26.2 client companion for Brainage Minigames (BM). Java 25 and Fabric API are required. Mod Menu is optional; an unbound, rebindable settings key is available in Controls.

## Automatic BM modes

BM's `brainage_minigames:combat_mode` values are `0` (`26.2`), `1` (`1.8`) and `2` (`1.7`). The current player's resolved active-match mode selects the presentation automatically. Duel overrides game overrides world. Lobbies, spectators and players outside active matches stay modern.

World combat gamerule changes reach existing matches that inherit the world default. BM snapshots per-game overrides when opening a match, so changing a game's stored setting affects its next match; the companion follows that new resolved mode without reconnecting.

The companion receives versioned `brainage_minigames:client_combat` state. Only explicit current-connection permissions can enable attacks during item use or bypass the client minimum-charge check. The server remains authoritative. Reconnects and world replacement clear permissions; unknown protocol/mode fails closed. No server names, chat or brand strings are trusted.

## Other servers

All cosmetics default OFF. Settings can enable individual visual/sound categories and select a 1.7 or 1.8 style, but never enable gameplay changes. The visual swing has a private clock, not the player's networked swing or attack timer.

Reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics are always vanilla. Nonempty offhand/shield HUD information is preserved. Vanilla already hides an empty offhand HUD, so there is no misleading no-op toggle for it. Modern items without a historical equivalent keep their normal use presentation. Legacy visual presets do not promise pixel identity with an old game's resource pack.

## Building

The shared protocol source lives in BM's `protocol/` subproject, so BM CI needs no companion checkout or mavenLocal artifact. Both release jars nest the same `brainage_combat_protocol` 1.0.0 mod; Fabric deduplicates it when both parents are present.

The companion uses a composite build of sibling `../BrainageMinigames`. Override it with `-PbmCheckout=/absolute/path/to/BM-checkout`. That checkout must contain the combat mode migration and protocol subproject.

Use the workspace's required `heavy` wrapper for every Gradle/JVM/client job. Example after checking `heavy status`:

```sh
setsid --fork --wait heavy --lock "$PWD/.gametest.lock" --mem 6G --quick -- ./gradlew --no-daemon -PbmCheckout=/path/to/BM build
```

Client runs/recordings must not use `--quick`. See the Minecraft workspace AGENTS.md for locks, memory reservation, logging and cleanup requirements.

The production client tests run the real release jars and start loopback-only local dedicated servers. Reserve `10G` and omit `--quick`:

```sh
./gradlew --no-daemon -PbmCheckout=/path/to/BM runProductionClientGameTest
./gradlew --no-daemon -PbmCheckout=/path/to/BM -PwithBmTests=true runProductionClientGameTest
```

Run each command inside the required `setsid --fork --wait heavy --lock "$PWD/.gametest.lock" --mem 10G -- ...` wrapper, logging output. The first is the non-BM control, the second loads BM too and switches real match modes. `-PbmRuntimeJar=/path/to/base-BM.jar` keeps the final BM API for compilation but runs the pre-change BM jar as a fail-on-base control. Profiles have separate `build/run/nonbm`, `bm`, and `bm-baseline` directories. BM test screenshots are written to `evidence/screenshots`; the comparison index describes what each frame demonstrates.

To verify byte-identical nested protocol packaging:

```sh
./tools/verify_nested_protocol.py /path/to/brainage_minigames-1.0.0.jar build/libs/brainage-combat-companion-1.0.0.jar
```

The labelled [comparison index](evidence/INDEX.md) covers the captured animations, settings and safety checks. After the BM profile, run `./tools/render_comparisons.py` in the same heavy allocation to regenerate the triptychs; it uses `ffmpeg` and `fc-match` from the host. Original 1280×720 frames remain in `evidence/screenshots`. The GameTest-only frame hook holds the attack bar empty during extraction because screenshot readback otherwise advances enough ticks to refill it; that hook is never included in the release mod.

## Licence and references

MIT, original implementation. OldAnimations, OverflowAnimations, Vidalia/Animatium, Combat Control and Nostalgic Tweaks were researched for feature scope and safety boundaries only. No implementation or assets were copied from them. Historical game sound assets are not bundled.
