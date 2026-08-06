package com.qclient.client.mixin;

import com.qclient.client.module.modules.FastPlaceModule;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Shadow(aliases = {"field_1750"})
    private int itemUseCooldown;

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        if (FastPlaceModule.INSTANCE != null && FastPlaceModule.INSTANCE.isEnabled()) {

            // The game sets the cooldown to EXACTLY 4 right after a block is placed.
            // We intercept that exact moment and replace it with our desired delay.
            // For all other ticks, we do NOTHING, letting the game count down naturally!
            if (this.itemUseCooldown == 4) {
                this.itemUseCooldown = FastPlaceModule.INSTANCE.getCooldown();
            }

        }
    }
}