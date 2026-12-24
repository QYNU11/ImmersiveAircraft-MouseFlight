# Change Log — Mouse Flight Fork (1.21.1)

Base: **Immersive Aircraft 1.21.1** by Luke100000 (GPL-3.0-only).
This document records every difference from upstream, why it exists, and where it lives.

The 1.20.1 branch of this fork has its own, much longer write-up
(`docs/鼠标飞行_改动说明.md` there) covering the tuning history. This file only covers what is
specific to 1.21.1 and NeoForge.

---

## 1. Summary of changed files

### Added

| File | Purpose |
|---|---|
| `client/MouseFlight.java` | Reticle state, camera state, mode checks (replaces upstream's own mouse steering) |
| `client/hud/MouseFlightHud.java` | Reticle / CCIP projection and drawing |
| `client/hud/WtFlightHud.java` | War Thunder style flight HUD |
| `mixin/client/MouseHandlerMixin.java` | Cancels `MouseHandler#turnPlayer` while mouse flight is active |
| `network/c2s/RollMessage.java` | Bank angle from the controlling client |
| `assets/immersive_aircraft/font/wt_hud.*` | HUD font (SIL OFL, see `docs/附属武器开发说明.md` for credits) |
| `assets/immersive_aircraft/textures/gui/ccip.png` | CCIP marker (MouseFlightUnity, MIT) |
| `assets/immersive_aircraft/textures/gui/mouse_crosshair.png` | Reticle ring |

### Modified

| File | Change |
|---|---|
| `entity/AircraftEntity.java` | Reticle control law, bank coordination, bank angle reporting |
| `entity/AirplaneEntity.java` | Throttle step, afterburner state machine, ground thrust fix, top speed scaling |
| `entity/VehicleEntity.java` | `supportsMouseControl()`, `isMouseControlLive()`, `ROLL` accessor, `getRoll()` |
| `entity/weapon/RotationalManager.java` | Weapons aim along the camera while mouse flight is active |
| `mixin/client/CameraMixin.java` | Third-person framing and orientation takeover |
| `mixin/client/ClientPlayerEntityMixin.java` | `getViewYRot` follows the nose in first person |
| `mixin/client/GuiMixin.java` | Upstream's crosshair relocation removed (it belonged to the replaced mode) |
| `config/Config.java` | Nine options (see section 6) |
| `client/KeyBindings.java` | `openConfig` added, upstream's `mouseControl` removed |
| `ClientMain.java` | Drives `MouseFlight#tick`, opens the config screen |
| `client/OverlayRenderer.java` | Draws both HUDs |
| `immersive_aircraft.mixins.json` | Registers `MouseHandlerMixin` |
| `lang/en_us.json`, `lang/zh_cn.json` | Option names, `open_config`, removed steering strings |
| `fabric/build.gradle` | Forces the legacy mixin annotation processor (see section 8) |
| `neoforge/.../ClientNeoForge.java` | Registers the NeoForge config screen |
| `build.gradle` | Uses the git tag as the version verbatim |
| `fabric.mod.json`, `neoforge.mods.toml` | Fork name and description |

---

## 2. Mouse flight

The mouse rotates a **world-space reticle**; the airframe and the camera each chase it independently.
The airframe turns proportionally to the angular error, so small corrections are gentle and large
ones saturate. Keyboard A/D and W/S are **added** rather than mutually exclusive, and the bank angle
is coordinated with the total yaw rate.

**This replaces upstream's own mouse steering.** 1.21.1 ships a simpler feature (`MouseFlight`,
toggled with the grave key) that converts the mouse delta into a steering input and draws a nose
cursor. It was not in use, and the two cannot coexist: both want to own the yaw/pitch input. The
fork keeps upstream's `freeLook` key binding (left alt) and removes `mouseControl`.

First person is locked to the nose, with no roll applied: applying it there would rotate the nose
direction itself away from the airframe. The camera position and the seat offset stay vanilla.

Third person keeps the horizon level and steps back from the vehicle along the line of sight, so the
vehicle always sits on that line, i.e. in the centre of the screen. The CCIP offset is then exactly
the nose-to-reticle angle.

---

## 3. Camera takeover

`CameraMixin` writes the orientation and the position in a single `@Inject` at the **tail** of
`Camera#setup`, rather than redirecting `setRotation`.

NeoForge patches an extra `setRotation(yaw, pitch, roll)` overload and its third-person branches
call that one; vanilla Fabric only has the two-argument version. A redirect on the two-argument
version alone silently misses every third-person frame on NeoForge, and adding a redirect for the
three-argument version breaks Fabric, where the method does not exist. Writing both the orientation
and the position at the tail sidesteps the difference entirely — the orientation has to be set
*before* `move()` anyway, since `move()` walks along the camera forward axis.

Mirrored third person (F5 front) is handled by reapplying vanilla's own transform
(`yaw + 180`, `-pitch`) before recomputing the position.

---

## 4. Flight HUD

Top-left block with THR / SPD / ALT / RALT. Past 100% the throttle reading turns red and a `WEP`
tag is drawn to its right, so the number itself never shifts.

**Both HUDs sample the partial tick themselves.** The overlay is wired with
`DeltaTracker#getGameTimeDeltaTicks()`, which is the frame delta in ticks (about 1.0), not the 0..1
partial tick; using it directly makes the markers advance a whole tick per frame, i.e. 20 Hz stepping.

The HUD projection reads the camera basis from `Camera#getLookVector` / `getUpVector` /
`getLeftVector`. 1.21.1 flipped the internal basis (`FORWARDS` is now `(0,0,-1)`, `LEFT` is
`(-1,0,0)`, and the rotation carries a half-turn offset), so transforming `(0,0,1)` by the camera
quaternion yields the *backwards* direction and every marker is discarded as "behind the camera".

---

## 5. Afterburner

Throttle step is 0.025 (0 to 100% in about two seconds), ceiling 110%.

1.21.1 tapers the thrust to zero as the forward speed approaches `engineSpeed * 500`, so raising the
throttle alone does nothing once the aircraft is at its top speed. The ceiling is therefore scaled by
`max(1, enginePower)`, which keeps 100% identical to upstream and gives the afterburner a real
top-speed benefit.

The ground taxi assist used to *replace* the engine thrust whenever the throttle was below 100% and
the aircraft was on the ground, scaled by `(1 - enginePower)`. With the afterburner raising the
ceiling that meant any throttle below 100% produced essentially no thrust, and `enginePower` can now
exceed 1.0, which made the factor negative. The assist now only ever adds to the engine thrust,
clamped at zero.

Timers live on the client only (`updateController` runs on the controlling side); the server just
receives the resulting throttle value.

---

## 6. Configuration

| Option | Default | Meaning |
|---|---|---|
| `mouseFlightControl` | false | master switch for mouse flight |
| `mouseFlightSensitivity` | 0.5 | mouse delta multiplier |
| `mouseFlightInvertPitch` | false | invert pitch |
| `mouseFlightAssist` | true | level the wings once the reticle is on the nose |
| `mouseFlightCameraDistance` | 0.6 | third person distance multiplier |
| `mouseFlightCameraSmoothing` | 4.0 | camera damping lambda (higher is snappier) |
| `showWtFlightHud` | false | THR / SPD / ALT / RALT block |
| `wepDurationSeconds` | 60 | afterburner duration |
| `wepCooldownSeconds` | 180 | afterburner cooldown |
| `keyboardRudderSensitivity` | 1.0 | keyboard deflection multiplier, 0.25–3.0 (yaw, pitch, bank) |
| `mouseRudderSensitivity` | 1.0 | reticle controller deflection multiplier, 0.25–3.0 |
| `spdUnit` | m/s | airspeed unit of the SPD readout: m/s or m/tick |
| `mouseFlightShooting` | false | LMB/RMB fire weapon slots 1/2; only shown with Warfare Wings installed |
| `betterCollision` | true | ram living entities for speed-based damage and 10% speed loss, plowing through them |
| `betterDamageParticles` | true | tiered, layered low-health smoke and flame emitted from three fuselage points |
| `glideWithoutPower` | true | elytra-inspired glide when engine power is near zero, ending below stall speed |

NeoForge gets a config button in the mod list; Fabric uses the ModMenu entry that upstream already
ships. `]` opens the same screen on both loaders, and degrades to a chat message when Cloth Config
is absent.

---

## 7. Behaviour differences with mouse flight off

- keyboard input is always sampled in `tickPilot`, so add-on aircraft that override
  `updateController()` without calling `super` stay controllable;
- `supportsMouseControl()` defaults to false, so only fixed-wing aircraft opt in;
- the bank angle is now reported to the server, so other players see it;
- `betterCollision`, `betterDamageParticles` and `glideWithoutPower` are independent of mouse
  flight and default to on, so they also change keyboard-flight physics, damage and particles
  (see sections 12–14). Set them to `false` to restore the upstream behaviour.

---

## 8. Build notes

### Fabric needs a refmap

The project ships mixin configs but no refmap was being generated, leaving the annotation targets in
named form inside an intermediary-remapped jar. Forcing the legacy annotation processor fixes it:

```groovy
loom {
    mixin {
        useLegacyMixinAp = true
        defaultRefmapName = "immersive_aircraft.refmap.json"
    }
}
```

NeoForge does not need one: it runs on official mappings, so the annotations are already correct.

### Version comes from gradle.properties

Upstream read `git tag --points-at HEAD` and only accepted tags ending in `+<mc version>`, so this
fork's own tags silently produced `-SNAPSHOT`. Two properties now cover it:

```properties
upstream_version=1.7.0   # what add-ons compare against
mod_version=1.5.6   # fork release: artefact name, git tag, and build metadata
```

The mod reports `<upstream>+<fork release>` (here `1.7.0+1.5.6`), so add-ons with a dependency
range on `immersive_aircraft` keep accepting the fork while the suffix identifies the build. The
`+` is load-bearing: Maven treats a `-` suffix as a pre-release (`1.7.0-1.1.3 < 1.7.0`) and Fabric's
semver ignores build metadata (`1.7.0+1.1.3 == 1.7.0`); measured against maven-artifact 3.9.1 and
fabric-loader 0.18.1, `1.7.0-1.1.3` fails Fabric's `>=1.7.0` while `1.7.0+1.1.3` passes both.

### Dependency sources

Ad Astra is compile-only (`VehicleEntity#getGravity` calls `GravityApi`). The Terrarium maven
(`nexus.resourcefulbees.com`, `maven.teamresourceful.com`) intermittently answers **401**, which
breaks a cold build, so both modules pull from the Modrinth maven instead, pinned by version id:

| Module | Property | Id |
|---|---|---|
| fabric | `ad_astra_fabric` | `MxqFxL9C` (intermediary names, remapped by Loom) |
| neoforge | `ad_astra_forge` | `WUGYX9Me` (official names, used as-is) |

Two ids are required because the two jars are mapped differently: the fabric build carries
`class_1937` and can only go through Loom's remapper, while the forge build is already in official
names. Using the fabric jar on the NeoForge classpath fails with `cannot access class_1937`.

### Continuous integration

`.github/workflows/gradle.yml` inherited from upstream had three problems:

- a job named `maven` ran `./gradlew publish` against `maven.conczin.net` with
  `secrets.MAVEN_USERNAME` / `MAVEN_TOKEN`. Those belong to upstream's artefact repository, so in a
  fork they are empty and every push failed with **401 Unauthorized**;
- mc-publish targeted Modrinth `x3HZvrj6` / CurseForge `666014`, which are Immersive Aircraft's own
  project pages;
- the build job was gated on `refs/tags/`, so ordinary pushes compiled nothing at all.

It now builds both loaders on every push and pull request, uploads the jars as a workflow artefact,
and attaches them to a GitHub Release when a tag is pushed. The Modrinth / CurseForge step is
commented out at the bottom of the file, with a note to create your own project pages first.

---

## 9. Known limitations

| Limitation | Cause |
|---|---|
| First person cannot look sideways | the camera orientation is the nose; hold free look to look around |
| No CCIP in first person | the nose is the screen centre there, so the marker would duplicate the reticle |
| CCIP has no ballistic drop | pure geometric projection |
| CCIP leaves the screen at large angles | the offset equals the nose-to-reticle angle |
| Third-person horizon does not roll | matches War Thunder |
| Afterburner burns on the ground | time is consumed whenever THR > 100, including while taxiing |
| Afterburner is unreachable with a controller | the controller throttle path is clamped to 100% |
| Bank angle costs one packet per tick while changing | 0.5 degree threshold, silent in steady flight |

---

## 10. Version history

| Version | Notes |
|---|---|
| v1.0.0-Beta | First 1.21.1 / NeoForge release (formerly `1.21.1-MouseFlight`): mouse flight, reticle and CCIP, flight HUD, afterburner, bank angle sync |
| v1.1.0-Beta | Keyboard and mouse rudder sensitivity, SPD unit selection, release naming unified with the 1.20.1 branch |
| v1.1.3-Beta | Mouse shooting: LMB/RMB fire weapon slots 1/2, toggle key V, version reported as `<upstream>+<fork>` |
| v1.2.3-Beta | Basic mouse shooting release (unbound key defaults fixed, vanilla clicks blocked, toggle hint) |
| v1.5.4-Beta | Better collision (+0.1.0), better damage particles (+0.1.0), unpowered glide (+0.1.0), mouse shooting mode kept across landing (+0.0.1) |
| v1.5.5 | Dedicated-server fix: guard the mouse flight camera check in weapon aiming (`MouseFlight.cameraOverridden` / `RotationalManager.getCamera`) (+0.0.1) |
| v1.5.6 | Free look keeps mouse shooting active (all branches); 1.20.1 gains seat switching with Ctrl + 1-9; flight HUD gains a FUEL row with remaining burn time (flashes red below 3 minutes) (+0.0.1) |

Releases are named **`IA-MouseFlight-v<mod_version>-<mc version>-<platform>`**, for example
`IA-MouseFlight-v1.5.6-1.21.1-neoforge.jar`. The mod itself reports
`1.7.0+1.5.6`, so add-ons declaring a dependency range on `immersive_aircraft` keep accepting
the fork.

The Minecraft version is part of the file name because both branches of this fork share one release
number, so `v1.5.6-fabric.jar` alone would be ambiguous.

Both values come from `gradle.properties`. Upstream read `git tag --points-at HEAD`, which fell back
to `-SNAPSHOT` whenever the tag did not match its own `+<mc version>` convention — and silently, so
the jar name looked fine while the version did not.

---

## 11. Mouse shooting

Optional mode for fixed-wing mouse flight, for add-on vehicles with two weapon slots (Warfare
Wings). Off by default, and the config entry is only added to the screen when `warfare_wings` is
loaded; the runtime check in `ClientMain` repeats the mod test so a stale config file cannot turn
it on without the mod.

| Input | Action |
|---|---|
| LMB (`firePrimary`) | fires the first weapon slot (all mounts) |
| RMB (`fireSecondary`) | fires the second weapon slot |
| toggle key (default V) | toggles mouse flight / mouse flight + shooting |

`InventoryVehicleEntity#clientFireWeaponSlot(entity, ordinal)` sorts the slot indices and fires
every weapon of that slot operated by the player. The ordinal is an index into the sorted list, not
the raw slot index. Shooting mode is suspended when mouse flight is not in charge (for example
after landing) but the preference is kept; it is only cleared when the config option is off,
Warfare Wings is absent or the player leaves the vehicle, and the action-bar hint is shown again
once mouse flight takes over after lift-off. With the mode unavailable the old single-key salvo
on `use` stays in place.

Binding ids are new (`toggle_shooting`, `fire_slot_1`, `fire_slot_2`) and all three carry explicit
defaults (V, LMB, RMB): the old ids could already be saved in `options.txt` as RMB or
`key.keyboard.unknown`, which overrides a new default and leaves the key looking unbound.

While shooting mode is on, a `Minecraft` mixin cancels `startAttack`, `startUseItem` and
`continueAttack`, so LMB/RMB only fire the weapon slots and no longer attack or use the held item.
Toggling prints an action-bar hint above the hotbar (`鼠标射击：开 / 关`).

---

## 12. Better collision (`betterCollision`, default `true`)

Aircraft ram living entities instead of being stopped by them (`VehicleEntity#move` /
`canCollideWith`; applies to every IA vehicle and add-on).

- **Plow through.** `canCollideWith` returns `false` for `LivingEntity` while the option is on, so
  vanilla entity collision no longer clamps the aircraft (blocks, other vehicles and boats still
  collide). Turning the option off restores upstream behaviour.
- **Impact speed** is the distance actually travelled by the move (`position() - startPosition`),
  **not** `getDeltaMovement()`: the server receives a player-driven vehicle's `move()` from
  `ServerboundMoveVehiclePacket` (`MoverType.PLAYER`) and its `deltaMovement` is never synced;
  `super.move()` also zeroes blocked axes on collision.
- **Damage:** `max(0, 12v - 3)` for `v <= 4`, `max(0, 15v - 3)` for `v > 4` (`v` in blocks/tick).
  Every impact costs 10% speed (`setDeltaMovement(v.scale(0.9))`), applied on the physics side
  (controlling client for player-driven aircraft, server for AI/empty vehicles); damage is
  server-only.
- **Hit detection:** every hull shape in `getShapes()` is tested against living entities by
  end-of-move overlap (`intersects`) and by an exact swept-AABB test along the travelled distance
  (`sweptHits`), preventing tunnelling on glancing or high-speed passes. Pilot and passengers are
  excluded with `isPassengerOfSameVehicle`; spectators and dead entities are filtered.
- **Death message:** `new DamageSource(damageSources().flyIntoWall().typeHolder(), this,
  pilot != null ? pilot : this)` gives "X experienced kinetic energy" (`X感受到了动能`), keeping
  the pilot as causing entity for knockback and kill credit.
- **Config:** `betterCollision` (default `true`).

---

## 13. Better damage particles (`betterDamageParticles`, default `true`)

Replaces the single low-health smoke particle with a tiered, layered scheme in
`VehicleEntity#tickDamageParticles`, modelled after upstream's engine smoke
(`EngineVehicle#emitSmokeParticle`).

| Health | Emission per tick |
|---|---|
| `> 0.6` | none |
| `0.4 ~ 0.6` | 5 × `SMOKE` per emission point |
| `0.2 ~ 0.4` | 6 × `SMOKE` + 1 × `LARGE_SMOKE` per emission point |
| `< 0.2` | 2 × `LARGE_SMOKE` + `SMALL_FLAME` per emission point |

- **Emission points:** three points along the fuselage centreline taken from the vehicle's model
  bounding boxes (`getVehicleData().getBoundingBoxes()`: minimal `|x|` boxes sorted by `z`, evenly
  spaced), so they sit inside the airframe for IA and add-on models; vehicles without extra boxes
  fall back to the main bounding-box centre. Each point emits the full tier every tick, giving
  each point its own continuous trail.
- **Continuity:** emitted every tick (no probability gate in this mode) from points transformed by
  `getVehicleTransform()` / `getVehicleNormalTransform()`, with particle velocity equal to the
  aircraft's current `getDeltaMovement()` plus a small outward/upward drift — mirroring engine
  smoke instead of the stale 10-tick `getSpeedVector()` and random hull points.
- **Option off** restores the upstream single-particle behaviour including the
  `random.nextFloat() > health` probability gate.

---

## 14. Unpowered glide (`glideWithoutPower`, default `true`)

When engine thrust is near zero, fixed-wing aircraft glide like an elytra instead of losing speed
immediately. `AircraftEntity#updateVelocity` gains `isGliding()` / `updateGlideVelocity(Vec3)`
hooks implemented by `AirplaneEntity` (Warfare Wings aircraft inherit it).

- **Trigger:** airborne (not ground/water/lava), option on, `getEnginePower() <= 0.05` (empty fuel
  or a cut throttle after the engine spool decays) and airspeed at or above stall speed
  `0.3` blocks/tick. `glideStalled` latches below stall and clears only when power returns or the
  aircraft lands.
- **Physics (vanilla elytra constants from `LivingEntity.travel` fall-flying branch):**
  - gravity `g × (1 - cos²(pitch) × 0.75)` — 25% gravity in level flight, full gravity in a dive;
  - diving (`vy < 0`): `dive = vy × -0.1 × cos²(pitch)` added along the horizontal nose direction
    and to `vy`, trading altitude for speed;
  - nose up: `climb = horizontalSpeed × dir.y × 0.04` adds `(-dir.x × climb / h, climb × 3.2, ...)`;
  - horizontal velocity aligns toward the nose by `0.1` per tick; drag `(0.99, 0.98, 0.99)`;
  - base gravity is `super.getDefaultGravity()` here (and `-super.getGravity()` on 1.20.1), bypassing
    the lift-scaled override so Ad Astra gravity scaling still applies.
- **Result:** a level glide settles near 0.83 blocks/tick sinking about 0.08 blocks/tick (roughly
  10:1); nose-up bleeds speed into a stall, diving accelerates; the glide ends at stall speed and
  normal physics resumes.
- **Config:** `glideWithoutPower` (default `true`).
