# Immersive Aircraft — Mouse Flight Fork (26.2)

An unofficial fork of **Immersive Aircraft** by Luke100000 that adds War Thunder style mouse flight
to fixed-wing aircraft, a flight HUD, an afterburner (WEP), speed-based ramming, tiered damage
particles and unpowered gliding.

Everything is **opt-in and off by default**. With mouse flight disabled the aircraft fly as they do
upstream (apart from the three extra features marked as independent below).

---

## Requirements

| | |
|---|---|
| Minecraft | 26.2 |
| Java | 25 |
| Fabric | Loader 0.19.5+, Fabric API 0.160.0+26.2 |
| NeoForge | 26.2.0.88 |
| Cloth Config | 26.2.155 (optional, only for the in-game config screen) |

---

## What this fork adds

### 1. Mouse flight (fixed-wing only)

Move the mouse and the aircraft flies toward a world-space reticle; the airframe and the camera
each chase it independently. Keyboard A/D and W/S are added on top and can override the mouse.
Third person keeps the horizon level, keeps the aircraft centred and draws a CCIP marker for the
nose direction; first person locks the camera to the nose (hold left Alt to look around).
Enable with `mouseFlightControl`.

### 2. War Thunder style flight HUD

Top-left `THR / SPD / ALT / RALT` block with the bundled JetBrains Mono font. Enable with
`showWtFlightHud`.

### 3. Afterburner (WEP) and finer throttle

Throttle goes to 110% with a configurable duration and cooldown; above 100% a `WEP` tag appears.
Keyboard throttle step is 0.025 instead of 0.1.

### 4. Mouse shooting (all aircraft, up to 4 weapon slots)

`mouseFlightShooting` (default false) enables LMB/RMB for weapon slots 1/2 and two optional keys
(`fire_slot_3`/`fire_slot_4`, unbound by default) for slots 3/4. Toggle with V (default). The
preference is kept across landing and re-announced after lift-off.

### 5. Better collision (`betterCollision`, default true)

Aircraft plow through living entities and deal speed-based ram damage (`12v-3` up to 4 blocks/tick,
`15v-3` above) with a 10% speed loss per impact, using a swept hit test and a "kinetic energy"
death message.

### 6. Better damage particles (`betterDamageParticles`, default true)

Tiered layered smoke/flame emitted every tick from three points along the fuselage, modelled after
upstream engine smoke.

### 7. Unpowered glide (`glideWithoutPower`, default true)

When thrust is near zero, fixed-wing aircraft glide like an elytra (lift cancels most gravity in
level flight, diving trades altitude for speed) until airspeed drops below stall speed.

### 8. Config screen on NeoForge

Fabric uses ModMenu; NeoForge registers the config screen from the mod constructor. `]` opens the
config screen on either loader.

---

## Relationship to upstream

- `modid` is unchanged (`immersive_aircraft`), so add-on aircraft mods keep working, but this fork
  cannot be installed alongside upstream — it replaces it.
- Upstream's own mouse steering is replaced (the `mouse_control` key binding is removed).
- Add-on fixed-wing aircraft extending `AirplaneEntity` inherit mouse flight and gliding.

An English change log is in [docs/CHANGELOG.md](docs/CHANGELOG.md).

## Third-party assets

| Asset | Origin | License |
|---|---|---|
| `textures/gui/ccip.png` | MouseFlightUnity (`Assets/MouseFlight/Demo/UI/Crosshair.png`) | MIT, © 2018 Brian Hernandez |
| `textures/gui/mouse_crosshair.png` | MouseFlightUnity (`MouseCrosshair.png`) | MIT, © 2018 Brian Hernandez |
| `font/wt_hud.ttf` | JetBrains Mono NL Regular | SIL OFL 1.1, © 2020 The JetBrains Mono Project Authors |

## Building

```bash
export JAVA_HOME=/path/to/jdk25
./gradlew build
```

Outputs:
- `fabric/build/libs/IA-MouseFlight-v1.5.4-Beta-26.2-fabric.jar`
- `neoforge/build/libs/IA-MouseFlight-v1.5.4-Beta-26.2-neoforge.jar`

## License

GPL-3.0-only, same as upstream. See `LICENSE`.
