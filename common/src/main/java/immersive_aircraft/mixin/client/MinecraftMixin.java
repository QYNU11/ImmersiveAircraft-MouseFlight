package immersive_aircraft.mixin.client;

import immersive_aircraft.ClientMain;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses the vanilla left/right click actions while mouse shooting is on, so LMB and RMB
 * only fire the weapon slots instead of also attacking entities or using the held item.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$startAttack(CallbackInfoReturnable<Boolean> cir) {
        if (ClientMain.isMouseShooting()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$startUseItem(CallbackInfo ci) {
        if (ClientMain.isMouseShooting()) {
            ci.cancel();
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$continueAttack(boolean leftClick, CallbackInfo ci) {
        if (ClientMain.isMouseShooting()) {
            ci.cancel();
        }
    }
}
