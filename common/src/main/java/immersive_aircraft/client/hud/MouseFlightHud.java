package immersive_aircraft.client.hud;

import immersive_aircraft.Main;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The two mouse flight indicators.
 *
 * <ul>
 *   <li><b>Mouse indicator</b>: the reticle direction. The camera looks at the reticle
 *       (with 0.2 s of damping), so it sits near the centre of the screen and only drifts
 *       away while the camera is still catching up.</li>
 *   <li><b>CCIP / nose indicator</b>: the nose direction projected on screen, i.e. where the
 *       guns are currently pointing. Modelled on MouseFlightUnity's {@code BoresightPos}:
 *       a pure geometric projection with no ballistic drop, no lead and infinite muzzle
 *       velocity.</li>
 * </ul>
 *
 * <p><b>The CCIP screen offset equals the angle between the nose and the reticle, one to one,
 * with no scaling.</b> Once that angle exceeds the horizontal half field of view the marker
 * leaves the screen, which is the normal behaviour and is not something the camera or the
 * reticle range should be narrowed for.
 *
 * <p>Third person draws both markers and the link between them. First person draws the mouse
 * indicator only: the camera is locked to the nose there, so the CCIP would sit at the exact
 * centre and just duplicate the reticle.
 *
 * <p>Both crosshair textures come from MouseFlightUnity (MIT License, Copyright (c) 2018
 * Brian Hernandez), {@code Assets/MouseFlight/Demo/UI}, converted to 8-bit RGBA.
 */
public final class MouseFlightHud {
    private MouseFlightHud() {
    }

    private static final Identifier CCIP_TEX = Main.locate("textures/gui/ccip.png");
    private static final Identifier MOUSE_TEX = Main.locate("textures/gui/mouse_crosshair.png");

    private static final int LINK_COLOR = ARGB.color(140, 255, 255, 255);

    public static void render(GuiGraphicsExtractor graphics, Minecraft client, float partialTick, VehicleEntity vehicle) {
        if (!MouseFlight.cameraOverridden(vehicle)) {
            return;
        }

        // The overlay is wired with the frame delta, not the 0..1 partial tick. Using it
        // directly makes the markers advance a whole tick per frame, i.e. 20 Hz stepping.
        partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // Third person: the camera chases the reticle, so the reticle ring is centred and the
        // CCIP offset is the nose-to-reticle angle. First person: the camera is locked to the
        // nose, so only the reticle ring is meaningful.
        boolean orbit = !MouseFlight.lockToNose();

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();

        // Take the basis straight from the camera instead of transforming our own constants.
        Camera camera = client.gameRenderer.mainCamera();
        Vector3f left = new Vector3f(camera.leftVector());
        Vector3f up = new Vector3f(camera.upVector());
        Vector3f forward = new Vector3f(camera.forwardVector());

        double fov = camera.getFov();
        double scale = (height / 2.0) / Math.tan(fov * Mth.DEG_TO_RAD / 2.0);

        // Mouse indicator = reticle direction (interpolated, otherwise it moves at 20 Hz)
        Vec3 reticleDir = direction(MouseFlight.reticleYaw(partialTick), MouseFlight.reticlePitch(partialTick));
        double[] reticle = project(reticleDir, left, up, forward, scale, width, height);
        if (reticle == null) {
            return;
        }

        int rx = clampX((int) Math.round(reticle[0]), width);
        int ry = clampY((int) Math.round(reticle[1]), height);

        if (orbit) {
            // CCIP = nose direction. getViewXRot/YRot are required here: getForwardDirection()
            // returns the tick value and would move out of sync with the camera, i.e. jitter.
            Vec3 noseDir = direction(vehicle.getViewYRot(partialTick), vehicle.getViewXRot(partialTick));
            double[] ccip = project(noseDir, left, up, forward, scale, width, height);
            if (ccip != null) {
                int cx = clampX((int) Math.round(ccip[0]), width);
                int cy = clampY((int) Math.round(ccip[1]), height);
                drawLink(graphics, rx, ry, cx, cy);
                drawCcip(graphics, cx, cy);
            }
        }

        drawReticle(graphics, rx, ry);
    }

    /** Mouse indicator: MouseCrosshair.png (64x64 ring, drawn at 16x16). */
    private static void drawReticle(GuiGraphicsExtractor graphics, int x, int y) {
        // 12-arg overload: x, y, u, v, destW, destH, srcW, srcH, texW, texH
        graphics.blit(RenderPipelines.GUI_TEXTURED, MOUSE_TEX, x - 8, y - 8, 0.0f, 0.0f, 16, 16, 64, 64, 64, 64);
    }

    /** CCIP / nose indicator: Crosshair.png (32x32 cross, drawn at 16x16). */
    private static void drawCcip(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, CCIP_TEX, x - 8, y - 8, 0.0f, 0.0f, 16, 16, 32, 32, 32, 32);
    }

    /**
     * The dotted link between the two markers.
     *
     * <p>The geometric endpoints are the marker <b>centres</b>, so the direction and length are
     * exact, but the dots themselves are spread evenly along the interior of the segment so
     * they never sit on top of an icon. At most five dots.
     */
    private static void drawLink(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length < 18.0) {
            return;
        }

        int dots = Mth.clamp((int) (length / 16.0), 1, 5);
        for (int i = 1; i <= dots; i++) {
            double t = (double) i / (dots + 1);
            int px = (int) Math.round(x0 + dx * t);
            int py = (int) Math.round(y0 + dy * t);
            graphics.fill(px, py, px + 1, py + 1, LINK_COLOR);
        }
    }

    /**
     * World direction to screen coordinates, or null when it is behind the camera.
     *
     * <p>The camera basis is (left, up, forward) where screen right = -left and screen down =
     * -up, because {@code Camera.setRotation} builds {@code left = (1,0,0).rotate(q)} and +X is
     * on the left-hand side when facing +Z.
     */
    private static double[] project(Vec3 dir, Vector3f left, Vector3f up, Vector3f forward,
                                    double scale, int width, int height) {
        double l = dir.x * left.x + dir.y * left.y + dir.z * left.z;
        double u = dir.x * up.x + dir.y * up.y + dir.z * up.z;
        double f = dir.x * forward.x + dir.y * forward.y + dir.z * forward.z;
        if (f < 0.02) {
            return null;
        }
        return new double[]{
                width / 2.0 - l / f * scale,
                height / 2.0 - u / f * scale
        };
    }

    private static Vec3 direction(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    private static int clampX(int x, int width) {
        return Mth.clamp(x, 6, width - 6);
    }

    private static int clampY(int y, int height) {
        return Mth.clamp(y, 6, height - 6);
    }
}
