package immersive_aircraft.config;

/**
 * Airspeed unit used by the flight HUD's SPD readout.
 *
 * <p>Minecraft's block is a metre, so {@link #METERS_PER_SECOND} is simply the velocity length
 * times twenty. {@link #METERS_PER_TICK} is a twentieth of that; it is the raw value the entity
 * physics actually works with, which makes it the more useful unit when tuning a vehicle.
 *
 * <p>{@link #label()} is what the config screen shows. It is a separate method rather than a
 * {@code toString} override on purpose: Gson serialises enums by name, so the file stays readable
 * and renaming a label cannot break existing configs.
 */
public enum SpdUnit {
    METERS_PER_SECOND("m/s"),
    METERS_PER_TICK("m/tick");

    private final String label;

    SpdUnit(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
