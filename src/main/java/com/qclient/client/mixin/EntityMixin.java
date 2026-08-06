package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreelookModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(
            method = "changeLookDirection",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onChangeLookDirection(
            double cursorDeltaX,
            double cursorDeltaY,
            CallbackInfo ci
    ) {

        if ((Object) this == MinecraftClient.getInstance().player) {

            FreelookModule freelook = FreelookModule.get();

            if (freelook != null
                    && freelook.isEnabled()
                    && freelook.cameraMode()) {

                freelook.updateRotation(
                        cursorDeltaX,
                        cursorDeltaY
                );

                ci.cancel();
            }
        }
    }
}