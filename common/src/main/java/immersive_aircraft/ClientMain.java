package immersive_aircraft;

import immersive_aircraft.CompatUtil;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.config.Config;
import immersive_aircraft.config.ConfigScreen;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.ClientNetworkManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

public class ClientMain {
    private static int activeTicks;

    /** Whether mouse flight is currently in the shooting half of the mode toggle. */
    private static boolean mouseShooting;

    /** Whether mouse shooting is actually active this tick (mode on and mouse flight in charge). */
    private static boolean mouseShootingActive;

    /** Whether mouse flight was in charge last tick, used to re-announce the mode after lift-off. */
    private static boolean wasCanShoot;

    /**
     * Whether mouse shooting is active right now. Read by the client mixin that suppresses the
     * vanilla attack/use actions while LMB and RMB are firing weapon slots.
     */
    public static boolean isMouseShooting() {
        return mouseShootingActive;
    }

    public static void postLoad() {
        Main.networkManager = new ClientNetworkManager();

        Main.cameraGetter = () -> Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Main.firstPersonGetter = () -> Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON;
    }

    private static boolean isZooming;
    private static CameraType perspectiveBeforeZoom;

    private static boolean isInVehicle;
    private static CameraType lastPerspective;

    private static long lastTime;

    public static void tick() {
        Minecraft client = Minecraft.getInstance();

        Main.frameTime = client.getFrameTime();

        // Only tick once per tick
        if (client.level == null || client.level.getGameTime() == lastTime) {
            return;
        }
        lastTime = client.level.getGameTime();

        // Mouse flight input sampling. Must run exactly once per game tick.
        MouseFlight.tick();

        // Loader-independent config screen entry. Forge has the mod list button and Fabric has
        // ModMenu, but this keybind works on both.
        if (KeyBindings.openConfig.consumeClick()) {
            openConfigScreen();
        }

        // Toggle view when entering a vehicle
        if (Config.getInstance().separateCamera) {
            LocalPlayer player = client.player;
            boolean b = player != null && player.getRootVehicle() instanceof VehicleEntity;
            if (b != isInVehicle) {
                if (lastPerspective == null) {
                    lastPerspective = Config.getInstance().useThirdPersonByDefault ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
                }

                isInVehicle = b;

                CameraType perspective = client.options.getCameraType();
                client.options.setCameraType(lastPerspective);
                lastPerspective = perspective;
            }
        }

        if (client.player != null && client.player.getVehicle() instanceof InventoryVehicleEntity vehicle) {
            // Switch to first person when scoping
            if (vehicle.isScoping() != isZooming) {
                isZooming = vehicle.isScoping();
                if (isZooming) {
                    perspectiveBeforeZoom = client.options.getCameraType();
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                } else {
                    client.options.setCameraType(perspectiveBeforeZoom);
                }
            }

            // Fire weapons when in a vehicle
            activeTicks++;

            // Mouse shooting: LMB fires the first weapon slot and RMB the second, while the old
            // fire key toggles between plain mouse flight and mouse flight + shooting. Gated on
            // the config option, Warfare Wings being installed and mouse flight actually being in
            // charge; otherwise the original single-key salvo stays in place.
            boolean mouseShootingAvailable = Config.getInstance().mouseFlightShooting
                    && CompatUtil.isModLoaded("warfare_wings");
            boolean canShoot = mouseShootingAvailable && MouseFlight.cameraOverridden(vehicle);

            if (!mouseShootingAvailable) {
                mouseShooting = false;
            }

            // Landing hands control back to the keyboard/camera (canShoot turns false): keep the
            // mouse shooting preference instead of clearing it, and announce the restored state
            // once mouse flight takes over again after lift-off.
            if (canShoot && !wasCanShoot) {
                client.player.displayClientMessage(Component.translatable(mouseShooting
                        ? "immersive_aircraft.mouse_shooting_enabled"
                        : "immersive_aircraft.mouse_shooting_disabled"), true);
            }
            wasCanShoot = canShoot;

            if (activeTicks > 20 && client.player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
                if (canShoot) {
                    if (KeyBindings.use.consumeClick()) {
                        mouseShooting = !mouseShooting;
                        client.player.displayClientMessage(Component.translatable(mouseShooting
                                ? "immersive_aircraft.mouse_shooting_enabled"
                                : "immersive_aircraft.mouse_shooting_disabled"), true);
                    }
                    if (mouseShooting) {
                        if (KeyBindings.firePrimary.isDown()) {
                            vehicle.clientFireWeaponSlot(client.player, 0);
                        }
                        if (KeyBindings.fireSecondary.isDown()) {
                            vehicle.clientFireWeaponSlot(client.player, 1);
                        }
                    }
                } else {
                    // Drain queued clicks so a press made while the toggle is unavailable does not
                    // fire it later.
                    KeyBindings.use.consumeClick();
                    if (KeyBindings.use.isDown()) {
                        vehicle.clientFireWeapons(client.player);
                    }
                }
            }

            mouseShootingActive = canShoot && mouseShooting;
        } else {
            activeTicks = 0;
            mouseShooting = false;
            mouseShootingActive = false;
            wasCanShoot = false;
        }
    }

    /**
     * Opens the Cloth Config screen. If Cloth Config is not installed this degrades to a chat
     * message instead of dying with a NoClassDefFoundError.
     */
    private static void openConfigScreen() {
        try {
            Class.forName("me.shedaniel.clothconfig2.api.ConfigBuilder");
            Minecraft.getInstance().setScreen(ConfigScreen.getScreen(Config.getInstance()));
        } catch (Throwable t) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                player.displayClientMessage(Component.translatable("immersive_aircraft.config_unavailable"), true);
            }
        }
    }
}
