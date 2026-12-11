package immersive_aircraft.mixin.client;

import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void move(double zoom, double dy, double dx);

    @Shadow
    protected abstract double getMaxZoom(double desiredCameraDistance);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    /**
     * Replaces the vanilla camera orientation while mouse flight is in charge.
     *
     * <p>Third person uses the self-maintained camera angles that chase the reticle.
     * First person keeps the original position and the remaining {@code setup} branches and
     * only swaps the orientation for the nose direction.
     *
     * <p>Only the call sites inside {@code setup} are redirected, so calling
     * {@code setRotation} from here does not recurse. The angles come from {@link MouseFlight}
     * interpolated by partialTick, so the view is smooth between ticks.
     */
    @Redirect(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"))
    private void ia$setRotation(Camera camera, float yRot, float xRot) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof VehicleEntity vehicle
                && MouseFlight.cameraOverridden(vehicle)) {
            float partialTick = Minecraft.getInstance().getFrameTime();
            if (MouseFlight.lockToNose()) {
                // First person: orientation becomes the nose. Position, culling and the rest of
                // the isDetached branch all stay vanilla. No roll is applied -- the original
                // first-person camera does not either, and applying it here would be a
                // world-space roll that also rotates the nose direction away from the airframe.
                this.setRotation(vehicle.getViewYRot(partialTick), vehicle.getViewXRot(partialTick));
            } else {
                this.setRotation(MouseFlight.cameraYaw(partialTick), MouseFlight.cameraPitch(partialTick));
            }
            return;
        }
        this.setRotation(yRot, xRot);
    }

    /**
     * Third-person framing.
     *
     * <p>The arguments of {@code move(zoom, dy, dx)} are multiplied straight into
     * {@code forwards / up / left} with <b>no extra negation</b>, so stepping back means passing
     * a negative zoom (vanilla does {@code move(-getMaxZoom(4), 0, 0)}).
     *
     * <p>The camera is first reset to the eye position and then offset again, because vanilla
     * has already stepped back 4 blocks by that point; the 4 is therefore added back explicitly
     * so the two do not stack.
     */
    @Inject(method = "setup", at = @At("TAIL"))
    public void ia$setup(BlockGetter area, Entity entity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (!thirdPerson || !(entity.getVehicle() instanceof VehicleEntity vehicle)) {
            return;
        }

        if (MouseFlight.cameraOverridden(vehicle)) {
            double zoom = vehicle.getZoom() * Config.getInstance().mouseFlightCameraDistance;
            this.setPosition(entity.getEyePosition(tickDelta));
            // 4.0 restores the distance vanilla already stepped back; zoom * 1.8 is the extra
            // pull-back (biplane zoom = 3.0 -> 9.4 blocks total).
            move(-getMaxZoom(4.0 + zoom * 1.8), 1.0 + zoom * 0.25, 0.0);
        } else {
            move(-getMaxZoom(vehicle.getZoom()), 0.0, 0.0);
        }
    }
}
