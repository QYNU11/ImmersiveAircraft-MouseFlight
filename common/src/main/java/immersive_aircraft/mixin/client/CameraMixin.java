package immersive_aircraft.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.client.VehicleCameraTransform;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Entity entity;

    @Shadow
    private Vec3 position;

    @Shadow
    private Frustum cullFrustum;

    @Shadow
    protected abstract float getMaxZoom(float maxZoom);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void move(float x, float y, float z);

    @Shadow
    public abstract boolean isDetached();

    @Shadow
    public abstract float xRot();

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float getCameraEntityPartialTicks(DeltaTracker deltaTracker);

    @Shadow
    public abstract Matrix4f getViewRotationMatrix(Matrix4f matrix);

    @Shadow
    private Matrix4f createProjectionMatrixForCulling() {
        throw new AssertionError();
    }

    /**
     * Third-person framing and mouse flight orientation.
     *
     * <p>The orientation has to be written <b>before</b> the position is computed, because
     * {@code move()} walks along the camera forward axis. Doing it in the TAIL injection keeps
     * this working on both loaders and both camera setups.
     */
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    public void ia$alignWithEntity(float tickDelta, CallbackInfo ci) {
        if (entity instanceof Player player && player.isLocalPlayer()
                && entity.getRootVehicle() instanceof VehicleEntity vehicle) {
            if (MouseFlight.cameraOverridden(vehicle)) {
                if (!isDetached()) {
                    // First person: orientation only; no roll (that would rotate the nose away
                    // from the airframe). The seat offset still comes from VehicleCameraTransform.
                    setRotation(vehicle.getViewYRot(tickDelta), vehicle.getViewXRot(tickDelta));
                } else {
                    // Chase the reticle with the horizon level (no roll).
                    float yaw = MouseFlight.cameraYaw(tickDelta);
                    float pitch = MouseFlight.cameraPitch(tickDelta);
                    if (Minecraft.getInstance().options.getCameraType().isMirrored()) {
                        yaw += 180.0f;
                        pitch = -pitch;
                    }
                    setRotation(yaw, pitch);

                    // The camera starts at the vehicle and steps back along the line of sight, so
                    // the vehicle always sits on that line, i.e. in the centre of the screen.
                    double zoom = vehicle.getZoom() * Config.getInstance().mouseFlightCameraDistance;
                    setPosition(entity.getEyePosition(tickDelta));
                    move((float) -getMaxZoom((float) (4.0 + zoom * 1.8)), (float) (1.0 + zoom * 0.25), 0.0f);
                }
                return;
            }
        }
        if (isDetached() && entity != null && entity.getVehicle() instanceof VehicleEntity vehicle) {
            move(-getMaxZoom((float) vehicle.getZoom()), 0.0f, 0.0f);
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    public void ia$updateCullFrustum(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (entity == null || isDetached() || !(entity.getRootVehicle() instanceof VehicleEntity vehicle)) {
            return;
        }

        float partialTicks = getCameraEntityPartialTicks(deltaTracker);
        PoseStack poseStack = new PoseStack();
        VehicleCameraTransform.apply(poseStack, partialTicks, entity, vehicle, xRot(), yRot());

        Matrix4f projection = createProjectionMatrixForCulling().mul(poseStack.last().pose());
        cullFrustum = new Frustum(getViewRotationMatrix(new Matrix4f()), projection);
        cullFrustum.prepare(position.x, position.y, position.z);
    }
}
