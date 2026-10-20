# Other servers

All cosmetics default OFF. Settings can enable individual visual/sound categories and select a 1.7 or 1.8 style, but never enable gameplay changes. The visual swing has a private clock, not the player's networked swing or attack timer.

Reach, pick boxes, ray origins, hit selection, occlusion, miss delays, movement, mining while using, click scheduling, item-use timing and projectile mechanics are always vanilla. Nonempty offhand/shield HUD information is preserved. Vanilla already hides an empty offhand HUD, so there is no misleading no-op toggle for it. Modern items without a historical equivalent keep their normal use presentation. Legacy visual presets do not promise pixel identity with an old game's resource pack.

## JEI recipe attribution

JEI is optional. Its Fabric [mod-name helper](https://github.com/mezz/JustEnoughItems/blob/26.2/Fabric/src/main/java/mezz/jei/fabric/platform/ModHelper.java) reads installed Fabric mod metadata and otherwise only capitalizes the namespace's first letter. The companion's optional `@Pseudo` mixin supplies **Brainage Minigames** solely for `brainage_minigames` when BM is not installed on the client. It has no JEI class dependencies, is skipped when JEI is absent, and does not alter names obtained from installed BM metadata or any other namespace.

