package immersive_aircraft.config;

import immersive_aircraft.CompatUtil;
import immersive_aircraft.Main;
import immersive_aircraft.config.configEntries.BooleanConfigEntry;
import immersive_aircraft.config.configEntries.EnumConfigEntry;
import immersive_aircraft.config.configEntries.FloatConfigEntry;
import immersive_aircraft.config.configEntries.IntegerConfigEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;

public class ConfigScreen {
    public static Screen getScreen(JsonConfig config) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setTitle(Component.translatable("itemGroup." + Main.MOD_ID + "." + Main.MOD_ID + "_tab"))
                .setSavingRunnable(config::save);

        ConfigCategory general = builder.getOrCreateCategory(Component.translatable("option." + Main.MOD_ID + ".general"));

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        // regular fields
        for (Field field : Config.class.getDeclaredFields()) {
            for (Annotation annotation : field.getAnnotations()) {
                try {
                    // Mouse shooting only exists for Warfare Wings' weapon slots, so keep the
                    // option out of the screen entirely when that mod is not installed.
                    if (field.getName().equals("mouseFlightShooting") && !CompatUtil.isModLoaded("warfare_wings")) {
                        continue;
                    }

                    String key = "option." + Main.MOD_ID + "." + field.getName();
                    if (annotation instanceof IntegerConfigEntry entry) {
                        general.addEntry(entryBuilder.startIntField(Component.translatable(key), field.getInt(config))
                                .setDefaultValue(entry.value())
                                .setSaveConsumer(v -> {
                                    try {
                                        field.setInt(config, v);
                                    } catch (IllegalAccessException e) {
                                        throw new RuntimeException(e);
                                    }
                                })
                                .setMin(entry.min())
                                .setMax(entry.max())
                                .build());
                    } else if (annotation instanceof FloatConfigEntry entry) {
                        general.addEntry(entryBuilder.startFloatField(Component.translatable(key), field.getFloat(config))
                                .setDefaultValue(entry.value())
                                .setSaveConsumer(v -> {
                                    try {
                                        field.setFloat(config, v);
                                    } catch (IllegalAccessException e) {
                                        throw new RuntimeException(e);
                                    }
                                })
                                .setMin(entry.min())
                                .setMax(entry.max())
                                .build());
                    } else if (annotation instanceof EnumConfigEntry entry) {
                        addEnumEntry(general, entryBuilder, key, field, config, entry.value());
                    } else if (annotation instanceof BooleanConfigEntry entry) {
                        general.addEntry(entryBuilder.startBooleanToggle(Component.translatable(key), field.getBoolean(config))
                                .setDefaultValue(entry.value())
                                .setSaveConsumer(v -> {
                                    try {
                                        field.setBoolean(config, v);
                                    } catch (IllegalAccessException e) {
                                        throw new RuntimeException(e);
                                    }
                                })
                                .build());
                    }
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            }
        }

        return builder.build();
    }

    /**
     * Adds a selector for an enum field. Raw {@code Enum} types keep this generic over any enum
     * without the caller having to name the type, which a {@code Class<? extends Enum<?>>} taken
     * from an annotation cannot express.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addEnumEntry(ConfigCategory category, ConfigEntryBuilder builder, String key,
                                     Field field, JsonConfig config, Class<? extends Enum<?>> type)
            throws IllegalAccessException {
        Enum[] constants = (Enum[]) type.getEnumConstants();
        Enum current = (Enum) field.get(config);
        category.addEntry(builder.startSelector(Component.translatable(key), constants, current)
                .setNameProvider(v -> Component.literal(label(v)))
                .setDefaultValue(constants[0])
                .setSaveConsumer(v -> {
                    try {
                        field.set(config, v);
                    } catch (IllegalAccessException e) {
                        throw new RuntimeException(e);
                    }
                })
                .build());
    }

    private static String label(Object value) {
        return value instanceof SpdUnit unit ? unit.label() : ((Enum<?>) value).name();
    }
}
