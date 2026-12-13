package immersive_aircraft.config.configEntries;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an enum field as a config option.
 *
 * <p>The field type must be the enum given here. The config screen offers the constants in
 * declaration order as a selector, and the first constant is the default.
 *
 * <p>Unlike the numeric entries this annotation is not read by {@code JsonConfig}'s constructor:
 * an enum field always has an explicit initialiser, which runs after the super constructor and
 * therefore already provides the default. A field that is missing from an existing config file
 * keeps that initialiser value, so adding an enum option does not need a config version bump.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface EnumConfigEntry {
    Class<? extends Enum<?>> value();
}
