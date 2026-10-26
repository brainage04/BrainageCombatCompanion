# Building against the protocol

`brainage-combat-protocol` is its own project. It is not published to Maven Central yet, so the
Companion resolves it from a sibling Maven repository, exactly as the fleet resolves
`brainage-combat-protocol`'s sibling `HudRendererLib`:

```
../brainage-combat-protocol/build/local-repo
```

`build.gradle` declares that directory through `workspaceDependencies.siblingMaven`, filtered to the
single module, with Maven Central behind it for a real release. Pass
`-Pbrainage-combat-protocol.localRepository=<dir>` style overrides only through the plugin's own
properties; a different checkout goes at `../brainage-combat-protocol`.

## Making the 26.3 protocol artifact

The module still lives in the Brainage Minigames repository (`protocol/`). Until it moves to its own
repository, build it from an archive of that module, outside both repositories:

```sh
P=~/agent-work/companionport263/brainage-combat-protocol
git -C /path/to/BrainageMinigames.git archive r67/freeze protocol | tar -x -C "$P" --strip-components=1
git -C /path/to/BrainageMinigames.git show r67/freeze:LICENSE > "$P/LICENSE"
```

Then add a root build to that directory: `settings.gradle` naming the project, a `gradle.properties`
with `minecraft_version=26.3`, `loader_version=0.19.5`, `fabric_api_version=0.165.0+26.3`,
`architectury_loom_version=1.17.493` and `protocol_version=1.3.0`, and a `build.gradle` that keeps
the module's Loom setup (`architectury-loom` on the buildscript classpath, `loom-no-remap` plus
`loom`, Java 25, `include`-free `jar` with the licence) with two additions: the module's
`fabric.mod.json` gets `"minecraft": "~${minecraft_version}"` so the 26.3 build declares the line it
was built for, and a `maven-publish` repository at `build/local-repo` publishes the artifact there.

```sh
../brainage-combat-protocol/gradlew --no-daemon publishMavenPublicationToLocalRepository
```

The published `1.3.0` jar carries `fabric.mod.json` with `minecraft ~26.3`. The Companion's
`protocol_version` (the version it depends on and nests) and `protocol_range` (the version it
accepts in `fabric.mod.json`) live in `gradle.properties`; `./gradlew check` fails when the nested
jar is not the version the build depends on or is outside the range.

## Brainage Minigames itself

Only the `bmtest` lanes need BM, and only once BM has a 26.3 build: pass `-PbmCheckout=<BM
checkout>` to substitute its `:fabric` sources for `brainage_minigames`, or `-PbmRuntimeJar=<jar>`.
The default build needs neither the BM repository nor a BM checkout.
