# Immersive Aircraft — Mouse Flight Fork

> An **unofficial fork** of [Immersive Aircraft](https://github.com/Luke100000/ImmersiveAircraft)
> by Luke100000. Not affiliated with Gaijin Entertainment — "War Thunder style" is a
> descriptive term, not a claim of endorsement.
> Coded with AI.

Adds **War Thunder style mouse flight**, a **flight HUD** and an **afterburner (WEP)** to the
fixed-wing aircraft in Immersive Aircraft.
**Everything is optional and off by default** — with mouse flight disabled the behaviour is
almost identical to upstream (the throttle is the one exception).

中文: [README_zh_CN.md](README_zh_CN.md)。

---

## Requirements

| | |
|:--|---|
| Minecraft | 1.20.1 |
| Loader | Fabric Loader or Forge 47.x |
| Cloth Config API | optional — enables the in-game config screen |
| ModMenu | optional, Fabric only — same purpose |

## What this fork adds

### 1. Mouse flight (fixed-wing only)

The reticle is a world-space point rotated by the mouse. **The aircraft and the camera each
chase it independently** — the aircraft through a first-order proportional controller, the
camera through exponential damping. The camera is positioned *from the vehicle* along the line
of sight, so the aircraft always sits in the centre of the screen while the nose lags slightly
behind the reticle.

- **Third person**: the camera chases the reticle, the horizon stays level (no roll applied).

  ![TPP0](images/TPP0.jpg)


- **First person**: the camera is locked to the nose, close to the War Thunder cockpit view.

- ![FPP0](images/FPP.jpg)

- Keyboard A/D/W/S is **additive** to the mouse, and its authority is deliberately **larger** —
  the keyboard can override the mouse trim.
  
- **Complete loops are possible**: the reticle pitch is not clamped (may cause dizziness).

### 2. War Thunder style flight HUD

Top-left corner (fixed position), 24 Hz value refresh, JetBrains Mono.

Shows THR (throttle), SPD (indicated airspeed), ALT (altitude / Y coordinate) and RALT (radar
altitude / height above the ground below).

![HUD](images/HUD.jpg)

### 3. Afterburner (WEP)

The throttle can briefly exceed 100% up to 110%, limited by the **remaining afterburner time**.
**Time is only consumed while THR > 100, independent of the exact value**; releasing the
throttle does not refund it, matching War Thunder. When the time runs out the throttle snaps
back to 100% and a cooldown starts, during which the throttle is capped at 100%. Dismounting or
destroying the aircraft resets both timers.

Duration and cooldown are configurable (`wepDurationSeconds`, `wepCooldownSeconds`). Defaults
are 1 minute of afterburner and 3 minutes of cooldown; the afterburner is worth up to about
20% more engine power.

### 4. Config screen on Forge

Upstream only ships a Fabric `ModMenuApi`. This fork registers a `ConfigScreenHandler` extension
point during mod construction, so Forge's mod list also gets a Config button. On both loaders a
keybind (`]`) opens the config screen as well. The screen itself is Cloth Config; without it the
keybind just prints a hint pointing at `config/immersive_aircraft.json`.

### 5. Finer throttle

Throttle step is 0.025/tick (upstream 0.1) — 0→100% takes about 2 s instead of 0.5 s, and the
throttle can rest on any value.

**Note**: the fine throttle is always active, regardless of the mouse flight switch. It is the
only default behaviour that differs from upstream with mouse flight off.

### **6. Mouse shooting (all aircraft, up to 4 weapon slots)**

`mouseFlightShooting` (default false) enables LMB/RMB for weapon slots 1/2 and two optional keys
(`fire_slot_3`/`fire_slot_4`, unbound by default) for slots 3/4. Toggle with V (default). The
preference is kept across landing and re-announced after lift-off.

### **7. Better collision (default true)**

Aircraft plow through living entities and deal speed-based ram damage (`12v-3` up to 4 blocks/tick,
`15v-3` above) with a 10% speed loss per impact, using a swept hit test and a "kinetic energy"
death message.

### **8. Better damage particles (default true)**

Tiered layered smoke/flame emitted every tick from three points along the fuselage, modelled after
upstream engine smoke.

### **9. Unpowered glide (default true)**

When thrust is near zero, fixed-wing aircraft glide like an elytra (lift cancels most gravity in
level flight, diving trades altitude for speed) until airspeed drops below stall speed.



---

## Relationship to upstream

This is a **derivative work** of Immersive Aircraft (GPL-3.0-only). Concretely:

- **`modid` is unchanged** (`immersive_aircraft`), so **add-on aircraft mods keep working**, but
  this fork **cannot be installed alongside upstream** — it replaces it.
- All changes are **additive**. The upstream keyboard control path is untouched; mouse flight is
  a separate branch that only activates for `AirplaneEntity` subclasses, only while airborne, and
  only when enabled in config.
- Add-on vehicles that extend `VehicleEntity` / `AircraftEntity` directly are **unaffected**
  (`supportsMouseControl()` defaults to `false`).
- Vehicles that extend `AirplaneEntity` but override `updateController()` without calling `super`
  are detected (`isMouseControlLive()`), and the camera and keyboard fall back to vanilla.

A full technical write-up of every change (in Chinese) is in
[docs/鼠标飞行_改动说明.md](docs/鼠标飞行_改动说明.md); an English change log is in
[docs/CHANGELOG.md](docs/CHANGELOG.md).

## Design references

No code was copied from either project; they informed the architecture.

- **Superb Warfare (卓越前线)** — a server-authoritative vehicle mod that expresses body attitude
  with quaternions. Studied for how it separates the authoritative attitude from the camera, and
  for its bone-attached cockpit camera approach.
- **[MouseFlightUnity](https://github.com/brihernandez/MouseFlight)** (MIT, © 2018 Brian
  Hernandez) — the War Thunder style camera rig comes from here: a `MouseAim` transform rotated
  directly by the mouse, a `CamRig` that damped-looks-at it, and the aircraft flying toward the
  same aim point. The two crosshair textures also come from this project.

## Third-party assets

| Asset | Origin | License |
|---|---|---|
| `textures/gui/ccip.png` | MouseFlightUnity (`Assets/MouseFlight/Demo/UI/Crosshair.png`) | MIT, © 2018 Brian Hernandez |
| `textures/gui/mouse_crosshair.png` | MouseFlightUnity (`MouseCrosshair.png`) | MIT, © 2018 Brian Hernandez |
| `font/wt_hud.ttf` | JetBrains Mono NL Regular | SIL OFL 1.1, © 2020 The JetBrains Mono Project Authors |

License texts: `LICENSE` (GPL-3.0), `assets/immersive_aircraft/font/OFL.txt` (OFL).

## Building

```bash
export JAVA_HOME=/path/to/jdk17
./gradlew build
```

Outputs:

- `fabric/build/libs/immersive_aircraft-1.20.1-MouseFlight.jar`
- `forge/build/libs/immersive_aircraft-1.20.1-MouseFlight.jar`

## License

**GPL-3.0-only**, same as upstream. Any redistribution must include the corresponding source
code. See [LICENSE](LICENSE).
