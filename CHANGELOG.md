# Changelog

## Unreleased

- Add a real Companion-versus-SparringBot agreement regression with provider admission, actual bot-simulation dimensions and step height, historical remote tracking and mouse-hit registration in both legacy modes. Use a separate real client without gameplay mods for the unsupported-human fallback control; document the distinction between server-simulated bots and human channel negotiation.
- Correct the 1.7 post-equipment hurt pass to submit its 0.4-alpha red model tint explicitly instead of accidentally supplying an outline colour and drawing an opaque-white player. Strengthen the real-renderer regression to inspect both body and enchanted-armour submission colours, and expose it through the documented `withCosmeticParityTests` client profile.
- Restore negotiated historical remote-player tracking, including 1/32 coordinates and version-specific rounding/teleports, three-tick interpolation, immediate head turns and signed-short dirty velocity. Reject updates from an inactive mode. Preserve native tracking for observers in different legacy modes, restore its base on either mode change and stop pending legacy interpolation at native resynchronization. Resend the shape roster with fresh mode permission, including same-world match transfers. Add real two-client fail-on-base coordinate and roster-transition controls, actual packet-application and permission checks, plus codec coverage.
- Fit every settings control within the available GUI height, including compact GUI scales after the particle category is added. Check bounds, overlap, caption width and text height at scales 2 and 3 with real client screenshots.
- Rebase the parity corrections onto MinecraftModConventions 3.0.1, migrate added client fixtures to its renamed helper package, and document negotiated behavior in the existing split mode/compatibility/development guides.
- Restore the historical critical sprite's missing pixel and both hit particles' UV inset. Generate the separate legacy texture from installed vanilla resources without bundling or downloading assets; add actual stitched-sprite and provider-UV fail-on-base controls.
- Restore historical individual critical/enchantment-hit particle movement, collision, colour fading, expiry and enchanted-hit tint, with the distinct 1.7 vertical collision origin. Keep native providers when cosmetics are disabled or modern mode is selected; add actual-provider fail-on-base lifecycle controls.

- Replace approximate rod-line shifts with historical first/third-person endpoint composition and float-indexed swing lookup. Preserve version-specific crouch origins without changing hook mechanics; add actual-renderer fail-on-base observations.
- Preserve negotiated 1.7 sneak-release eye-origin and camera interpolation using historical float offset decay, without changing physical dimensions or modern/1.8 and unsupported-client behavior. Add real-client whole/half-tick fail-on-base coverage.
- Omit client-simulated collision pushes involving the local player only in agreed legacy matches, matching the historical server-only collision dispatch. Preserve server handling, incoming motion packets and native modern/unagreed behavior; add actual incoming/outgoing push coverage.
- Restore negotiated historical input-scaling order, float relative-movement/ground-friction arithmetic, previous-tick air acceleration and jump/sprint-jump impulses for the local player. Preserve native modern/unagreed behavior and keep full collision/fluid simulation separate.
- Follow BM's negotiated 1.7 step height of 0.500 blocks through native synchronized attributes. The all-members agreement restores native 0.600 stepping on unsupported joins, exit or mode changes; add real two-client/server transition coverage.
- Negotiate historical sneak dimensions only for fully companion-supported legacy matches. Synchronize each affected player's 0.600 × 1.800 crouching box and 1.540 eye height with companion observers. Unsupported membership restores native sneak dimensions for the whole match, including mid-match joins and departures; modern matches and unsupported clients keep their native shape.
- Restore negotiated legacy remote-player attack prediction, including immediate local sprint reset, additive sprint/enchantment impulse, held-item enchantment particle decisions, sprinting criticals and no sweeping. Keep actual damage server-authoritative and native prediction outside agreed legacy matches.
- Restore historical entity picking only in agreed legacy BM matches, including the 0.1-float selection margin, float-rounded distances and distinct 1.7 bounded-scan / 1.8 scan-and-MISS behavior. Keep physical boxes and unagreed/modern connections unchanged.
- Restore the historical per-component 0.005 motion cutoff for the local player only in agreed legacy BM matches. Keep remote entities, modern matches and non-BM connections on native movement.
- Apply the legacy sneak-input slowdown on its first pressed tick without waiting for the modern cached crouch state. Keep physical dimensions and unagreed connections unchanged.
- Preserve historical signed-short own-player velocity in synchronized legacy BM matches through a negotiated shared-protocol 1.1.0 payload. Retain native send timing, motion application and unsupported/modern-client fallback; reject unknown versions and missing legacy permission.
- Correct the first-person swing translation and yaw sine phases to the historical client equations. This does not by itself establish full item-pose or combat parity.
- Replace approximate first-person item poses and held-item model displays with the historical composition, including the different 1.7 and 1.8 block-hit branches.
- Preserve historical third-person walk, held-arm, torso attack, crouch and idle-bob ordering instead of overwriting the finished sword arm with a fixed angle.
- Correct 1.7 flat-item texture orientation and third-person sword attachment after the animated arm; retain historical float lookup indexing without allocating another sine table.
- Cancel an existing sprint during active item use only in negotiated legacy BM matches. Non-BM clients and players without the companion keep native input behavior.
- Use the 1.7 wide-arm player model without post-1.7 jacket, sleeve or trouser overlays; preserve the selected 1.8 arm width and skin layers.
- Restore legacy hurt-camera amplitude and airborne pitch smoothing. Distinguish 1.7's 0.4-alpha red armour overlay from 1.8's untinted armour and preserve the 1.8 body's exact floating-point 0.3 red weight.
- Resolve historical hurt and projectile samples from a hash-verified runtime cache, with launcher-identity-gated downloads, an opt-out and visible fallback when samples are unavailable. No Mojang audio is bundled.
- Match native legacy input: discard clicks during already-active sword, bow or food use without attack or cosmetic swing, and send exactly one real swing before an ordinary legacy entity attack. Remove the obsolete attack-during-use path and its private visual-swing clock.

## 1.0.0

- Add automatically selected BM 26.2, 1.8 and 1.7 presentation, using an explicit versioned server capability payload.
- Add block-hit/sword poses, held-item swings/positions, HUD-only cooldown hiding, armour hurt tint, bow/rod/eating poses, snappy render-only sneaking, legacy hurt tilt and sound presentation.
- Keep unknown/non-BM connections cosmetic-only, with every cosmetic defaulting off and all gameplay permissions cleared on reconnect/world replacement.
- Share the nested protocol mod with BM; keep reach, picking, miss delays, mining and movement unchanged.
