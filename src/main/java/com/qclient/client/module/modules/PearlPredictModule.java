package com.qclient.client.module.modules;

import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

public class PearlPredictModule extends Module {

    private static final float PEARL_SPEED = 1.5f;
    private static final int MAX_STEPS = 200;

    // Index 0 = other players' trajectories, index 1 = your own. Kept as
    // two separate entries (rather than one shared color) so your own
    // pearl never gets visually confused with someone else's - see
    // ClickGuiScreen's Configure menu, which now treats this module the
    // same way it treats StorageEsp: each entry gets its own swatch
    // instead of being forced to a single global color.
    public static final String[] BLOCK_NAMES = new String[]{"Other Players", "Self"};

    public final boolean[] blockEnabled;
    public final int[] blockColor;

    public final BooleanSetting configureBlocks =
            new BooleanSetting(
                    "Configure",
                    "Open menu to edit trajectory colors",
                    false,
                    false
            );

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private boolean registered = false;

    public final BooleanSetting predictSelf =
            new BooleanSetting(
                    "Predict Self",
                    "Also predicts and draws your own ender pearl trajectory",
                    false,
                    false
            );

    public PearlPredictModule() {
        super("Pearl Predict", "Predicts ender pearl trajectory and landing block.", Category.PLAYER);
        addSetting(predictSelf);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        blockEnabled[0] = true;
        blockEnabled[1] = true;

        blockColor[0] = 0xFF00FF99; // Other players - #00ff99
        blockColor[1] = 0xFFFFD400; // Self - #ffd400
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.AFTER_ENTITIES.register(this::render);
            registered = true;
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        // nothing to clean
        super.onDisable();
    }

    private void render(WorldRenderContext context) {
        if (!this.isEnabled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof ClickGuiScreen) return;


        for (var player : mc.world.getPlayers()) {

            boolean isSelf = player == mc.player;

            // Skip yourself unless "Predict Self" is enabled
            if (isSelf && !predictSelf.isEnabled()) continue;

            int colorIndex = isSelf ? 1 : 0;

            // Respect the per-entry enable checkbox from the Configure menu
            if (!blockEnabled[colorIndex]) continue;

            // Only players holding pearls
            if (player.getMainHandStack().getItem() != Items.ENDER_PEARL) continue;

            Vec3d lookVec = player.getRotationVec(1.0F);

            // Use the actual render camera position for self so the line
            // starts from your view instead of your entity's eye position
            // (which can look slightly off with third-person / camera mods)
            Vec3d start = isSelf
                    ? mc.gameRenderer.getCamera().getCameraPos().add(lookVec.multiply(0.16))
                    : player.getEyePos().add(lookVec.multiply(0.16));

            Vec3d velocity = lookVec.multiply(PEARL_SPEED);

            Vec3d pos = start;

            BlockPos landingPos = null;
            Vec3d landingPoint = null;

            List<Vec3d> pathPoints = new ArrayList<>();
            pathPoints.add(start);

            for (int step = 0; step < MAX_STEPS; step++) {

                Vec3d previous = pos;

                // Air drag
                velocity = velocity.multiply(0.99);

                // Gravity
                velocity = velocity.add(0.0, -0.03, 0.0);

                Vec3d next = pos.add(velocity);

                BlockHitResult hit = mc.world.raycast(new RaycastContext(
                        previous,
                        next,
                        RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,
                        player
                ));

                if (hit.getType() != HitResult.Type.MISS) {
                    landingPos = hit.getBlockPos();
                    landingPoint = hit.getPos();
                    pathPoints.add(landingPoint);
                    break;
                }

                pos = next;
                pathPoints.add(pos);
            }

            if (landingPos == null || landingPoint == null) continue;


            // --- Drawing ---
            MatrixStack matrices = context.matrices();
            VertexConsumerProvider.Immediate vcp =
                    (VertexConsumerProvider.Immediate) context.consumers();

            if (matrices == null || vcp == null) return;

            Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

            // Derive line/fill/outline colors from the user-configurable
            // base color for this entry (Other Players vs Self), applying
            // the same alpha shifts the rest of the codebase uses.
            int baseColor = blockColor[colorIndex];
            int lineColor = (0xAA << 24) | (baseColor & 0x00FFFFFF);
            int fillColor = (0x66 << 24) | (baseColor & 0x00FFFFFF);
            int outlineColor = (0xFF << 24) | (baseColor & 0x00FFFFFF);

            drawPolyLine(
                    matrices,
                    vcp,
                    pathPoints,
                    camPos,
                    lineColor
            );

            Box worldBox = new Box(landingPos);

            Box camBox = new Box(
                    worldBox.minX - camPos.x,
                    worldBox.minY - camPos.y,
                    worldBox.minZ - camPos.z,
                    worldBox.maxX - camPos.x,
                    worldBox.maxY - camPos.y,
                    worldBox.maxZ - camPos.z
            );

            RenderUtils.drawFilledBoxSeeThrough(
                    matrices,
                    vcp,
                    camBox,
                    fillColor
            );

            RenderUtils.drawOutlineBoxSeeThrough(
                    matrices,
                    vcp,
                    camBox,
                    outlineColor
            );

            vcp.draw();
        }
    }

    /**
     * Draws a continuous polyline through the given points, with depth test disabled.
     */

    private void drawPolyLine(
            MatrixStack matrices,
            VertexConsumerProvider.Immediate vcp,
            List<Vec3d> points,
            Vec3d cameraPos,
            int color
    ) {
        if (points.size() < 2) return;

        float r = ((color >> 16) & 255) / 255f;
        float g = ((color >> 8) & 255) / 255f;
        float b = (color & 255) / 255f;
        float a = ((color >> 24) & 255) / 255f;

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glLineWidth(1.8f);

        VertexConsumer buffer = vcp.getBuffer(RenderLayers.lines());
        var posMatrix = matrices.peek().getPositionMatrix();

        for (int i = 0; i < points.size() - 1; i++) {
            Vec3d p1 = points.get(i);
            Vec3d p2 = points.get(i + 1);

            buffer.vertex(
                            posMatrix,
                            (float) (p1.x - cameraPos.x),
                            (float) (p1.y - cameraPos.y),
                            (float) (p1.z - cameraPos.z)
                    )
                    .color(r, g, b, a)
                    .normal(0.0f, 1.0f, 0.0f)
                    .lineWidth(2);

            buffer.vertex(
                            posMatrix,
                            (float) (p2.x - cameraPos.x),
                            (float) (p2.y - cameraPos.y),
                            (float) (p2.z - cameraPos.z)
                    )
                    .color(r, g, b, a)
                    .normal(0.0f, 1.0f, 0.0f)
                    .lineWidth(2);
        }
// Flush the line vertices
        vcp.draw();

        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glLineWidth(1.0f);
    }
}