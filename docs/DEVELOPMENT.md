# Building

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

The labelled [comparison index](../evidence/INDEX.md) covers the captured animations, settings and safety checks. After the BM profile, run `./tools/render_comparisons.py` in the same heavy allocation to regenerate the triptychs; it uses `ffmpeg` and `fc-match` from the host. Original 1280×720 frames remain in `evidence/screenshots`. The GameTest-only frame hook holds the attack bar empty during extraction because screenshot readback otherwise advances enough ticks to refill it; that hook is never included in the release mod.
