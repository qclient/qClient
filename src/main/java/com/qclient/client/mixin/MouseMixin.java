package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import net.minecraft.client.Mouse;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow private double cursorDeltaX;
    @Shadow private double cursorDeltaY;

    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void onUpdateMouse(CallbackInfo ci) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {
            // Read and send mouse movement raw input directly to the Freecam's camera calculations
            FreecamModule.INSTANCE.updateRotation(this.cursorDeltaX, this.cursorDeltaY);

            // Nullify actual player rotational movement to keep your body looking/standing in place
            this.cursorDeltaX = 0.0;
            this.cursorDeltaY = 0.0;
            ci.cancel();
        }
    }
}