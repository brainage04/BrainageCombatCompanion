# Building against the protocol

`brainage-combat-protocol` is its own project. It is not published to Maven Central yet, so the
Companion resolves it from a sibling Maven repository, exactly as the fleet resolves
`HudRendererLib`:

```
../brainage-combat-protocol/build/local-repo
```

`build.gradle` declares that directory through `workspaceDependencies.siblingMaven`, filtered to the
single module, with Maven Central behind it for a real release. Pass
`-Pbrainage-combat-protocol.localRepository=<dir>` style overrides only through the plugin's own
properties; a different checkout goes at `../brainage-combat-protocol`.

## Making the 26.3 protocol artifact

The protocol has its own repository (`BrainageCombatProtocol`, branch `port/26.3`; for the port it is
the bare repository `~/agent-work/repos/BrainageCombatProtocol.git`). Brainage Minigames keeps the same
repository as its git subtree `protocol/` and builds it from that source, so both mods nest the
identical jar. Check it out beside the Companion and publish:

```sh
git clone -b port/26.3 ~/agent-work/repos/BrainageCombatProtocol.git ../brainage-combat-protocol
../brainage-combat-protocol/gradlew -p ../brainage-combat-protocol --no-daemon publish
```

The published `1.3.0` jar carries `fabric.mod.json` with `minecraft ~26.3`. The Companion's
`protocol_version` (the version it depends on and nests) and `protocol_range` (the version it
accepts in `fabric.mod.json`) live in `gradle.properties`; `./gradlew check` fails when the nested
jar is not the version the build depends on or is outside the range.

## Brainage Minigames itself

Only the `bmtest` lanes need BM, and only once BM has a 26.3 build: pass `-PbmCheckout=<BM
checkout>` to substitute its `:fabric` sources for `brainage_minigames`, or `-PbmRuntimeJar=<jar>`.
The default build needs neither the BM repository nor a BM checkout.
