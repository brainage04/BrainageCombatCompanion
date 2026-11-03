# Automatic BM modes

BM's `skyport_minigames:combat_mode` values are `0` (`26.2`), `1` (`1.8`) and `2` (`1.7`). The current player's resolved active-match mode selects the presentation automatically. Duel overrides game overrides world. Lobbies, spectators and players outside active matches stay modern.

World combat gamerule changes reach existing matches that inherit the world default. BM snapshots per-game overrides when opening a match, so changing a game's stored setting affects its next match; the companion follows that new resolved mode without reconnecting.

The companion receives versioned `skyport_minigames:client_combat` state. Only explicit current-connection permission can bypass the client minimum-charge check. In legacy BM matches an ordinary entity attack sends one real arm swing before its attack packet, as in 1.7/1.8. Clicks while already blocking, drawing a bow or eating are discarded: the click itself emits no attack, swing packet or added cosmetic swing, and only the 1.7 use-while-mining rule below keeps a held block dig going, with its per-tick dig swings. Block-hitting alternates attack and use instead of attacking during uninterrupted item use. Active use also stops an existing sprint through normal sprint-state packets. The server remains authoritative and retains its independent attack-packet validation. Reconnects and world replacement clear permissions; unknown protocol/mode fails closed. No server names, chat or brand strings are trusted.

## Use while mining (1.7 only)

The 1.7.10 client let an item use start while a block was being dug, and kept digging during the
use. Its `Minecraft.runTick` drains a right click into `rightClickMouse` (`bao.java:1314-1343` in
that version's decompile), and `rightClickMouse` has no hitting-block gate (`bao.java:969-1015`);
1.8.9 added one by checking `PlayerControllerMP.getIsHittingBlock()` (`ave.java:1154`,
`bda.java:425-427`), a method the 1.7.10 controller does not have (`bje.java:83-190`).
`sendClickBlockToController` in 1.7.10 checks only `leftClickCounter` and calls
`onPlayerDamageBlock` every tick while the attack binding is held (`bao.java:917-938`,
`bje.java:127-175`), so the dig progress keeps accumulating while an item is used.

1.8.9 also paused the dig during a use: `sendClickBlockToController` skips its whole body while
`isUsingItem()` (`ave.java:1107-1120`). 26.3 kept both gates:
`Minecraft.startUseItem` returns early while `MultiPlayerGameMode.isDestroying()`
(`Minecraft.java:1691-1692`) and `continueAttack` skips while `player.isUsingItem()`
(`Minecraft.java:1590-1596`). A modern 26.3 client therefore cannot start eating while it digs.

Only an agreed 1.7 match restores the 1.7 rule: a use press while a block is being dug starts the
use and the block damage keeps accumulating during it, with the per-tick dig swings on the wire
as usual. `onPlayerDamageBlock` falls back into `clickBlock` for a new target (`bje.java:127-175`,
`bje.java:83-115`), so a dig can also start or resume during a use: hitting the ground while
eating, drinking or blocking digs it and swings the arm every tick, and the first-person view shows
that swing on top of the use pose, as 1.7.10's `ItemRenderer.renderItemInFirstPerson` applied the
swing rotation whatever the use action (`bly.java:311-316`). A dig begun during a use always
starts with a `START_DESTROY_BLOCK`, even on the block the last stopped dig was at: 1.7.10 and
26.3 would both continue that stale dig client-side (`bje.java:180-188` and
`MultiPlayerGameMode.sameDestroyTarget` ignore whether the dig is still running), so the server
would see no dig until the finish, time that finish from the stopped dig's start
(`ServerPlayerGameMode.java:236-256`) and show other players no cracks. The rule covers every
right-click use, exactly as the 1.7 client's `rightClickMouse` did, sword blocking included:
`ItemSword.onItemRightClick` calls `setItemInUse(stack, 72000)` (`aeh.java:60-63`), its use action
is `EnumAction.block` (`aeh.java:50-52`, `aei.java:4`), `EntityPlayer.isBlocking()` reports it
(`yz.java:103-105`), and the old damage path halves the hit with `(1 + damage) * 0.5` while that
use is active (`yz.java:726-728`). Blocking while digging is therefore genuine 1.7 behaviour, not
an extension: 1.8.9 and 26.3 removed it only by refusing the use press while a block is hit
(`ave.java:1154-1155`, `Minecraft.java:1691-1692`).

The rule is the mode's, not the item's, so a modern-only right-click use also starts while
digging in a 1.7 match: a trident, mace, spear or crossbow use behaves the same as food there.
No 1.7.10 client had those items; one mode rule beats an item whitelist that grows with every
item, and the owner accepted that difference.

Agreed 1.8 and 26.2 matches keep 26.3's input exactly, so a 1.8 match still ignores the use press
and every modern match still pauses mining during a use. Entity attacks stay discarded while an
item is in use in every mode, which is also the old rule: the 1.7 and 1.8 clients drained the
attack click queue during a use.

The server side needs nothing: 26.3's `ServerPlayerGameMode.handleBlockBreakAction`
(`ServerPlayerGameMode.java:163-265`) has no item-use gate and its use handlers do not touch the
destroy state, and `ServerGamePacketListenerImpl.handlePunch` only swings and resets the attack
strength (`ServerGamePacketListenerImpl.java:1764-1770`). No protocol payload and no BM change are
involved; the agreement's existing mode string is the only input.

## Negotiated movement and selection

Only an agreed legacy BM match enables these gameplay-facing adaptations. Cosmetic settings cannot grant them, and modern/unagreed connections keep their native behavior.

- The player's own velocity updates use historical signed-short encoding instead of 26.2's lossy LP-vector codec: clamp each component to ±3.9, truncate after multiplying by 8000, then decode by dividing by 8000. Existing server send timing and normal client motion application are retained. Unknown versions, another entity's ID and missing legacy permission cannot enable this path. Unsupported clients receive native motion packets.
- Entity picking uses the historical 0.1-float selection margin, float-rounded distances and distinct 1.7 bounded-scan / 1.8 scan-and-MISS behavior. Occluding blocks retain their actual shapes. This changes selection, not physical entity hitboxes or the server's independent packet-validation bounds.
- Local-player movement uses the historical per-component 0.005 low-motion cutoff, current-key sneak slowdown from the first pressed tick, per-key forward/strafe scaling, item-use slowdown and float relative-movement/ground-friction arithmetic. Air acceleration retains the preceding movement tick's sprint factor. Jump and sprint-jump impulses use historical float-derived values. Full modern collision/fluid simulation is not replaced.
- Legacy client-side collision pushes involving the local player are omitted, matching the old server-only collision dispatch. Server handling and incoming motion packets are preserved.
- A locally predicted sprint or Knockback-enchanted melee hit adds the historical victim impulse, multiplies the attacker's horizontal motion by 0.6 and immediately clears sprint. Held-item Sharpness contributes its historical particle decision; sprinting does not suppress an airborne critical and no sweep is selected. No actual client damage is applied; the server independently decides accepted hits and damage.
- Agreed remote players in the same legacy mode use the server's historical 1/32 position updates and version-specific rounding, two-tick cadence, movement/rotation thresholds and teleports. The client restores three-tick interpolation, immediate head turns, 1.7's teleport Y offset, 1.8's near-teleport suppression and historical signed-short remote velocity. Updates from a different legacy mode are rejected. Modern/unagreed observers and players in different legacy modes keep native tracking. Changing either side's mode restores the native tracker base before a new same-mode agreement begins.

Native position resynchronization also cancels any unfinished legacy interpolation immediately, so its remaining steps cannot alter the first resumed native movement tick.

## Swimming

1.7.10 and 1.8.9 have no swimming pose: the player keeps the 0.6 x 1.8 box and the 1.62 eye height in water, and sprinting changes nothing there (drag 0.8, acceleration 0.02, `motionY = motionY * 0.8 - 0.02`). 26.3 sets the swimming flag when a player sprints with the head under water and moves the player into the `SWIMMING` pose: a 0.6 x 0.6 box, a 0.4 eye height and sprint drag 0.9 without any sinking.

In an agreed legacy match the companion therefore never sets the swimming flag on any client-side player (they recompute it from sprint and water every tick), maps the `SWIMMING` pose to the standing box with the 1.62 eye height (which also stops the crawl fallback of `Player.updatePlayerPose`), and gives the local player the 1.7/1.8 water drag and sink rate. The match's `legacy_modern_swimming` setting reaches the client in the separate `skyport_minigames:client_swim` payload sent after each combat state; with it on, in 26.2 matches and without an agreement all of this is off and 26.3 swimming is unchanged. A server that never sends the payload leaves the ban on in legacy matches. The server applies the same pose and box rule to every member of the match, with or without this mod.

## Physical-shape agreement

BM enables historical sneak dimensions only when every online human match member can receive the mode, shape and remote-tracking payloads, including spectators. Provider-owned match bots are server-simulated, not unsupported human clients: their actual collision box, eye height and step height follow the agreed server shape without advertising client channels. Supported humans, bots and companion observers then use a 0.600 × 1.800 crouching box with a 1.540 eye height. Companion observers receive historical tracking of bots; bots retain native incoming tracking. Mid-match unsupported human joins restore native dimensions and remote tracking for the whole match, including bots; departures, mode changes and disconnects update or clear the agreement. Whenever the server sends fresh mode permission, it also resends the shape roster, including same-world match transfers.

The same agreement synchronizes 1.7 step height as 0.500 blocks. Unsupported membership or leaving the mode restores native 0.600 stepping. The 1.7 local eye origin additionally decays its sneak-release offset with historical float arithmetic; 1.8 has no such release transition.

Players without the companion are not forced into client-incompatible movement or crouch shapes. They retain native client prediction and native motion packets, while safe server-side damage, knockback and legacy item restrictions remain authoritative. Their remaining modern reach, movement and visual differences are not described as perfect historical parity.

## Presentation

The sword presentation composes historical arm animation, third-person attachment and textured item transforms separately. Biped animation uses float-indexed lookup into the existing sine table. Left-handed attachments mirror the old right-handed pose; 1.7.10 itself did not offer a left-handed option. Rod-line origins follow the separate historical first/third-person equations without changing hook mechanics.

Weapons added after 1.8 follow the item they replace: copper and netherite swords and tools take the same first-person transform, flat-item display and (for swords) third-person attachment and block pose as their iron counterparts, and the mace and spears take the historical first-person transform and flat-item display of a 1.7/1.8 tool. The trident keeps its modern pose: its in-hand model is a 3D special model with no flat 1.7 counterpart, and the 1.7 transform pushes its prongs out of view. Textures stay whatever the resource pack provides; a pack that only retextures the 1.7 swords leaves the newer weapons with the 26.3 art. A spear charge keeps the modern use pose, since 1.7 and 1.8 had no such use.

The particle category restores historical individual critical/enchantment-hit motion, ground collision, double-product colour fade, final expiry tick and the 1.7 vertical collision origin. Enchanted hits retain the historical 0.6 green multiplier. It also restores the UV inset and the critical sprite's missing pixel. The corrected critical sprite is generated locally from the installed vanilla image in a separate namespaced runtime pack; no Mojang texture is bundled or downloaded. Modern mode and disabled other-server cosmetics retain native providers and textures.

Historical hurt/throw/pickup samples are resolved through a hash-verified runtime cache, with launcher-identity-gated downloads, an opt-out and a visible fallback warning when unavailable. No Mojang audio is bundled.

These adaptations do not claim identical random seeds, complete old-client movement simulation, binary protocol equality or frame-perfect reproduction under different packet-arrival phases.

