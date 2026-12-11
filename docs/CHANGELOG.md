# Change Log — Mouse Flight Fork

Base: **Immersive Aircraft 1.20.1** by Luke100000 (GPL-3.0-only).
This document records every difference from upstream, why it exists, and where it lives.
The Chinese technical write-up (design notes, tuning tables, pitfalls) is in
[鼠标飞行_改动说明.md](鼠标飞行_改动说明.md).

---

## 1. Summary of changed files

### Added

| File | Purpose |
|---|---|
| `client/MouseFlight.java` | Mouse sampling, reticle state, camera state, mode checks |
| `client/hud/MouseFlightHud.java` | Reticle / CCIP projection and drawing |
| `client/hud/WtFlightHud.java` | War Thunder style flight HUD |
| `mixin/client/MouseHandlerMixin.java` | Cancels `MouseHandler#turnPlayer` while mouse flight is active |
| `textures/gui/ccip.png` | CCIP marker (MouseFlightUnity, MIT) |
| `textures/gui/mouse_crosshair.png` | Reticle marker (MouseFlightUnity, MIT) |
| `font/wt_hud.json`, `font/wt_hud.ttf`, `font/OFL.txt` | HUD font (JetBrains Mono NL, OFL 1.1) |

### Modified

| File | Change |
|---|---|
| `entity/AircraftEntity.java` | Mouse flight branch in `updateController`, reticle control law, bank coordination |
| `entity/AirplaneEntity.java` | Throttle step, afterburner state machine, ground thrust fix |
| `entity/VehicleEntity.java` | `supportsMouseControl()`, `lastMouseControlTick`, `isMouseControlLive()` |
| `config/Config.java` | Six mouse flight options, two afterburner options, one HUD option |
| `client/KeyBindings.java` | `mouse_flight_free_look` (Left Alt), `open_config` (`]`) |
| `ClientMain.java` | Per-tick mouse sampling, config screen keybind |
| `client/OverlayRenderer.java` | HUD hooks |
| `entity/weapon/RotationalManager.java` | Weapon aiming follows the mouse flight camera |
| `mixin/client/CameraMixin.java` | Orientation override, third-person framing |
| `mixin/client/GameRendererMixin.java` | Skip roll/pitch stacking in first person, keep the eye offset |
| `forge/ClientForge.java`, `forge/CommonForge.java` | Forge config screen extension point |
| `immersive_aircraft.mixins.json` | Registers `MouseHandlerMixin` |
| `lang/en_us.json`, `lang/zh_cn.json` | Option and keybind names |
| `fabric.mod.json`, `mods.toml` | Fork description |

---

## 2. Mouse flight

### Input

- The mouse delta comes from `MouseHandler#xpos/ypos`, sampled once per game tick in
  `ClientMain#tick`. In grab mode those are accumulated cursor coordinates, so only the delta is
  used; each axis is clamped to ±256 px to survive an alt-tab.
- `MouseHandlerMixin` cancels `MouseHandler#turnPlayer` while mouse flight owns the aircraft, so
  the vanilla look does not fight the reticle.
- Left Alt (`mouse_flight_free_look`) suspends the takeover: the reticle freezes and the vanilla
  camera and mouse look come back, which is how you look around the cockpit.

### Control law (`AircraftEntity#updateReticleController`)

The mouse only moves a world-space **reticle**. The nose turns proportionally to the angular
error towards it:

```
yawCmd   = clamp(errYaw   / 25 deg, -1, 1)
pitchCmd = clamp(errPitch / 15 deg, -1, 1)
yawRate   = clamp(yawCmd   * yawSpeed   * 0.50 + keyYaw   * yawSpeed,   +/- 2.6 * 2 deg/tick)
pitchRate = clamp(pitchCmd * pitchSpeed * 0.60 + keyPitch * pitchSpeed, +/- 3.0 * 2 deg/tick)
```

- Proportional control with saturation and **no integral term**, so there is no overshoot: large
  errors turn fast, small errors turn gently, aligned stops.
- **Keyboard is additive and has more authority than the mouse** (mouse 0.5/0.6, keyboard 1.0),
  matching War Thunder, where the keyboard rudder overrides the mouse trim.
- Pitch is **not clamped**: complete loops are possible. `errPitch` uses `wrapDegrees` so that
  values on opposite sides of ±180 do not produce a bogus 300 degree error.
- The bank angle is coordinated with the **total** yaw rate, so keyboard rudder rolls too.
  `mouseFlightAssist` fades the bank out as the reticle approaches the nose.

### Camera (`CameraMixin`, `MouseFlight`)

Camera state is kept in `MouseFlight` (`camYaw/camPitch` plus a previous-tick snapshot) and is
completely independent of the player entity. This is essential: `positionRider`'s
`adaptPlayerRotation` adds the vehicle yaw delta to the passenger every tick, `copyEntityData`
clamps the player yaw to ±105 deg, and `Entity#baseTick` resets `yRotO = yRot` — three writers on
the same field, which shows up as a jittering view.

- **Third person**: the camera orientation chases the reticle with exponential damping
  `k = 1 - exp(-lambda / 20)`, `lambda` configurable (default 4). The camera position is reset to
  the eye point and then `move(-getMaxZoom(4 + zoom * 1.8), 1 + zoom * 0.25, 0)`, i.e. it starts
  at the vehicle and steps back along the line of sight. The vehicle therefore always sits on the
  line of sight, i.e. in the centre of the screen.
- **First person**: the camera keeps the vanilla position and the eye offset, and only the
  orientation is replaced with the nose (`vehicle.getViewYRot/XRot`). No roll is applied, matching
  the vanilla first-person camera.
- `GameRendererMixin` still runs its eye offset compensation (`matrices.translate(offset)`).
  That block is a **translation**, not a rotation: it moves the render origin from the camera
  position into the vehicle frame. Skipping it shifts the model by roughly one eye height and the
  camera ends up inside the hull.

### Removed: the "look direction" mode

Earlier builds had a second mouse mode (`mouseFlightStickMode = false`) in which the aircraft
simply converged on the player's head direction while the vanilla camera stayed in charge. It
was never updated after the camera rework, was not documented, and defaulted to on, which meant
enabling mouse flight gave you something other than the reticle behaviour the README describes.
It has been removed together with the config key; there is now exactly one control law.

### Compatibility guards

- `supportsMouseControl()` defaults to `false`; only `AirplaneEntity` returns `true`. Rotorcraft
  and quadcopters already steer with the head and would fight a second control law.
- Keyboard input is **always sampled** in `tickPilot`, even when mouse flight does not consume it,
  so an add-on vehicle that bypasses the controller is still flyable.
- `isMouseControlLive()` (true if the controller ran within two ticks) gates both the camera
  takeover and the `turnPlayer` cancellation. An add-on aircraft that overrides
  `updateController()` without calling `super` therefore falls back to vanilla automatically.

---

## 3. Flight HUD (`WtFlightHud`)

```
THR   85
SPD  342
ALT 1204
RALT 156
```

| Row | Source |
|---|---|
| THR | `EngineVehicle#getEngineTarget()` × 100 (lever position, not actual thrust) |
| SPD | `getDeltaMovement().length() * 20 * 3.6` km/h |
| ALT | `getY(partialTick)` |
| RALT | `getY - level.getHeight(MOTION_BLOCKING_NO_LEAVES, x, z)`, clamped at 0 |

- Values refresh at **24 Hz**; the strings, widths and components are cached between refreshes.
  Drawing still happens every frame because Minecraft clears the GUI each frame, but nothing is
  recomputed.
- ALT and RALT are smoothed against real elapsed time (`k = 1 - exp(-8 * dt)`) so the reading does
  not flicker as the hull breathes in level flight or crosses a block boundary. The smoothing
  state resets when the aircraft changes.
- Above 100% the throttle reading turns red and carries a `WEP` suffix (`110 WEP`).
- No text shadow: the font strokes are thin and a shadow smears them.

---

## 4. Afterburner (`AirplaneEntity`)

State, client side only:

```java
private float wepRemainingSeconds = -1.0f;   // -1 = not initialised yet
private float wepCooldownSeconds;
```

| State | Entry condition | Throttle ceiling | Timer |
|---|---|---|---|
| Ready | `cooldown <= 0` and `remaining != 0` | 110% | idle |
| Burning | ready and `THR > 100` | 110% | `remaining -= dt` |
| Exhausted | `remaining` hits 0 | forced to 100% | `cooldown = wepCooldownSeconds` |
| Cooling | `cooldown > 0` | **100%** | `cooldown -= dt` |
| Restored | `cooldown` hits 0 | 110% | `remaining = wepDurationSeconds` |

- Time is consumed **only while THR > 100**, and the drain rate is independent of the value
  (101% and 110% drain identically). Dropping below 100% does not refund anything, so repeated
  short bursts accumulate.
- The throttle reaches 110% at the normal step rate; there is no separate "spool up" phase.
  `wepDurationSeconds` limits how long it can be held, not how fast it climbs.
- Dismounting or the aircraft being destroyed resets both timers (`AirplaneEntity#tick`), so
  swapping aircraft cannot refresh the afterburner.
- Thrust is `enginePower^2 * engineSpeed`, so 1.1 gives about 21% more thrust.

---

## 5. Throttle

- `ENGINE_STEP` is 0.025 per tick (upstream 0.1): 0→100% takes about 2 s instead of 0.5 s, and
  the lever can rest on any value. This is a **global** change, independent of the mouse flight
  switch.
- **Ground thrust fix.** Upstream replaced the engine thrust with a taxi-push term whenever the
  aircraft was on the ground and the throttle was below 100%:

  ```java
  if (onGround() && getEngineTarget() < 1.0) {
      thrust = pushSpeed / (1 + speed * 5) * pitchInput * (1 - enginePower);
  }
  ```

  With the afterburner raising the ceiling this broke take-off: after pushing the throttle above
  100% and then lowering it below 100%, `(1 - enginePower)` is at or below zero, so the aircraft
  produced no forward thrust at all and could not accelerate. The assist is now combined with
  `Math.max` and clamped, so the engine thrust is never thrown away and the term can never go
  negative.

---

## 6. Configuration

| Key | Default | Range | Meaning |
|---|---|---|---|
| `mouseFlightControl` | `false` | — | master switch |
| `mouseFlightSensitivity` | `0.5` | 0.1–4.0 | reticle sensitivity |
| `mouseFlightInvertPitch` | `false` | — | invert pitch |
| `mouseFlightAssist` | `true` | — | auto-level as the reticle reaches the nose |
| `mouseFlightCameraDistance` | `0.6` | 0.3–3.0 | third-person distance multiplier |
| `mouseFlightCameraSmoothing` | `4.0` | 1–20 | damping lambda for the camera |
| `showWtFlightHud` | `false` | — | flight HUD |
| `wepDurationSeconds` | `60` | 5–600 | afterburner duration |
| `wepCooldownSeconds` | `180` | 0–900 | afterburner cooldown |

Keybinds: `Free look (mouse flight)` = Left Alt, `Open config` = `]`.

---

## 7. Behaviour differences with mouse flight off

1. Throttle step 0.025 instead of 0.1.
2. On the ground, throttle below 100% now produces engine thrust (see the ground thrust fix).
3. Throttle can reach 110% and is limited by the afterburner timers.

Everything else — keyboard control law, camera, weapon aiming, physics, save format, network
protocol — is untouched.

---

## 8. Version history

| Version | Change |
|---|---|
| v1 | Mouse-as-stick prototype: accumulated mouse delta written into `movementX/Z` |
| v2 | Reticle chasing (proportional control) replacing direct rate control; camera decoupled from the player entity |
| v3 | Camera model rebuilt on MouseFlightUnity: camera chases the reticle, position measured from the vehicle |
| v4 | Reticle cone limits and body pitch limit (later removed), CCIP and reticle HUD |
| v5 | `move` sign fixed, first-person camera handed back to upstream, eye offset kept |
| v5.5 | First person: only the orientation is replaced, the eye offset compensation stays |
| v6 | Flight HUD (THR / SPD / ALT / RALT), afterburner, configurable timers |
| v6.1 | HUD value smoothing, throttle reading from `getEngineTarget()` |
| v6.2 | HUD position 15 px from the top-left, row height 12 |
| v6.3 | HUD values throttled to 24 Hz, components cached |
| v6.4 | Time-based smoothing for ALT / RALT |
| v6.5 | HUD text shadow removed; pitch limit removed (complete loops) |
| v6.6 | Throttle step 0.1 → 0.05 → 0.025 |
| v6.7 | Afterburner added (110% ceiling) |
| v6.8 | Afterburner duration and cooldown made configurable |
| v6.9 | Afterburner timing reworked into a "remaining time" model, spool-up removed |
| v6.10 | Ground thrust fix so a throttle below 100% still accelerates for take-off |
| v6.11 | Look-direction mode and `mouseFlightStickMode` removed; comments translated; dedicated-server null guard; first-person weapon aiming fixed; ground thrust fix; source normalised to LF |

---

## 9. Known limitations

| Limitation | Cause |
|---|---|
| No roll synchronisation | `roll` has no `EntityDataAccessor` upstream, so observers see a level aircraft |
| First person cannot look sideways | the camera orientation is the nose; hold the free look key to look around |
| No CCIP in first person | the nose is the screen centre there, so the marker would duplicate the reticle |
| CCIP has no ballistic drop | pure geometric projection, same as the reference project |
| CCIP leaves the screen at large angles | the offset equals the nose-to-reticle angle; it exceeds the half field of view beyond about 51 deg |
| Third-person horizon does not roll | `LookRotation` uses world up, matching War Thunder |
| Afterburner burns on the ground | time is consumed whenever THR > 100, including while taxiing |
| Afterburner state is client side only | `updateController` runs on the controlling side; the server only sees the synced throttle value |
