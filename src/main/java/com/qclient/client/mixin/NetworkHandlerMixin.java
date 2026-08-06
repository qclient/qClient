package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonNetworkHandler.class)
public class NetworkHandlerMixin {

    @Shadow
    @Final
    protected ClientConnection connection;

    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void onSendPacket(Packet<?> packet, CallbackInfo ci) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {
            // Note: We removed the cancellation of PlayerMoveC2SPacket.
            // This allows the natural physics movement (gravity, knockback, water flow)
            // to correctly transmit to the server, keeping you synchronized without desyncing!
        }
    }
}