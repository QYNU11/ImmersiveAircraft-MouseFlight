package immersive_aircraft.config;

import immersive_aircraft.Main;
import immersive_aircraft.config.configEntries.BooleanConfigEntry;
import immersive_aircraft.config.configEntries.EnumConfigEntry;
import immersive_aircraft.config.configEntries.FloatConfigEntry;
import immersive_aircraft.config.configEntries.IntegerConfigEntry;

import java.util.Map;

public final class Config extends JsonConfig {
    private static final Config INSTANCE = loadOrCreate(new Config(Main.MOD_ID), Config.class);

    public Config() {
        super("default");
    }

    public Config(String name) {
        super(name);
    }

    public static Config getInstance() {
        return INSTANCE;
    }


    // Crash configs
    @BooleanConfigEntry(true)
    public boolean enableDropsForNonPlayer = true;

    @BooleanConfigEntry(true)
    public boolean enableCrashExplosion;

    @BooleanConfigEntry(false)
    public boolean enableCrashBlockDestruction = false;

    @BooleanConfigEntry(false)
    public boolean enableCrashFire = false;

    @FloatConfigEntry(2.0F)
    public float crashExplosionRadius;

    @FloatConfigEntry(2.0f)
    public float crashDamage;

    @BooleanConfigEntry(true)
    public boolean preventKillThroughCrash;

    @IntegerConfigEntry(0)
    public int healthBarRow;

    @IntegerConfigEntry(30)
    public int damagePerHealthPoint;

    @BooleanConfigEntry(true)
    public boolean separateCamera = true;

    @BooleanConfigEntry(true)
    public boolean useThirdPersonByDefault = true;

    @BooleanConfigEntry(true)
    public boolean enableTrails = true;

    @FloatConfigEntry(192.0f)
    public float renderDistance;

    @FloatConfigEntry(1.0f)
    public float fuelConsumption;

    @FloatConfigEntry(1.0f)
    public float windClearWeather;

    @FloatConfigEntry(3.0f)
    public float windRainWeather;

    @FloatConfigEntry(3.0f)
    public float windThunderWeather;

    @FloatConfigEntry(0.025f)
    public float repairSpeed;

    @FloatConfigEntry(0.5f)
    public float repairExhaustion;

    @BooleanConfigEntry(true)
    public boolean collisionDamage;

    @FloatConfigEntry(40.0f)
    public float collisionDamageMultiplier;

    /**
     * "Better collision": ramming living entities deals speed-based damage
     * (12v-3 up to 4 blocks/tick, 15v-3 above) and costs 10% speed per impact.
     */
    @BooleanConfigEntry(true)
    public boolean betterCollision;

    /**
     * "Better damage particles": tiered, layered low-health smoke/flame emitted every tick
     * (none above 0.6 health; 5x SMOKE at 0.4-0.6; 6x SMOKE + 1x LARGE_SMOKE at 0.2-0.4;
     * 2x LARGE_SMOKE + SMALL_FLAME below 0.2).
     */
    @BooleanConfigEntry(true)
    public boolean betterDamageParticles;

    /**
     * "Unpowered glide": when engine thrust is near zero (fuel empty or throttle cut), fixed-wing
     * aircraft glide like an elytra (lift cancels most gravity at level flight, diving trades
     * altitude for speed) until their airspeed drops below the stall speed.
     */
    @BooleanConfigEntry(true)
    public boolean glideWithoutPower;

    @BooleanConfigEntry(false)
    public boolean burnFuelInCreative;

    @BooleanConfigEntry(true)
    public boolean acceptVanillaFuel;

    @BooleanConfigEntry(true)
    public boolean useCustomKeybindSystem;

    @BooleanConfigEntry(true)
    public boolean showHotbarEngineGauge;

    @BooleanConfigEntry(false)
    public boolean weaponsAreDestructive;

    @BooleanConfigEntry(true)
    public boolean dropAircraft;

    @BooleanConfigEntry(true)
    public boolean dropInventory;

    @BooleanConfigEntry(false)
    public boolean dropUpgrades;

    @IntegerConfigEntry(0)
    public int regenerateHealthEveryNTicks;

    @BooleanConfigEntry(false)
    public boolean requireShiftForRepair;

    @BooleanConfigEntry(true)
    public boolean defaultCanEnter;

    // -- Mouse flight (fixed wing only, local pilot, airborne) ---------------------

    /** Master switch. With it off the control path is the original keyboard one. */
    @BooleanConfigEntry(false)
    public boolean mouseFlightControl;

    /** Reticle sensitivity multiplier (applied to the raw pixel delta). */
    @FloatConfigEntry(value = 0.5f, min = 0.1f, max = 4.0f)
    public float mouseFlightSensitivity;

    @BooleanConfigEntry(false)
    public boolean mouseFlightInvertPitch;

    /** Auto-level assist: wings level out once the reticle sits on the nose. */
    @BooleanConfigEntry(true)
    public boolean mouseFlightAssist;

    /**
     * Third-person camera distance multiplier. The base layout is taken from
     * MouseFlightUnity's {@code Main Camera} local position {@code (0, 9, -30)}.
     */
    @FloatConfigEntry(value = 0.6f, min = 0.3f, max = 3.0f)
    public float mouseFlightCameraDistance;

    /**
     * Damping coefficient lambda for the camera chasing the reticle, corresponding to
     * MouseFlightUnity's {@code camSmoothSpeed = 5} (time constant 0.2 s).
     * Higher is snappier, lower is softer.
     */
    @FloatConfigEntry(value = 4.0f, min = 1.0f, max = 20.0f)
    public float mouseFlightCameraSmoothing;

    /** War Thunder style flight HUD in the top-left corner (THR / SPD / ALT / RALT). */
    @BooleanConfigEntry(false)
    public boolean showWtFlightHud;

    /** Afterburner (WEP) duration in seconds: the throttle may stay above 100% for this long. */
    @FloatConfigEntry(value = 60.0f, min = 5.0f, max = 600.0f)
    public float wepDurationSeconds;

    /** Afterburner cooldown in seconds: the throttle ceiling is forced back to 100% until it ends. */
    @FloatConfigEntry(value = 180.0f, min = 0.0f, max = 900.0f)
    public float wepCooldownSeconds;

    /**
     * Keyboard control deflection multiplier: scales every turn rate the keyboard produces
     * (yaw, pitch and the bank that follows the rudder). 1.0 is the upstream feel; raise it to
     * make the aircraft respond harder to the same key press, lower it for fine trimming.
     */
    @FloatConfigEntry(value = 1.0f, min = 0.25f, max = 3.0f)
    public float keyboardRudderSensitivity;

    /**
     * Mouse control deflection multiplier: scales the reticle controller's turn rates, i.e. how
     * hard the aircraft turns while chasing the reticle. Independent of
     * {@link #mouseFlightSensitivity}, which only moves the reticle further per pixel.
     */
    @FloatConfigEntry(value = 1.0f, min = 0.25f, max = 3.0f)
    public float mouseRudderSensitivity;

    /**
     * Mouse shooting: LMB fires the first weapon slot, RMB the second, and the fire key toggles
     * between mouse flight and mouse flight + shooting. Only useful with Warfare Wings installed;
     * the option is hidden from the config screen when that mod is absent.
     */
    @BooleanConfigEntry(false)
    public boolean mouseFlightShooting;

    /** Airspeed unit used by the flight HUD's SPD readout. */
    @EnumConfigEntry(SpdUnit.class)
    public SpdUnit spdUnit = SpdUnit.METERS_PER_SECOND;

    public Map<String, Boolean> canEnter = Map.of(
            "minecraft:player", false,
            "#immersive_aircraft:water_animals", false
    );

    // The entity to spawn when triggering the bomb bay
    // The item also needs to be valid ammunition (e.g., set to 100)
    public Map<String, String> bombBayEntity = Map.of(
            "minecraft:egg", "minecraft:chicken"
    );

    @FloatConfigEntry(5.0f)
    public float rotaryCannonDamage;

    // The velocity also determines the arrow's damage
    @FloatConfigEntry(3.0f)
    public float heavyCrossBowVelocity;

    public Map<String, Integer> fuelList = Map.of(
            "minecraft:blaze_powder", 1200
    );

    public Map<String, Boolean> validDimensions = Map.of(
            "minecraft:overworld", true,
            "minecraft:the_nether", true,
            "minecraft:the_end", true
    );

    public Map<String, Integer> gunpowderAmmunition = Map.of(
            "minecraft:gunpowder", 100
    );

    public Map<String, Integer> arrowAmmunition = Map.of(
            "minecraft:arrow", 100,
            "minecraft:tipped_arrow", 100,
            "minecraft:spectral_arrow", 100
    );

    public Map<String, Integer> bombBayAmmunition = Map.of(
            "minecraft:tnt", 100
    );
}
