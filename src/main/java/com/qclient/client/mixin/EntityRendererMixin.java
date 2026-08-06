package com.qclient.client.mixin;

import com.qclient.client.module.modules.NameTagsModule;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "hasLabel", at = @At("HEAD"), cancellable = true)
    private void suppressVanillaLabel(Entity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (NameTagsModule.INSTANCE != null && NameTagsModule.INSTANCE.isEnabled()) {
            cir.setReturnValue(false);
        }
    }
}