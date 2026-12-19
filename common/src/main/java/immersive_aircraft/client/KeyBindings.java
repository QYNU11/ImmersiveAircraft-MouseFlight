package immersive_aircraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import immersive_aircraft.Main;
import immersive_aircraft.config.Config;
import immersive_aircraft.mixin.client.KeyMappingAccessorMixin;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class KeyBindings {
    public static final List<KeyMapping> list = new LinkedList<>();
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Main.MOD_ID, "immersive_aircraft_tab"));
    private static final Set<InputConstants.Key> physicalKeys = new HashSet<>();
    private static final boolean useMultiKeys = Config.getInstance().useCustomKeybindSystem && Main.MOD_LOADER.equals("fabric");

    public static final KeyMapping left, right, forward, backward, up, down, throttleUp, throttleDown, pull, push;
    public static final KeyMapping dismount, boost, use, freeLook, openConfig;
    public static final KeyMapping firePrimary, fireSecondary, fireSlot3, fireSlot4;

    static {
        left = newControlKey("control_left", GLFW.GLFW_KEY_A, () -> Minecraft.getInstance().options.keyLeft);
        right = newControlKey("control_right", GLFW.GLFW_KEY_D, () -> Minecraft.getInstance().options.keyRight);
        forward = newControlKey("control_forward", GLFW.GLFW_KEY_W, () -> Minecraft.getInstance().options.keyUp);
        backward = newControlKey("control_backward", GLFW.GLFW_KEY_S, () -> Minecraft.getInstance().options.keyDown);
        up = newControlKey("control_up", GLFW.GLFW_KEY_SPACE, () -> Minecraft.getInstance().options.keyJump);
        down = newControlKey("control_down", GLFW.GLFW_KEY_LEFT_SHIFT, () -> Minecraft.getInstance().options.keyShift);
        throttleUp = newControlKey("control_throttle_up", GLFW.GLFW_KEY_SPACE, () -> Minecraft.getInstance().options.keyJump);
        throttleDown = newControlKey("control_throttle_down", GLFW.GLFW_KEY_LEFT_SHIFT, () -> Minecraft.getInstance().options.keyShift);
        pull = newControlKey("control_pull", GLFW.GLFW_KEY_S, () -> Minecraft.getInstance().options.keyDown);
        push = newControlKey("control_push", GLFW.GLFW_KEY_W, () -> Minecraft.getInstance().options.keyUp);
        // New binding ids and explicit defaults. The old "use" key may already be saved in
        // options.txt as the previous default (RMB / unknown), which would override any new
        // default, and the fallback mappings used InputConstants.UNKNOWN as their default, which
        // shows as "not bound" in the controls screen.
        use = newFixedKey("toggle_shooting", GLFW.GLFW_KEY_V, InputConstants.Type.KEYSYM);
        firePrimary = newFixedKey("fire_slot_1", GLFW.GLFW_MOUSE_BUTTON_1, InputConstants.Type.MOUSE);
        fireSecondary = newFixedKey("fire_slot_2", GLFW.GLFW_MOUSE_BUTTON_2, InputConstants.Type.MOUSE);
        // Two extra weapon keys so four-slot aircraft can fire every slot in mouse shooting mode.
        // Unbound by default; bind them in Controls if needed.
        fireSlot3 = newFixedKey("fire_slot_3", GLFW.GLFW_KEY_UNKNOWN, InputConstants.Type.KEYSYM);
        fireSlot4 = newFixedKey("fire_slot_4", GLFW.GLFW_KEY_UNKNOWN, InputConstants.Type.KEYSYM);

        dismount = newKey("dismount", GLFW.GLFW_KEY_R);
        boost = newKey("boost", GLFW.GLFW_KEY_B);
        freeLook = newKey("free_look", GLFW.GLFW_KEY_LEFT_ALT);
        openConfig = newKey("open_config", GLFW.GLFW_KEY_RIGHT_BRACKET);
    }

    private static KeyMapping newControlKey(String name, int defaultKey, Supplier<KeyMapping> fallback) {
        return newControlKey(name, defaultKey, InputConstants.Type.KEYSYM, fallback);
    }

    private static KeyMapping newControlKey(String name, int defaultKey, InputConstants.Type type, Supplier<KeyMapping> fallback) {
        String translationKey = "key.immersive_aircraft." + (useMultiKeys ? "multi_" : "fallback_") + name;
        KeyMapping key = useMultiKeys
                ? new MultiKeyMapping(translationKey, type, defaultKey, fallback, CATEGORY)
                : new FallbackKeyMapping(translationKey, InputConstants.Type.KEYSYM, fallback, CATEGORY);
        list.add(key);
        return key;
    }

    /**
     * Like {@link #newControlKey} but with a fixed default key instead of a vanilla fallback.
     * Multi-key mode still gets a {@code MultiKeyMapping} so the key can be rebound in the custom
     * key-binding screen.
     */
    private static KeyMapping newFixedKey(String name, int defaultKey, InputConstants.Type type) {
        String translationKey = "key.immersive_aircraft." + (useMultiKeys ? "multi_" : "fallback_") + name;
        KeyMapping key = useMultiKeys
                ? new MultiKeyMapping(translationKey, type, defaultKey, () -> null, CATEGORY)
                : new KeyMapping(translationKey, type, defaultKey, CATEGORY);
        list.add(key);
        return key;
    }

    private static KeyMapping newKey(String name, int code) {
        KeyMapping key = new KeyMapping(
                "key.immersive_aircraft." + name,
                InputConstants.Type.KEYSYM,
                code,
                CATEGORY
        );
        list.add(key);
        return key;
    }

    public static InputConstants.Key getBoundKey(KeyMapping key) {
        if (key instanceof MultiKeyMapping multi) {
            return multi.getBoundKey();
        }
        if (key instanceof FallbackKeyMapping fallback) {
            return fallback.getBoundKey();
        }
        return ((KeyMappingAccessorMixin) key).getKey();
    }

    public static KeyMapping getFallbackKey(KeyMapping key) {
        if (key instanceof MultiKeyMapping multi) {
            return multi.getFallbackKey();
        }
        if (key instanceof FallbackKeyMapping fallback) {
            return fallback.getFallbackKey();
        }
        return null;
    }

    public static boolean isPhysicalDown(KeyMapping key) {
        return physicalKeys.contains(getBoundKey(key));
    }

    public static void setPhysicalKey(InputConstants.Key key, boolean pressed) {
        if (pressed) {
            physicalKeys.add(key);
        } else {
            physicalKeys.remove(key);
        }
    }

    public static void clearPhysicalKeys() {
        physicalKeys.clear();
    }

    public static void refreshPhysicalKeys(Iterable<KeyMapping> bindings) {
        var window = Minecraft.getInstance().getWindow();
        for (KeyMapping binding : bindings) {
            InputConstants.Key key = getBoundKey(binding);
            if (key.getType() == InputConstants.Type.KEYSYM && !key.equals(InputConstants.UNKNOWN)) {
                boolean pressed = InputConstants.isKeyDown(window, key.getValue());
                setPhysicalKey(key, pressed);
                if (binding instanceof MultiKeyMapping) {
                    binding.setDown(pressed);
                }
            }
        }
    }
}
