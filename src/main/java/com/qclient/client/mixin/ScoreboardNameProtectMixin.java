package com.qclient.client.mixin;

import com.qclient.client.module.modules.NicknameModule;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.scoreboard.ScoreboardEntry.class)
public abstract class ScoreboardNameProtectMixin {

    @Inject(method = "name", at = @At("RETURN"), cancellable = true)
    private void replaceNameInScoreboard(CallbackInfoReturnable<Text> cir) {
        cir.setReturnValue(NicknameModule.replaceNameInText(cir.getReturnValue()));
    }
}
