package com.qclient.client.mixin;

import com.qclient.client.module.modules.NicknameModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only rendering override for the tab list (player list HUD).
 * The tab list reads names off PlayerListEntry / GameProfile rather than
 * PlayerEntity, so it needs its own mixin separate from the nametag one.
 * Only ever rewrites the LOCAL player's own entry, and only affects what
 * this client renders.
 */
@Mixin(PlayerListEntry.class)
public abstract class PlayerListEntryMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void onGetDisplayName(CallbackInfoReturnable<Text> cir) {
        NicknameModule module = NicknameModule.INSTANCE;
        if (module == null || !module.isActive()) {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() == null || mc.getSession().getUuidOrNull() == null) {
            return;
        }

        PlayerListEntry entry = (PlayerListEntry) (Object) this;
        if (entry.getProfile() != null
                && entry.getProfile().id().equals(mc.getSession().getUuidOrNull())) {
            cir.setReturnValue(NicknameModule.replaceNameInText(cir.getReturnValue()));
        }
    }
}