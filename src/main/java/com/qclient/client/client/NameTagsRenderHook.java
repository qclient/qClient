package com.qclient.client.client;

import com.qclient.client.QClient;
import com.qclient.client.module.modules.NameTagsModule;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Wires the Fabric WorldRenderEvents.LAST callback into NameTagsModule.onRender3D.
 * <p>Register this ONCE during client init via NameTagsRenderHook.register().</p>
 */
public final class NameTagsRenderHook {

    private static boolean registered = false;

    private NameTagsRenderHook() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        WorldRenderEvents.END_MAIN.register(context -> {
            NameTagsModule module = QClient.getInstance()
                    .getModuleManager()
                    .getByClass(NameTagsModule.class);

            if (module == null || !module.isEnabled()) {
                return;
            }

            MatrixStack matrices = context.matrices();
            Camera camera = context.gameRenderer().getCamera();

            if (matrices == null || camera == null) {
                return;
            }

            // 1.21.8: RenderTickCounter.getTickDelta(boolean) was renamed to getTickProgress(boolean)
            float tickDelta = net.minecraft.client.MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);

            module.onRender3D(matrices, camera, tickDelta);
        });
    }
}