# Brainage Combat Companion: acceptance and visual comparison

Original Fabric 26.2 implementation, captured against a loopback-only local BM dedicated server. Columns are **26.2**, **1.8**, **1.7**, selected by the real server payload while the client stays connected. The 26.2 column is vanilla presentation with the companion installed, not an unmodified client installation.

There are **57 BM source frames**, **2 non-BM source frames** and **19 labelled comparisons**. Full-resolution originals are in `screenshots/`, named `<26_2|1_8|1_7>-<state>.png`. Comparisons are resized, labelled real screenshots, not generated mock-ups. The cooldown comparison enlarges the crosshair region without altering its colours. `../tools/render_comparisons.py` reproduces the panels.

These are original legacy-style presets, not a claim of pixel-identical 1.7/1.8 resource packs or frame-perfect old-client timings. Phase numbers identify the test's requested waits; asynchronous screenshot readback can advance additional client ticks.

## Block-hit and sword blocking

The classic columns retain a blocking sword transform while a separate visual swing runs. Modern mode keeps its normal use/swing presentation. No additional swing packet is needed for a cosmetic-only block-hit.

![Block-hit comparison](comparisons/block-hit-3.png)

Additional phases: [stable blocking](comparisons/sword-block.png), [earlier block-hit](comparisons/block-hit-1.png).

## Held-item positions and sword swing

The legacy styles have distinct first-person placement and swing transforms. New items without a historical counterpart retain their normal use presentation.

![Held sword comparison](comparisons/sword-idle.png)

Swing phases: [earlier](comparisons/sword-swing-1.png), [later](comparisons/sword-swing-3.png).

## Cooldown indicator and empty-bar flash

The enlarged crosshair region shows the faint empty attack-bar background in modern mode and its absence in both classic modes. The actual indicator option is explicitly set to Crosshair for these captures. The test-only frame fixture holds the attack timer empty during extraction so readback cannot refill the bar before it is photographed. That fixture is absent from the release jar.

![Empty cooldown bar comparison](comparisons/cooldown-empty.png)

The production HUD hook changes presentation only. Bypassing the minimum-charge gameplay check is a separate permission that must come from the current BM connection.

## Armour hurt colour

The third-person capture is taken after actual server-side damage. Modern armour keeps its ordinary colour; classic armour receives the legacy-style hurt tint.

![Armour hurt comparison](comparisons/armour-hurt.png)

## Damage tilt

The attacker is offset from the player. The classic presentation fixes the visual hurt direction instead of using the modern directional camera response. Damage calculation and targeting are not changed by this camera hook.

![Directional hurt comparison](comparisons/hurt-tilt.png)

## Sneak camera and body presentation

The classic camera removes render-eye-height easing. The 1.7 preset also adjusts the crouched model's vertical offsets. This does not alter entity eye position, ray origin, hit selection, collision or movement. Still frames are not a timing benchmark for camera easing.

![Sneak transition comparison](comparisons/sneak-first-tick.png)

Additional views: [settled camera](comparisons/sneak-settled.png), [third-person body](comparisons/sneak-body.png).

## Bow draw

Each preset supplies its own first-person bow placement/draw transform. The actual draw, release, ammunition and projectile mechanics stay on the normal gameplay path.

![Bow draw comparison](comparisons/bow-draw-20.png)

Earlier phase: [bow draw](comparisons/bow-draw-10.png).

## Fishing rod

The classic hand position and rendered line origin differ from modern presentation. The bobber and its collision are not moved by this renderer.

![Fishing rod comparison](comparisons/rod-retrieve.png)

Additional phase: [rod cast](comparisons/rod-cast.png).

## Eating

The held-item transform changes while the normal use action continues. The non-BM test explicitly checks that cosmetic input does not interrupt item use or generate attack/swing packets.

![Eating comparison](comparisons/eat-18.png)

Earlier phase: [eating](comparisons/eat-12.png).

## Offhand and shields

Nonempty offhand HUD information is deliberately preserved in every mode. This capture has a golden apple in the offhand, visible at the left of each hotbar. Empty offhand slots are already hidden by vanilla, so there is no ineffective extra toggle. The companion does not invent shield or sword-blocking gameplay on other servers.

![Preserved offhand comparison](comparisons/offhand-preserved.png)

## Sounds

Audio cannot be demonstrated by a still screenshot. The client tests inspect the sound event actually resolved by Minecraft: the modern strong-attack sound remains normal in 26.2, classic presentation resolves it to the intentional empty sound, and rod cast/retrieve resolve to snowball-throw/item-pickup events. The non-BM control checks the same mapping only when the sound cosmetic is enabled. No historical sound files are bundled.

## Non-BM settings and safety control

Every cosmetic defaults off. The settings screen is available through optional Mod Menu or an unbound, rebindable Controls key. On a recognised BM connection, the current server mode overrides manual cosmetics. Otherwise settings can select cosmetics and a 1.7/1.8 visual style, never gameplay permissions.

![Non-BM defaults off](screenshots/nonbm-defaults-off.png)

![Non-BM settings](screenshots/nonbm-settings.png)

The actual non-BM client test enables each cosmetic separately while an item is in use. It checks that no attack or swing packet is added, the minimum-charge check remains vanilla, item use continues and disconnect leaves no server authority.

## Executed checks

- **Policy unit tests: 5 passed, 0 failed.** Defaults, modern-mode override, explicit legacy permissions, connection clearing, unsupported/inconsistent payload rejection and the independent cosmetic swing clock. [JUnit XML](logs/policy-tests.xml)
- **Non-BM production client GameTest: passed.** Actual release jar, actual local dedicated server, each cosmetic separately, packet/input safety, resolved sound mappings and default-off settings. [Log](logs/nonbm-production.log)
- **BM production client GameTest: passed.** Actual BM and companion release jars; mode changes 26.2 → 1.8 → 1.7 → 26.2 without reconnecting; real attack-during-use permission and minimum-charge checks; stored game-mode override on a newly opened match; spectator/resume/match-stop transitions; ordinary-client channel exclusion; one loaded protocol mod; all BM captures. [Log](logs/bm-production.log)
- **Fail-on-base control: failed as required against BM `9cd0f151`.** The client reaches the initial payload-agreement wait and times out because pre-change BM does not send the companion payload. This is an assertion failure, not a compilation or mixin-loading failure. [Expected-failure log](logs/prechange-bm-expected-failure.log)
- **Strict scoped Spotless Java checks passed** for all companion Java, both protocol classes, the new BM sync class and its changed Fabric initializer. Unrelated BM Java was not reformatted.
- **Release packaging check passed:** both parent jars embed the byte-identical `brainage_combat_protocol` 1.0.0; runtime loads it once. The companion release ZIP contains no GameTest frame fixtures or packet/sound audit mixins. [Packaging and SHA-256 evidence](logs/packaging.txt)

All Gradle/JVM/client jobs ran through the required `heavy` allocation. No live server/proxy was used and no public Minecraft server was connected. The BM server's broader regression suite is outside these scoped client acceptance runs.
