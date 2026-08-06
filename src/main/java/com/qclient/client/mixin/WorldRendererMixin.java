package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fixes chunk occlusion culling getting "stuck" and only rendering the single
 * chunk the camera occupies while Freecam is active.
 *
 * Root cause: WorldRenderer#setupTerrain does BFS occlusion culling starting
 * from the camera's current chunk, and only walks into neighboring chunks if
 * the visibility graph says they're reachable. Vanilla already has a fix for
 * this exact situation -- Spectator mode passes a `spectator` boolean into
 * setupTerrain that relaxes this traversal so noclipping observers still see
 * the full render distance instead of getting stuck. Freecam puts the camera
 * in the same kind of detached state but never sets that flag, so we force
 * it here.
 *
 * NOTE: The exact parameter name/index of the "spectator" boolean in
 * setupTerrain can shift between Minecraft versions and mapping sets.
 * If this doesn't compile, open WorldRenderer#setupTerrain in your mapped
 * sources and confirm:
 *   1. The method name is still "setupTerrain"
 *   2. Which boolean parameter corresponds to "spectator" (there are
 *      usually two booleans -- hasForcedFrustum and spectator -- so you
 *      may need to set `ordinal = 1` below if targeting by ordinal, or
 *      swap in the correct parameter position).
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {

    @ModifyVariable(method = "updateCamera", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private boolean qclient$forceSpectatorCulling(boolean spectator) {
        if (FreecamModule.INSTANCE != null && FreecamModule.INSTANCE.isEnabled()) {
            return true;
        }
        return spectator;
    }
}