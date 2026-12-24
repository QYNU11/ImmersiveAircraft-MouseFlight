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
| `network/c2s/RollMessage.java` | Bank angle from the controlling client, so the server and other players see it |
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
| `keyboardRudderSensitivity` | `1.0` | 0.25–3.0 | keyboard deflection multiplier (yaw, pitch, bank) |
| `mouseRudderSensitivity` | `1.0` | 0.25–3.0 | reticle controller deflection multiplier |
| `spdUnit` | `METERS_PER_SECOND` | m/s, m/tick | airspeed unit of the HUD's SPD readout |
| `mouseFlightShooting` | `false` | — | LMB/RMB fire weapon slots 1/2 (only shown when Warfare Wings is installed) |
| `betterCollision` | `true` | — | ram living entities for speed-based damage and 10% speed loss, plowing through them |
| `betterDamageParticles` | `true` | — | tiered, layered low-health smoke and flame emitted from three fuselage points |
| `glideWithoutPower` | `true` | — | elytra-inspired glide when engine power is near zero, ending below stall speed |

Keybinds: `Free look (mouse flight)` = Left Alt, `Open config` = `]`.

---

## 7. Behaviour differences with mouse flight off

1. Throttle step 0.025 instead of 0.1.
2. On the ground, throttle below 100% now produces engine thrust (see the ground thrust fix).
3. Throttle can reach 110% and is limited by the afterburner timers.
4. `betterCollision`, `betterDamageParticles` and `glideWithoutPower` are independent of mouse
   flight and default to on, so they also change keyboard-flight physics, damage and particles
   (see sections 14–16). Set them to `false` to restore the upstream behaviour.

Everything else — keyboard control law, camera, weapon aiming, save format, network protocol —
is untouched.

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
| v6.12 | Bank angle synchronized to the server and to other players |
| v1.0.0-Beta | First tagged release (formerly `1.20.1-MouseFlight`) |
| v1.1.0-Beta | Keyboard and mouse rudder sensitivity, SPD unit selection, release naming unified |
| v1.1.3-Beta | Mouse shooting: LMB/RMB fire weapon slots 1/2, toggle key V, version reported as `<upstream>+<fork>` |
| v1.2.3-Beta | Basic mouse shooting release (unbound key defaults fixed, vanilla clicks blocked, toggle hint) |
| v1.5.4-Beta | Better collision (+0.1.0), better damage particles (+0.1.0), unpowered glide (+0.1.0), mouse shooting mode kept across landing (+0.0.1) |
| v1.5.5 | Dedicated-server fix: guard the mouse flight camera check in weapon aiming (`MouseFlight.cameraOverridden` / `RotationalManager.getCamera`) (+0.0.1) |
| v1.5.6 | Free look keeps mouse shooting active (all branches); 1.20.1 gains seat switching with Ctrl + 1-9; flight HUD gains a FUEL row with remaining burn time (flashes red below 3 minutes) (+0.0.1) |

---

## 9. Bank angle synchronisation

Upstream never synced `roll`: it is a plain field, and the input it derives from
(`pressingInterpolatedX`) is only updated on the side that controls the vehicle. Two consequences:

- **Observers always saw a level aircraft.** The bank only existed on the pilot's own client.
- **The server always used a roll of zero.** `positionRider` and `BulletWeapon#fire` go through
  `getVehicleTransform()`, which includes roll, so the server's idea of the rider position and of
  the muzzle position was off. On the biplane the seat sits at `(0, 0.375, -0.6)` and the wing root
  guns at `x = ±1.0`; at a 45 degree bank that is a 0.27 block rider offset and a 0.7 block muzzle
  offset.

Synched entity data cannot fix this on its own: it is **server authoritative**, so a client `set()`
only changes the local copy and never reaches the server. The bank therefore travels through a
dedicated C2S packet, the same way the throttle already does (`EnginePowerMessage`):

| Piece | Location |
|---|---|
| `RollMessage(vehicleId, roll)` | `network/c2s/RollMessage.java` |
| Server validation and write | `VehicleEntity#receiveRoll`, guarded by `getControllingPassenger() == player` |
| Storage | `EntityDataAccessor<Float> ROLL` |
| Read | `VehicleEntity#getRoll`: local field when this side controls the vehicle, synced value otherwise |
| Send | `AircraftEntity#tick`, only when the value moved more than 0.5 degrees |

Three details that are easy to get wrong:

1. **`lastSentRoll` starts as `NaN` on purpose**, and the send condition checks `Float.isNaN`
   explicitly. A plain `abs(bank - lastSentRoll) > 0.5f` is always false against `NaN`, so the first
   packet would never be sent and a bank that never changes would never be reported.
2. **The server clears the angle when the pilot leaves.** `RollMessage` is rejected once the player
   is no longer the controlling passenger, so an aircraft parked while rolled would otherwise keep
   that angle forever.
3. **Adding the accessor shifts the entity data indices** of everything defined after it, so client
   and server must run the same build.

Cost: one packet per tick while the bank changes (0.5 degree threshold), none in steady flight.

---

## 10. Known limitations

| Limitation | Cause |
|---|---|
| First person cannot look sideways | the camera orientation is the nose; hold the free look key to look around |
| No CCIP in first person | the nose is the screen centre there, so the marker would duplicate the reticle |
| CCIP has no ballistic drop | pure geometric projection, same as the reference project |
| CCIP leaves the screen at large angles | the offset equals the nose-to-reticle angle; it exceeds the half field of view beyond about 51 deg |
| Third-person horizon does not roll | `LookRotation` uses world up, matching War Thunder |
| Afterburner burns on the ground | time is consumed whenever THR > 100, including while taxiing |
| Afterburner state is client side only | `updateController` runs on the controlling side; the server only sees the synced throttle value |

---

## 11. Build notes

### Dependency sources

Two upstream dependency coordinates stopped working, which breaks a build with a cold cache:

| Dependency | Upstream source | Problem | Now |
|---|---|---|---|
| JEI `15.2.0.27` | `dvs1.progwml6.com` | answers 404 | `maven.blamejared.com` |
| Ad Astra `1.15.18` | Terrarium maven | intermittently answers 401 | `api.modrinth.com/maven`, pinned by version id |

Ad Astra is pinned by **version id** (`MxqFxL9C`) rather than version number because it publishes
separate fabric and forge entries that share the number `1.15.18`; the version number would resolve
to whichever entry the maven picks. `ad_astra_version` in `gradle.properties` therefore holds the
version id, not a readable version string.

Two repository URLs inherited from upstream also carried stray angle brackets
(`url "<https://maven.shedaniel.me/>"`), which prevents Gradle from resolving through them at all.
Fixed to plain URLs.

### Continuous integration

`.github/workflows/gradle.yml` builds both loaders on every push and pull request and attaches the
jars to a GitHub Release when a tag is pushed. It does **not** publish to Modrinth or CurseForge: the
workflow inherited from upstream targets Immersive Aircraft's own project pages
(Modrinth `x3HZvrj6`, CurseForge `666014`), which a fork must not write to.

`actions/checkout` uses `fetch-depth: 0` because `build.gradle` derives the version from
`git tag --points-at HEAD`; a shallow clone has no tags and would build as `-SNAPSHOT`.

### Generated `mods.toml`

`forge/build.gradle` regenerates `src/main/resources/META-INF/mods.toml` from the `forge/mods.toml`
template on every build. The task used `File.text`, i.e. the platform default charset, which turns
non-ASCII characters in the description into mojibake on machines whose default is not UTF-8. It now
reads and writes UTF-8 explicitly. The generated file is tracked by git, so it shows up as modified
after every build.

---

## 12. Release naming

Releases are named **`IA-MouseFlight-v<version>-<mc version>-<platform>`**:

| Where | Value |
|---|---|
| fork release (`gradle.properties`) | `mod_version=1.5.6` |
| jar file | `IA-MouseFlight-v1.5.6-1.20.1-fabric.jar` / `-1.20.1-forge.jar` |
| git tag | `IA-MouseFlight-v1.5.6` |
| `mods.toml` / `fabric.mod.json` version | `1.5.0+1.5.6` |

**The mod reports `<upstream>+<fork release>`**, built from `upstream_version` and `mod_version`.
The `+` is load-bearing: Forge and NeoForge use Maven versioning, where a `-` suffix is a
pre-release (`1.5.0-1.1.3 < 1.5.0`) and an add-on's `>=1.5.0` would reject it; Fabric uses semver,
which ignores build metadata (`1.5.0+1.1.3 == 1.5.0`). Measured with maven-artifact 3.8.5 / 3.9.1
and fabric-loader 0.18.1:

| reported version | Maven `[1.5.0,)` | Fabric `>=1.5.0` |
|---|---|---|
| `1.5.0-1.1.3` | yes | **no** (pre-release) |
| `1.5.0+1.1.3` | yes | yes |

The Minecraft version sits between the release version and the platform because the two branches
of this fork share one release number: without it, `v1.5.6-fabric.jar` would name two
different builds (1.20.1 and 1.21.1) identically.

Both properties live in `gradle.properties` rather than being derived from a git tag: upstream's
`git tag --points-at HEAD` meant a shallow clone (no tags) built as `-SNAPSHOT` and two checkouts
of the same commit could disagree. The tag is now only a marker on the release commit.

---

## 13. Mouse shooting

An optional mode for fixed-wing mouse flight, meant for add-on vehicles with two weapon slots
(Warfare Wings). Off by default and hidden from the config screen unless `warfare_wings` is loaded,
so a vanilla install is unaffected.

| Input | Action |
|---|---|
| LMB (`firePrimary`) | fires the **first** weapon slot (every mount in it) |
| RMB (`fireSecondary`) | fires the **second** weapon slot |
| toggle key (default **V**) | toggles between mouse flight and mouse flight + shooting |

Details worth knowing:

- **Slots are ordinals over the sorted slot indices.** A vehicle's weapon slot indices are its
  absolute inventory slot indices (the biplane's only weapon slot is index 1, the warship's are 3
  and 8), so the ordinal is applied to the sorted list — the same order the GUI lists them in.
  `clientFireWeaponSlot(entity, ordinal)` fires every weapon in that slot whose operator is the
  player, passing the position inside the mount list to `clientFire`, because the server resolves
  the weapon as `getWeapons().get(slot).get(index)`.
- **Gating.** Shooting mode is only active when the config option is on, Warfare Wings is loaded,
  and mouse flight is actually in charge (`MouseFlight.cameraOverridden`). Landing (or switching
  to the keyboard) suspends shooting while the preference is **kept**: the mode is only cleared
  when the option is off, Warfare Wings is absent or the player leaves the vehicle, and the
  action-bar hint is shown again as soon as mouse flight takes over after lift-off. When the mode
  is unavailable the old behaviour is untouched: the `use` key fires every weapon at once.
- **Binding ids are new** (`toggle_shooting`, `fire_slot_1`, `fire_slot_2`). The old `use` id and
  the fallback mappings could already be saved in `options.txt` as RMB or as
  `key.keyboard.unknown`, which overrides any new default and leaves the key looking unbound. All
  three now have explicit defaults (V, LMB, RMB) in both the custom and the fallback key system.
- **Vanilla LMB/RMB are suppressed while shooting.** A `Minecraft` mixin cancels `startAttack`,
  `startUseItem` and `continueAttack` while shooting mode is on, so the clicks only fire the
  weapon slots instead of also attacking or using the held item.
- **Toggling shows an action-bar hint** above the hotbar (`鼠标射击：开 / 关`).

---

## 14. Better collision (`betterCollision`, default `true`)

Aircraft ram living entities instead of being stopped by them. Implemented in
`VehicleEntity#move` / `canCollideWith`; applies to every IA vehicle and add-on.

- **Plow through.** `canCollideWith` returns `false` for `LivingEntity` while the option is on, so
  vanilla entity collision no longer clamps the aircraft's movement (blocks, other vehicles and
  boats still collide). The option off restores upstream behaviour exactly.
- **Impact speed** is the distance actually travelled by the move (`position() - startPosition`),
  **not** `getDeltaMovement()`: a player-driven vehicle is client-authoritative, the server gets
  its `move()` from `ServerboundMoveVehiclePacket` (`MoverType.PLAYER`) and its `deltaMovement` is
  never synced (it is always 0), and `super.move()` also zeroes the blocked axes on collision.
- **Damage:** `max(0, 12v - 3)` for `v <= 4`, `max(0, 15v - 3)` for `v > 4` (`v` in blocks/tick).
  Every impact costs a fixed 10% speed (`setDeltaMovement(v.scale(0.9))`), applied on the side
  that runs the physics: the controlling client for player-driven aircraft, the server for AI /
  empty vehicles. Damage is applied on the server only.
- **Hit detection:** every hull shape in `getShapes()` is tested against living entities both by
  end-of-move overlap (`intersects`) and by an exact swept-AABB test along the travelled distance
  (`sweptHits`), so glancing and high-speed passes cannot tunnel. Pilot and passengers are excluded
  via `isPassengerOfSameVehicle`; spectators and dead entities are filtered out.
- **Death message:** damage source is `new DamageSource(damageSources().flyIntoWall().typeHolder(),
  this, pilot != null ? pilot : this)` — the `FLY_INTO_WALL` type gives
  "X experienced kinetic energy" (`X感受到了动能`), while the pilot stays the causing entity for
  knockback and player kill credit.
- **Config:** `betterCollision` (default `true`).

---

## 15. Better damage particles (`betterDamageParticles`, default `true`)

Replaces the single low-health smoke particle with a tiered, layered scheme in
`VehicleEntity#tickDamageParticles`, modelled after upstream's engine smoke
(`EngineVehicle#emitSmokeParticle`).

| Health | Emission per tick |
|---|---|
| `> 0.6` | none |
| `0.4 ~ 0.6` | 5 × `SMOKE` per emission point |
| `0.2 ~ 0.4` | 6 × `SMOKE` + 1 × `LARGE_SMOKE` per emission point |
| `< 0.2` | 2 × `LARGE_SMOKE` + `SMALL_FLAME` per emission point |

- **Emission points:** three points along the fuselage centreline, taken from the vehicle's model
  bounding boxes (`getVehicleData().getBoundingBoxes()`: boxes with minimal `|x|`, sorted by `z`,
  evenly spaced). They sit inside the airframe for IA and add-on models alike; vehicles without
  extra boxes fall back to the main bounding-box centre. Each point emits the full tier every
  tick, so each point pulls its own continuous trail.
- **Continuity:** every tick (no probability gate in this mode); particle velocity is the
  aircraft's current `getDeltaMovement()` plus a small outward/upward drift, emitted from points
  transformed by `getVehicleTransform()` / `getVehicleNormalTransform()`. This mirrors engine
  smoke and avoids the stale 10-tick `getSpeedVector()` and scattered random hull points.
- **Option off** restores the upstream single-particle behaviour including the
  `random.nextFloat() > health` probability gate.

---

## 16. Unpowered glide (`glideWithoutPower`, default `true`)

When engine thrust is near zero, fixed-wing aircraft glide like an elytra instead of losing speed
immediately. `AircraftEntity#updateVelocity` gains `isGliding()` / `updateGlideVelocity(Vec3)`
hooks; `AirplaneEntity` implements them, so Warfare Wings aircraft inherit it automatically.

- **Trigger:** airborne (not ground/water/lava), option on, `getEnginePower() <= 0.05` (covers
  both empty fuel and a cut throttle after the engine spool decays), and airspeed at or above the
  stall speed `0.3` blocks/tick. `glideStalled` latches once airspeed drops below stall and is
  cleared only when power returns or the aircraft lands.
- **Physics (vanilla elytra constants from `LivingEntity.travel` fall-flying branch):**
  - gravity `g × (1 - cos²(pitch) × 0.75)` — 25% gravity in level flight, full gravity in a dive;
  - diving (`vy < 0`): `dive = vy × -0.1 × cos²(pitch)` added along the horizontal nose direction
    and to `vy`, trading altitude for speed;
  - nose up: `climb = horizontalSpeed × dir.y × 0.04` adds `(-dir.x × climb / h, climb × 3.2, ...)`;
  - horizontal velocity aligns toward the nose by `0.1` per tick; drag `(0.99, 0.98, 0.99)`.
  - base gravity is `-super.getGravity()` in 1.20.1 and `super.getDefaultGravity()` in 1.21.1
    (bypassing the lift-scaled override), so Ad Astra gravity scaling still applies.
- **Result:** a level glide settles near 0.83 blocks/tick sinking about 0.08 blocks/tick (roughly
  10:1), nose-up bleeds speed into a stall, diving accelerates; the glide ends at stall speed and
  normal physics resumes.
- **Config:** `glideWithoutPower` (default `true`).
