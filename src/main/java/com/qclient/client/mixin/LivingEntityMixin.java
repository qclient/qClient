package com.qclient.client.mixin;

import com.qclient.client.module.modules.SwingSpeedModule;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(
            method = "getHandSwingDuration",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onGetHandSwingDuration(CallbackInfoReturnable<Integer> cir) {

        if (SwingSpeedModule.INSTANCE != null
                && SwingSpeedModule.INSTANCE.isEnabled()) {

            int duration = (int) (24.0 / SwingSpeedModule.INSTANCE.speed.get());

            if (duration < 1) {
                duration = 1;
            }

            cir.setReturnValue(duration);
        }
    }
}