# Building against the protocol

`brainage-combat-protocol` is its own project. It is not published to Maven Central yet, so the
Companion resolves it from a sibling Maven repository, exactly as the fleet resolves
`HudRendererLib`:

```
../brainage-combat-protocol/build/local-repo
```

`build.gradle` declares that directory through `workspaceDependencies.siblingMaven`, filtered to the
single module, with Maven Central behind it for a real release.

## Making the 26.3 protocol artifact

Access to the private `brainage04/brainage-combat-protocol` repository is required.
Build the revision pinned by `ci_prepare_siblings`, not the tip of its default branch. From
the Companion root, with a fresh sibling checkout and no existing work at that path:

```sh
gh repo clone brainage04/brainage-combat-protocol ../brainage-combat-protocol
git -C ../brainage-combat-protocol switch --detach "$(sed -n 's/^ci_prepare_siblings=brainage-combat-protocol@//p' gradle.properties)"
../brainage-combat-protocol/gradlew -p ../brainage-combat-protocol --no-daemon publish
```

This only publishes to the sibling's local repository. The Companion's
`protocol_version` (the version it depends on and nests) and `protocol_range` (the version it
accepts in `fabric.mod.json`) live in `gradle.properties`; `./gradlew check` fails when the nested
jar is not the version the build depends on or is outside the range.

## Skyport Minigames itself

Only the `bmtest` lanes need BM, and only once BM has a 26.3 build: pass `-PbmCheckout=<BM
checkout>` to substitute its `:fabric` sources for `skyport_minigames`, or `-PbmRuntimeJar=<jar>`.
The default build needs neither the BM repository nor a BM checkout.
