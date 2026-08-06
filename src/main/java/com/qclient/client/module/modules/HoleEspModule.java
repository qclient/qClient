// ============================================================
// FILE: HoleEspModule.java
// ============================================================
package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class HoleEspModule extends Module {

    public final BooleanSetting tracers = new BooleanSetting("Tracers", "Draws lines to the holes", true, false);
    public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block colors", false, false);

    // Block settings stored in arrays to match ClickGuiScreen architecture
    public static final String[] BLOCK_NAMES = new String[]{"Hole ESP"};
    public final boolean[] blockEnabled;
    public final int[] blockColor;

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private boolean registered = false;

    // Use a thread-safe list to prevent ConcurrentModificationException when rendering
    private final List<BlockPos> activeHoles = new CopyOnWriteArrayList<>();

    private static final int SCAN_RADIUS = 8;
    private static final int FILL_ALPHA = 100; // ~0x64 Alpha

    public HoleEspModule() {
        super("Hole ESP", "Highlights safe holes for crystal PvP", Category.RENDER);
        addSetting(tracers);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        blockEnabled[0] = true;
        blockColor[0] = 0xFFFFA500; // Default Orange
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::onWorldRender);
            registered = true;
        }
        activeHoles.clear();
    }

    @Override
    public void onDisable() {
        activeHoles.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            activeHoles.clear();
            return;
        }

        // If the ESP type is disabled in the config menu, clear and skip
        if (!blockEnabled[0]) {
            activeHoles.clear();
            return;
        }

        activeHoles.clear();
        BlockPos playerPos = mc.player.getBlockPos();

        // Scan local area for holes
        for (int x = -SCAN_RADIUS; x <= SCAN_RADIUS; x++) {
            for (int y = -SCAN_RADIUS; y <= SCAN_RADIUS; y++) {
                for (int z = -SCAN_RADIUS; z <= SCAN_RADIUS; z++) {
                    BlockPos pos = playerPos.add(x, y, z);
                    if (isHole(pos)) {
                        activeHoles.add(pos);
                    }
                }
            }
        }
    }

    /**
     * Checks if the given position is a standard 1x1 safe hole.
     */
    private boolean isHole(BlockPos pos) {
        // The block itself and the block above must be air (room for the player's feet and head)
        if (!mc.world.getBlockState(pos).isAir() ||
                !mc.world.getBlockState(pos.up()).isAir()) {
            return false;
        }

        // Surrounding blocks must be Bedrock, Obsidian, or Crying Obsidian
        BlockPos[] surrounds = {
                pos.down(),
                pos.north(),
                pos.south(),
                pos.east(),
                pos.west()
        };

        for (BlockPos offset : surrounds) {
            Block block = mc.world.getBlockState(offset).getBlock();
            if (block != Blocks.BEDROCK && block != Blocks.OBSIDIAN && block != Blocks.CRYING_OBSIDIAN) {
                return false;
            }
        }

        return true;
    }

    private void onWorldRender(WorldRenderContext context) {
        if (!this.isEnabled() || activeHoles.isEmpty() || !blockEnabled[0]) return;
        if (mc == null || mc.player == null) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
        if (matrices == null || vcp == null) return;

        Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

        // Fetch dynamic color from GUI configuration
        int color = blockColor[0];
        int outlineColor = (255 << 24) | (color & 0x00FFFFFF);
        int fillColor = (FILL_ALPHA << 24) | (color & 0x00FFFFFF);

        for (BlockPos pos : activeHoles) {
            // Translate rendering to camera perspective
            Box box = new Box(pos).offset(-camPos.x, -camPos.y, -camPos.z);

            // Squish the height of the box to render a flat indicator at the bottom of the hole
            Box flatBox = new Box(box.minX, box.minY, box.minZ, box.maxX, box.minY + 0.1, box.maxZ);

            RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, flatBox, fillColor);
            RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, flatBox, outlineColor);

            if (tracers.isEnabled()) {
                // Point the tracer to the center of the hole's bottom indicator
                Vec3d end = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);

                org.joml.Vector3f forward = new org.joml.Vector3f(0, 0, -1);
                mc.gameRenderer.getCamera().getRotation().transform(forward);

                Vec3d start = mc.gameRenderer.getCamera().getCameraPos().add(
                        forward.x() * 0.2,
                        forward.y() * 0.2,
                        forward.z() * 0.2
                );

                RenderUtils.drawTracerLine(matrices, vcp, start, end, outlineColor, 0.0001f);
            }
        }
        vcp.draw();
    }
}