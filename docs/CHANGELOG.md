# Change Log — Mouse Flight Fork (26.2)

Base: **Immersive Aircraft 1.7.0** for Minecraft 26.2 by Luke100000 (GPL-3.0-only).
This document records every difference from upstream on the 26.2 branch (Fabric + NeoForge), why
it exists, and where it lives. The 1.20.1 and 1.21.1 branches have their own change logs; this
file only covers what is specific to 26.2 and the fork features ported to it.

---

## 1. Platform

| | |
|---|---|
| Minecraft | 26.2 |
| Java | 25 |
| Fabric | Loader 0.19.5+, Fabric API 0.160.0+26.2 |
| NeoForge | 26.2.0.88 |
| Cloth Config | 26.2.155 (optional, only for the in-game config screen) |
| ModMenu | 20.0.2 (optional, Fabric config screen entry) |
| Mod version | `1.7.0+1.5.6` (`<upstream>+<fork release>`) |

Artefacts: `IA-MouseFlight-v1.5.6-26.2-fabric.jar`, `IA-MouseFlight-v1.5.6-26.2-neoforge.jar`.

---

## 2. Mouse flight (fixed-wing only)

Move the mouse and the aircraft flies toward a **world-space reticle**; the airframe and the camera
chase it independently.

- **Reticle chasing**: nose turns proportionally to angular error (`yawErr / 25°`, `pitchErr / 15°`,
  saturating), so small corrections are gentle and large ones turn hard. No integral term, so no
  overshoot.
- **Keyboard is additive**: A/D and W/S still run through the slow `pressingInterpolated` channel
  and can override the mouse trim. The combined rate is clamped to
  `±2.6 × 2 × authority` yaw and `±3.0 × 2 × authority` pitch, where `authority = max(1, keySens, mouseSens)`.
- **Bank coordination**: roll target follows total yaw rate, scaled by `ROLL_FACTOR`; the
  `mouseFlightAssist` option fades the bank out as the reticle approaches the nose.
- **Pitch is not clamped**: complete loops are possible (`VehicleEntity#setXRot` wraps and fixes
  `xRotO`).
- **Toggle / gating**: `mouseFlightControl` (default false), local pilot only, airborne only,
  `supportsMouseControl()` true only for `AirplaneEntity` (all add-on fixed-wing aircraft inherit).
  `isMouseControlLive()` requires the controller to have run within two ticks, so an add-on that
  overrides `updateController()` without calling `super` falls back to vanilla camera/keyboard.
- **Free look**: hold left Alt (`free_look`) to freeze the reticle and look around.
- **Upstream's own mouse steering is replaced**: 26.2 upstream ships a simpler toggleable mouse
  steering; the two cannot coexist because both own yaw/pitch. The fork removes the
  `mouse_control` key binding and keeps `freeLook`.

### Bank angle synchronisation

`roll` is derived from control input, so only the controlling client knows it. It is sent through
`RollMessage` (c2s, registered as `roll`) and stored in `EntityDataAccessor<Float> ROLL`;
`VehicleEntity#getRoll()` returns the local field on the authoritative side and the synced value
elsewhere. Sent only when it moves more than 0.5°; the server clears it when the pilot leaves.

---

## 3. Camera takeover (26.2)

- `CameraMixin` injects at the **TAIL of `alignWithEntity`** (26.2 removed `Camera.setup`):
  - **Third person**: orientation is `MouseFlight.cameraYaw/Pitch(tickDelta)` with the horizon
    level (no roll; mirrored F5 front is handled by adding 180° / negating pitch). Position is
    `entity.getEyePosition(tickDelta)` followed by
    `move(-getMaxZoom(4 + zoom * 1.8), 1 + zoom * 0.25, 0)` where
    `zoom = vehicle.getZoom() * mouseFlightCameraDistance`. The vehicle therefore always sits on
    the line of sight, i.e. in the centre of the screen, and the nose-to-reticle angle equals the
    CCIP offset.
  - **First person**: orientation only, locked to the nose (`vehicle.getViewYRot/XRot(tickDelta)`),
    no roll. Seat/eye offset stays with `VehicleCameraTransform` (called from `GameRendererMixin`);
    `VehicleCameraTransform` skips its roll/pitch rotation block while mouse flight owns the camera.
  - Without mouse flight the upstream third-person vehicle zoom (`move(-getMaxZoom(vehicle.getZoom()), 0, 0)`)
    is preserved.
- `CameraMixin#update` TAIL still rebuilds the cull frustum with `VehicleCameraTransform`.
- `MouseHandlerMixin` cancels `MouseHandler#turnPlayer` while mouse flight is in charge.
- `ClientPlayerEntityMixin#getViewYRot` returns the nose yaw in first-person mouse flight and
  otherwise adds the vehicle yaw delta, so picking follows the view.

---

## 4. Flight HUD

- **`MouseFlightHud`**: reticle ring (64×64 texture drawn 16×16) and CCIP/nose marker (32×32 drawn
  16×16), dotted link between them in third person; first person draws the reticle only.
  Both sample the real partial tick from `client.getDeltaTracker()`, not the frame delta passed to
  the overlay. Camera basis comes from `Camera#leftVector/upVector/forwardVector`.
  **26.2 note:** `GuiGraphicsExtractor.blit` 10-arg overload uses `width/height` for both destination
  and source region; scaled icons must use the 12-arg overload
  `blit(pipeline, id, x, y, u, v, destW, destH, srcW, srcH, texW, texH)`.
- **`WtFlightHud`** (`showWtFlightHud`, default false): top-left `THR / SPD / ALT / RALT` block using
  the bundled JetBrains Mono NL font (`font/wt_hud.json` + `wt_hud.ttf`, OFL 1.1) with a
  `minecraft:default` fallback. Values refresh at 24 Hz; ALT/RALT are exponentially smoothed.
  Past 100% throttle the THR number turns red and a `WEP` tag is drawn after it.
- Both are rendered from `OverlayRenderer#renderOverlay` (Fabric via `GuiMixin`, NeoForge via
  `NeoForgeOverlayRenderer`), alongside upstream's electronic HUD / mechanical dials.

---

## 5. Afterburner and throttle

- Throttle step is **0.025** (0→100% in about 2 s); ceiling is **110%** while the afterburner (WEP)
  is available.
- Timer model (client only): above 100% drains real time regardless of exact value; at zero the
  throttle is forced to 100% and the cooldown starts; during cooldown the ceiling is 100%; when it
  ends the remaining time resets to `wepDurationSeconds`.
- 26.2 tapers thrust to zero near `engineSpeed × 500`; the cap is multiplied by
  `max(1, getEnginePower())` so WEP gives a real top-speed benefit.
- Ground taxi assist: upstream *replaced* thrust whenever throttle < 100% and on ground, scaled by
  `(1 - enginePower)`. The fork keeps engine thrust and only ever adds the assist with `Math.max`,
  clamped at zero, so lowering the throttle after WEP still accelerates for take-off and
  `enginePower > 1` cannot make the term negative.
- Dismounting or destruction clears both WEP timers.

---

## 6. Configuration

| Key | Default | Meaning |
|---|---|---|
| `mouseFlightControl` | false | master switch for mouse flight |
| `mouseFlightSensitivity` | 0.5 (0.1–4.0) | mouse delta multiplier |
| `mouseFlightInvertPitch` | false | invert mouse pitch |
| `mouseFlightAssist` | true | auto-level as reticle reaches the nose |
| `mouseFlightCameraDistance` | 0.6 (0.3–3.0) | third-person distance multiplier |
| `mouseFlightCameraSmoothing` | 4.0 (1–20) | camera damping lambda |
| `showWtFlightHud` | false | THR / SPD / ALT / RALT block |
| `wepDurationSeconds` | 60 (5–600) | afterburner duration |
| `wepCooldownSeconds` | 180 (0–900) | afterburner cooldown |
| `keyboardRudderSensitivity` | 1.0 (0.25–3.0) | keyboard deflection multiplier |
| `mouseRudderSensitivity` | 1.0 (0.25–3.0) | reticle controller deflection multiplier |
| `spdUnit` | `METERS_PER_SECOND` | SPD readout unit: m/s or m/tick |
| `mouseFlightShooting` | false | mouse shooting mode (available to all aircraft; see §8) |
| `betterCollision` | true | speed-based ram damage and 10% speed loss (§9) |
| `betterDamageParticles` | true | tiered layered low-health smoke/flame (§10) |
| `glideWithoutPower` | true | elytra-style glide when thrust is near zero (§11) |

Key binds: `free_look` = Left Alt, `open_config` = `]`, `toggle_shooting` = V,
`fire_slot_1` = LMB, `fire_slot_2` = RMB, `fire_slot_3` / `fire_slot_4` = **unbound by default**
(bind them in Controls for four-slot aircraft).

Config screen: Fabric via ModMenu, NeoForge via `ModContainer.registerExtensionPoint(IConfigScreenFactory.class, ...)`
from the mod constructor; `]` opens it on either loader and degrades to an overlay message when
Cloth Config is absent.

---

## 7. Behaviour differences with mouse flight off

- `mouseFlightControl` is off by default; keyboard flight matches upstream except the throttle
  step, WEP and ground-thrust changes above.
- `betterCollision`, `betterDamageParticles` and `glideWithoutPower` are independent of mouse
  flight and default to on; set them to `false` to restore upstream physics/particles.
- Keyboard input is always sampled in `tickPilot`, so add-on aircraft that bypass
  `updateController()` stay controllable.

---

## 8. Mouse shooting (all aircraft, up to 4 weapon slots)

Available on any vehicle with weapon slots (IA's own weapons and add-on vehicles); no add-on mod
dependency on 26.2. Off by default via `mouseFlightShooting`.

| Input | Action |
|---|---|
| LMB (`fire_slot_1`) | fire weapon slot ordinal 0 (first slot in GUI order) |
| RMB (`fire_slot_2`) | fire weapon slot ordinal 1 |
| `fire_slot_3` (unbound) | fire weapon slot ordinal 2 |
| `fire_slot_4` (unbound) | fire weapon slot ordinal 3 |
| V (`toggle_shooting`) | toggle mouse flight / mouse flight + shooting |

- `InventoryVehicleEntity#clientFireWeaponSlot(entity, ordinal)` sorts slot indices and fires every
  weapon of that slot operated by the player; out-of-range ordinals are ignored, so fewer-slot
  aircraft are unaffected.
- Gating: config option on and mouse flight in charge (`MouseFlight.cameraOverridden`). Landing
  suspends shooting but **keeps the preference**; the preference is only cleared when the config
  option is off or the player leaves the vehicle. After lift-off the current state is announced
  again (`鼠标射击：开 / 关`).
- With the mode unavailable, the old single-key salvo on `use` remains.
- While shooting mode is on, `MinecraftMixin` cancels vanilla `startAttack`, `startUseItem` and
  `continueAttack`, so LMB/RMB do not also attack or use the held item.
- Binding ids are new (`toggle_shooting`, `fire_slot_1/2/3/4`) with explicit defaults for the first
  three; slot 3/4 are intentionally unbound.

---

## 9. Better collision (`betterCollision`, default true)

- `VehicleEntity#canCollideWith` returns `false` for `LivingEntity` while the option is on, so the
  aircraft plows through living entities instead of being stopped (blocks, vehicles and boats still
  collide).
- Impact speed is the distance actually travelled by `move()` (`position() - startPosition`), not
  `getDeltaMovement()`: on the server a player-driven vehicle's move comes from
  `ServerboundMoveVehiclePacket` (`MoverType.PLAYER`) and `deltaMovement` is never synced; 26.2
  still routes this through `Entity.move(MoverType, Vec3)`.
- Damage: `max(0, 12v - 3)` for `v <= 4`, `max(0, 15v - 3)` for `v > 4` (v in blocks/tick). Each
  impact costs 10% speed (`deltaMovement.scale(0.9)`), applied on the physics side (controlling
  client for player-driven aircraft, server for AI/empty); damage is server-only
  (`LivingEntity#hurt` delegates to `hurtServer` on a `ServerLevel` in 26.2).
- Hit detection: every hull shape in `getShapes()` is tested against living entities by end-of-move
  overlap (`intersects`) and an exact swept-AABB test along the travelled distance (`sweptHits`),
  excluding same-vehicle passengers, spectators and dead entities.
- Death message: `new DamageSource(damageSources().flyIntoWall().typeHolder(), this, pilot != null ? pilot : this)`
  gives "X experienced kinetic energy" while keeping the pilot as causing entity.

---

## 10. Better damage particles (`betterDamageParticles`, default true)

| Health | Emission per tick (per point) |
|---|---|
| > 0.6 | none |
| 0.4 ~ 0.6 | 5 × `SMOKE` |
| 0.2 ~ 0.4 | 6 × `SMOKE` + 1 × `LARGE_SMOKE` |
| < 0.2 | 2 × `LARGE_SMOKE` + `SMALL_FLAME` |

- Emitted every tick (no probability gate) from three points along the fuselage centreline taken
  from `getVehicleData().getBoundingBoxes()` (minimal `|x|` boxes sorted by `z`, evenly spaced;
  fallback main bounding-box centre). Each point emits the full tier, giving each point its own
  continuous trail inside the airframe (including add-on models).
- Particle velocity = current `getDeltaMovement()` + small outward/upward drift, emitted through
  `getVehicleTransform()` / `getVehicleNormalTransform()` — mirroring upstream's
  `EngineVehicle#emitSmokeParticle` instead of the stale `getSpeedVector()` and random hull points.
- Option off restores upstream's single-particle behaviour and probability gate.

---

## 11. Unpowered glide (`glideWithoutPower`, default true)

- Trigger: airborne (not ground/water/lava), option on, `getEnginePower() <= 0.05` (empty fuel or
  throttle cut after engine spool decays), airspeed ≥ stall speed 0.3 blocks/tick.
- Physics (vanilla elytra constants): gravity `g × (1 - cos²(pitch) × 0.75)` (25% at level, full in
  a dive); diving (`vy < 0`) converts descent into speed along the nose
  (`dive = vy × -0.1 × cos²(pitch)`); nose-up trades horizontal speed for altitude
  (`climb = horizontalSpeed × dir.y × 0.04`, adds `climb × 3.2` upward); horizontal velocity aligns
  toward the nose by 0.1/tick; drag `(0.99, 0.98, 0.99)`.
- Base gravity: `-super.getVehicleGravity()` (26.2 `getVehicleGravity()` returns -0.04f).
- Stall latches (`glideStalled`) once airspeed drops below 0.3 and clears only when power returns
  or the aircraft lands; there is no time limit. Implemented via `AircraftEntity#isGliding()` /
  `updateGlideVelocity()` hooks overridden by `AirplaneEntity`, so add-on fixed-wing aircraft
  inherit it automatically.

---

## 12. 26.2 API porting notes

- `ResourceLocation` → `Identifier`; `GuiGraphics` → `GuiGraphicsExtractor`; `FastColor.ARGB32` →
  `ARGB`; `Style#withFont(Identifier)` → `new FontDescription.Resource(id)`.
- `client.getTimer()` → `client.getDeltaTracker()`; `options.hideGui` → `client.gui.hud.isHidden()`;
  `player.displayClientMessage(..., true)` → `player.sendOverlayMessage(Component)`;
  `Minecraft.setScreen` → `client.gui.setScreen`.
- `level.isClientSide` → `level().isClientSide()`; `isControlledByLocalInstance()` →
  `isLocalInstanceAuthoritative()`; `getGravity()/getDefaultGravity()` → `getVehicleGravity()`.
- `Entity#hurt` is `final void` and dispatches to `hurtServer(ServerLevel, ...)`; calling
  `living.hurt(source, damage)` server-side works.
- `Camera` no longer has `setup`; camera overrides inject at `alignWithEntity` TAIL, and the cull
  frustum is rebuilt in `update` TAIL.
- `GuiGraphicsExtractor.blit`: the 10-arg overload uses one width/height for destination and source;
  scaled icons use the 12-arg overload.
- Mixins compatibility level `JAVA_25`; new client mixins `MinecraftMixin` and `MouseHandlerMixin`
  are registered in `immersive_aircraft.mixins.json`.

---

## 13. Known limitations

| Limitation | Cause |
|---|---|
| First person cannot look sideways | camera orientation is the nose; hold free look to look around |
| No CCIP in first person | nose is the screen centre, marker would duplicate the reticle |
| CCIP has no ballistic drop | pure geometric projection |
| CCIP leaves the screen at large angles | offset equals nose-to-reticle angle |
| Third-person horizon does not roll | matches War Thunder |
| Afterburner burns on the ground | time is consumed whenever THR > 100 |
| Afterburner is unreachable with a controller | controller throttle path is clamped to 100% |
| Bank angle costs one packet per tick while changing | 0.5° threshold, silent in steady flight |

---

## 14. Build and release naming

```bash
export JAVA_HOME=/path/to/jdk25
./gradlew build
```

Outputs (release names):
- `fabric/build/libs/IA-MouseFlight-v1.5.6-26.2-fabric.jar`
- `neoforge/build/libs/IA-MouseFlight-v1.5.6-26.2-neoforge.jar`

Version comes from `gradle.properties` (`upstream_version=1.7.0`, `mod_version=1.5.6`); the mod
reports `1.7.0+1.5.6` so add-on dependency ranges on `immersive_aircraft` keep accepting the
fork while the suffix identifies the build. Releases are tagged `IA-MouseFlight-v1.5.6`.

---

## 15. Version history (26.2 branch)

| Version | Notes |
|---|---|
| v1.5.4-Beta | First 26.2 release (Fabric + NeoForge port of the 1.21.1 v1.5.4-Beta feature set): mouse flight, reticle/CCIP and flight HUD, afterburner/throttle fixes, mouse shooting open to all aircraft with 4-slot keys, better collision, better damage particles, unpowered glide, bank angle sync |
| v1.5.5 | Dedicated-server fix: guard the mouse flight camera check in weapon aiming (`MouseFlight.cameraOverridden` / `RotationalManager.getCamera`) (+0.0.1) |
| v1.5.6 | Free look keeps mouse shooting active (all branches); 1.20.1 gains seat switching with Ctrl + 1-9; flight HUD gains a FUEL row with remaining burn time (flashes red below 3 minutes) (+0.0.1) |
