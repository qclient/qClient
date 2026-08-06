package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import com.qclient.client.module.modules.FreelookModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    // FIX: Include the original method's parameters so we can intercept tickDelta directly!
    @Inject(method = "update", at = @At("TAIL"))
    private void onUpdate(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {

            // We ALREADY have tickDelta from the method arguments!
            // We no longer need mc.getRenderTickCounter()

            // Fetch smoothly interpolated positions and look angles
            Vec3d smoothPos = FreecamModule.INSTANCE.getInterpolatedPos(tickDelta);
            float smoothYaw = MathHelper.lerp(tickDelta, FreecamModule.INSTANCE.prevYaw, FreecamModule.INSTANCE.yaw);
            float smoothPitch = MathHelper.lerp(tickDelta, FreecamModule.INSTANCE.prevPitch, FreecamModule.INSTANCE.pitch);

            this.setPos(smoothPos.x, smoothPos.y, smoothPos.z);
            this.setRotation(smoothYaw, smoothPitch);
        }
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void noClip(float distance, CallbackInfoReturnable<Float> cir) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {
            cir.setReturnValue(distance);
        } else if (FreelookModule.get() != null && FreelookModule.get().isEnabled()) {
            cir.setReturnValue(distance);
        }
    }

    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void onIsThirdPerson(CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {
            cir.setReturnValue(true);
        }
    }

    @ModifyArgs(
            method = "update",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"
            )
    )
    private void changeRotation(Args args) {
        FreelookModule freelook = FreelookModule.get();
        if (freelook != null && freelook.isEnabled()) {
            args.set(0, freelook.cameraYaw);
            args.set(1, freelook.cameraPitch);
        }
    }
}