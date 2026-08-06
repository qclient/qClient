package com.qclient.client;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

public class QClientRenderInit {
    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (QClient.getInstance() == null || QClient.getInstance().getModuleManager() == null) return;

            var matrices = context.matrices();
            if (matrices == null) return;

            var camera = context.gameRenderer().getCamera();
            float tickDelta = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);

            for (var module : QClient.getInstance().getModuleManager().getModules()) {
                if (module.isEnabled()) {
                    module.onRender3D(matrices, camera, tickDelta);
                }
            }
        });
    }
}
