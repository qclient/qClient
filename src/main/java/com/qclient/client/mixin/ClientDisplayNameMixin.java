package com.qclient.client.mixin;

import com.qclient.client.module.modules.NicknameModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only rendering override. This mixin lives entirely in the client
 * jar and only ever affects Text objects that get drawn on this client's
 * own screen (chat, tab list, name tag rendering, etc). It never sends
 * data to a server and has no effect on what any other player sees.
 *
 * The nickname text keeps the ORIGINAL Text's Style (team color,
 * click-to-insert, hover-to-preview, etc.) rather than being a bare
 * literal — otherwise renaming yourself locally would silently strip
 * team coloring and interactivity from your own name everywhere it's
 * displayed.
 */
@Mixin(PlayerEntity.class)
public abstract class ClientDisplayNameMixin {

    @Inject(method = "getDisplayName()Lnet/minecraft/text/Text;", at = @At("RETURN"), cancellable = true)
    private void onGetDisplayName(CallbackInfoReturnable<Text> cir) {
        applyLocalNickname((PlayerEntity) (Object) this, cir);
    }

    @Inject(method = "getName()Lnet/minecraft/text/Text;", at = @At("RETURN"), cancellable = true)
    private void onGetName(CallbackInfoReturnable<Text> cir) {
        applyLocalNickname((PlayerEntity) (Object) this, cir);
    }

    private void applyLocalNickname(PlayerEntity player, CallbackInfoReturnable<Text> cir) {
        NicknameModule module = NicknameModule.INSTANCE;
        if (module == null || !module.isActive()) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() == null || mc.getSession().getUuidOrNull() == null) {
            return;
        }

        if (player.getUuid().equals(mc.getSession().getUuidOrNull())) {
            cir.setReturnValue(NicknameModule.replaceNameInText(cir.getReturnValue()));
        }
    }
}