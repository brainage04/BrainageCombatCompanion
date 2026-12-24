# Building

The protocol is its own project. The companion resolves `brainage-combat-protocol` from a sibling Maven repository, `../brainage-combat-protocol/build/local-repo`, exactly as the fleet resolves HudRendererLib, with Maven Central as the fallback for a released artifact. [tools/README-protocol.md](../tools/README-protocol.md) describes how that 26.3 artifact is built and published from BM's `protocol/` module. Both release jars nest the same `brainage_combat_protocol` `2.0.0` mod, and Fabric deduplicates it when both parents are present. Protocol version 2 registers the combat-state, velocity, negotiated shape, remote-tracking and boat drop-speed payloads.

`protocol_version` in `gradle.properties` is the version the build depends on and nests, and `protocol_range` is what `src/main/resources/fabric.mod.json` accepts. The range, not an exact pin, keeps a BM jar that nests a newer compatible protocol from making the loader reject this one. `./gradlew check` (and so `build`) runs `verifyNestedProtocol`, which opens the mod jar, finds the nested `brainage_combat_protocol` and fails when it is not that version or does not satisfy the dependency `fabric.mod.json` declares, so a protocol bump cannot silently ship a jar whose declared dependency is wrong.

Skyport Minigames itself is only a `bmtest` dependency. Its composite build is included only when `-PbmCheckout=/absolute/path/to/BM-checkout` is passed, and the default build needs neither the BM repository nor a BM checkout. That checkout must contain the combat mode migration and protocol subproject.

Continuous integration runs one command, `./gradlew build`: it compiles the mod and both test source sets, runs the unit tests, and runs `verifyNestedProtocol`. Its one external input is the protocol artifact from the sibling repository above (Maven Central once a release exists), so a hosted workflow can only be added once the protocol is published. Until then the same command is the gate for every change.

The three codec tests in `src/test` (`CombatShapePayloadTest`, `CombatVelocityPayloadTest` and `CombatTrackingPayloadTest`) cover the protocol classes, which live in the protocol project, not here. They are the candidates to move with the protocol when it gets its own repository and test suite. Until then they stay, because they pin the wire bytes this client depends on.

Use the workspace's required `heavy` wrapper for every Gradle/JVM/client job. Example after checking `heavy status`:

```sh
setsid --fork --wait heavy --lock "$PWD/.gametest.lock" --mem 6G --quick -- ./gradlew --no-daemon build
```

Client runs/recordings must not use `--quick`. See the Minecraft workspace AGENTS.md for locks, memory reservation, logging and cleanup requirements.

The production client tests run the real release jars and start loopback-only local dedicated servers. Reserve `10G` and omit `--quick`:

```sh
./gradlew --no-daemon runProductionClientGameTest
./gradlew --no-daemon -PbmCheckout=/path/to/BM -PwithBmTests=true runProductionClientGameTest
```

Skyport Minigames declares `procedural_dungeon` as a hard dependency, so a BM lane also loads that
mod's jar: `-PpdRuntimeJar=/path/to/procedural_dungeon-1.0.0.jar`, or, when omitted, the jar the BM
checkout's gitMod build left in `.gradle/minecraftmodconventions/git-mods/ProceduralDungeon/<commit>/build/libs`.
A BM lane without either fails at configuration with that instruction.

Run each command inside the required `setsid --fork --wait heavy --lock "$PWD/.gametest.lock" --mem 10G -- ...` wrapper, logging output. The first is the non-BM control, the second loads BM too and switches real match modes. `-PbmRuntimeJar=/path/to/base-BM.jar` keeps the final BM API for compilation but runs the pre-change BM jar as a fail-on-base control. Profiles have separate `build/run/nonbm`, `bm`, and `bm-baseline` directories. BM test screenshots are written to `evidence/screenshots`, and the comparison index describes what each frame demonstrates.

Additional client profiles use the same heavy wrapper and composite BM checkout:

- `-PwithCosmeticParityTests=true`: fixed-state real renderer submissions, historical model/item/block/swing transforms, hurt composition, camera tilt and airborne pitch. The hurt regression inspects actual body and enchanted-armour submission colours. Writes `build/run/cosmetic-parity/build/legacy-cosmetic-parity.jsonl`.
- `-PwithInputTests=true`: the 1.7 client's use-while-mining input against a real dedicated server (`UseWhileMiningClientGameTest`). Holds the attack binding on a dirt block, then presses the use binding with cooked beef in hand, and then tests the other order by eating first and pressing attack at the block. It pins all three policy states: 26.3 keeps 26.3's input (the use press is ignored and mining continues, and an attack press during the eat neither digs nor swings), 1.7 starts the item use and keeps the dig going and digs and swings every tick when the block is hit during the eat, and a client with no agreement stays vanilla. This is a non-BM lane and delivers the mode through `CombatPolicy.receive` with the payload a BM match of that mode sends, because the transport is BM's, not this mod's.
- `-PwithWeaponPoseTests=true [-PweaponPosePack=/absolute/path/pack.zip]`: a non-BM 1.7 agreement holding the iron sword and the weapons added after 1.7 (copper and netherite sword and axe, mace, iron spear, and the trident as the control that keeps the modern pose). Fails when any of them takes the other pose, and writes first-person idle/swing/block and third-person idle/swing frames to `evidence/screenshots/weapon-<vanilla|pack>-<item>-*.png`, the second set with the given resource pack enabled.
- `-PwithVelocityTests=true`: actual applied motion vectors across legacy/modern modes, unsupported-channel fallback and permission rejection. Writes `build/run/velocity/legacy-velocity.jsonl`.
- `-PwithEatSwingBmTests=true`: real client and BM server in a 1.7 Classic match: eating while holding attack at a dirt block (it must break on the server inside the eat, with dig starts and swings on the wire), then eating while clicking at the opponent (no attack is sent and no damage lands, as in 1.7.10). Fails when BM's anticheat report lists any finding for the player. Prints `EAT_SWING_*` lines to the client log.
- `-PwithShapeTests=true`: real two-client/server shape agreement, observer synchronization, step-height transitions, historical remote-player coordinates and unsupported joins. The same fixture checks actual three-tick remote interpolation, teleport/head/velocity handling, mode/version/permission rejection, mixed-mode target/observer transitions, same-world match-transfer roster refresh and the first native tick while legacy interpolation is pending. It also checks resumption of native relative-position decoding. Writes under `build/run/shape`.
- `-PwithBotShapeTests=true -PsbRuntimeJar=/absolute/path/to/sparringbots-1.0.0.jar`: actual provider-admitted SparringBot with a connected Companion client in 1.7 mode. Checks server and in-simulation crouch dimensions, eye/step height, historical remote tracking and real mouse-hit registration, then connects a second real client without Companion, BM or SB to check unsupported-human fallback. The SB jar is also a compile dependency, so use a current BM-compatible SB release artifact. Writes `build/run/bot-shape/legacy-bot-shape.jsonl`.
- `-PwithReachTests=true`: actual local-player ray selection, collision margin, occlusion and mode boundaries. Writes under `build/run/reach`.
- `-PwithMovementTests=true`: actual local-player low-motion cutoff and sneak input boundaries. Writes under `build/run/movement`.
- `-PwithSwimTests=true`: a real client runs one course (walk in, swim, sprint swim, rise, dive, crouch across the waterline, crawl tunnel, dry land, glide, swim then respawn) in vanilla 26.3, on a server without an agreement with the sneak cosmetic on, and in agreed 26.3 and in agreed 1.7 combat, each with it on and off. While the player is in water, swimming, crawling or gliding, every tick must equal vanilla in position, velocity, pose, box, eye height, camera height and view rotation, and in body pose while swimming, crawling or gliding. The camera must follow vanilla's easing in every drawn frame, and may not jump when a crouching player crosses the shore. Jumping out of the water is not compared, because 1.7 air movement applies above it. Writes `build/run/swim/swim-vanilla-parity.jsonl`.
- `-PwithPredictionTests=true`: real local-player attack prediction, additive impulses, sprint reset and particle decisions. Writes under `build/run/prediction`.
- `-PwithPhysicsTests=true`: actual travel/jump arithmetic and incoming/outgoing collision-push observations. Writes `build/run/physics/legacy-physics.jsonl`.
- `-PwithRodTests=true`: actual fishing-renderer line endpoints. Writes `build/run/rodline/legacy-rodline.jsonl`.
- `-PwithParticleTests=true`: actual-provider particle movement/colour/collision/expiry. Writes `build/run/particles/legacy-particles.jsonl`.
- `-PwithParticleSpriteTests=true`: actual stitched sprites and provider-selected UV bounds. Writes `build/run/particle-sprites/legacy-particle-sprites.jsonl`.
- `-PwithGridlinesTests=true`: the settings screen's column, at GUI scale 2 in an 854x480 window and GUI scale 4 in a 1280x960 window, with the last button scrolled into view and reached by Tab. Writes `build/gridlines/geometry.json` and a screenshot when `COMPANION_GRIDLINES_DIR` names a directory.

These are scoped component/transition tests, not a claim of complete historical combat parity. Fail-on-base controls use the same fixtures against their corresponding earlier production source or server jar. The parity report retains separate real historical-client traces and source hashes.

To compare both release parents' nested protocol byte for byte as well:

```sh
./tools/verify_nested_protocol.py /path/to/skyport_minigames-1.0.0.jar build/libs/brainage-combat-companion-1.0.0.jar
```

That script reads `protocol_version` from `gradle.properties`, which together with `protocol_range` is the source of truth for this build.

The labelled [comparison index](../evidence/INDEX.md) covers the captured animations, settings and safety checks. After the BM profile, run `./tools/render_comparisons.py` in the same heavy allocation to regenerate the side-by-side comparisons, using `ffmpeg` and `fc-match` from the host. Original 1280×720 frames remain in `evidence/screenshots`. The GameTest-only frame hook holds the attack bar empty during extraction because screenshot readback otherwise advances enough ticks to refill it, and that hook is never included in the release mod.
