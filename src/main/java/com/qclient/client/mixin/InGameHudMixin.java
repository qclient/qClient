package com.qclient.client.mixin;

import com.qclient.client.QClient;
import com.qclient.client.module.modules.NicknameModule;
import com.qclient.client.module.modules.PotionsHudModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
    private Text replaceNicknameInActionBar(Text message) {
        return NicknameModule.replaceNameInText(message);
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderStatusEffectOverlay(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        PotionsHudModule potions = (PotionsHudModule) QClient.getInstance().getModuleManager().getByName("Active Potions");
        if (potions != null && potions.isEnabled()) {
            ci.cancel();
        }
    }
}