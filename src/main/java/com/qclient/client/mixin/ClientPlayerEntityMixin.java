package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {

    @Inject(method = "isSneaking", at = @At("HEAD"), cancellable = true)
    private void onIsSneaking(CallbackInfoReturnable<Boolean> cir) {
        // Check if the module is active and auto sneak is enabled
        if (FreecamModule.INSTANCE != null
                && FreecamModule.INSTANCE.isEnabled()
                && FreecamModule.INSTANCE.autoSneak.get()) {

            // Forces the game to treat the player as sneaking
            cir.setReturnValue(true);
        }
    }
}