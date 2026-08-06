// ============================================================
// FILE: SpawnerEspModule.java - FOR 1.21.1 + SAFE TRACERS
// ============================================================
package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SpawnerBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class SpawnerEspModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private boolean registered = false;

    public final BooleanSetting tracersEnabled = new BooleanSetting("Tracers", "Draws lines to spawners", true, false);
    // Scale factor used to convert the user-facing width value into the
    // pixel-ish width value glLineWidth expects. Chosen so that the
    // default of 20 maps to a visible ~2px line (glLineWidth is clamped
    // to >= 1px in RenderUtils regardless, and to 1px on some GPU
    // drivers running OpenGL core profile).
    private static final float TRACER_WIDTH_SCALE = 10f;
    public final NumberSetting tracerWidth = new NumberSetting("Tracer Width", "Width of the line drawn to spawners", 20.0, 1.0, 100.0, 1.0);
    public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block colors", false, false);

    public boolean filledEnabled = true;
    public boolean outlineEnabled = true;

    public int outlineAlpha = 255;
    public int fillAlpha = 100;
    public int scanRadius = 256;
    public int scanInterval = 10;

    // Block settings stored in arrays to match StorageESP architecture
    public final boolean[] blockEnabled;
    public final int[] blockColor;

    public static final String[] BLOCK_NAMES = new String[]{"Spawner"};

    private final Map<BlockPos, Block> spawnerBlocks = new ConcurrentHashMap<>();
    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final AtomicBoolean isScanning = new AtomicBoolean(false);
    private int scanTick = 0;

    public SpawnerEspModule() {
        super("Spawner ESP", "Highlights mob spawners through walls", Category.RENDER);
        addSetting(tracersEnabled);
        addSetting(tracerWidth);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        blockEnabled[0] = true;
        blockColor[0] = 0xFF0097FE; // Default spawner color #0097fe
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::render);
            registered = true;
        }
        spawnerBlocks.clear();
        scanTick = 0;
        startScan();
    }

    @Override
    public void onDisable() {
        spawnerBlocks.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            spawnerBlocks.clear();
            return;
        }

        if (++scanTick >= scanInterval && !isScanning.get()) {
            scanTick = 0;
            startScan();
        }
    }

    private void startScan() {
        if (mc.player == null || mc.world == null || !blockEnabled[0]) return;
        BlockPos playerPos = mc.player.getBlockPos();
        isScanning.set(true);

        scanner.execute(() -> {
            try {
                Map<BlockPos, Block> found = new HashMap<>();
                int chunkRadius = (scanRadius >> 4) + 2;
                int cx0 = playerPos.getX() >> 4;
                int cz0 = playerPos.getZ() >> 4;
                int radiusSq = scanRadius * scanRadius;

                for (int cx = cx0 - chunkRadius; cx <= cx0 + chunkRadius; cx++) {
                    for (int cz = cz0 - chunkRadius; cz <= cz0 + chunkRadius; cz++) {
                        if (mc.world == null || !mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;

                        WorldChunk chunk = mc.world.getChunk(cx, cz);
                        if (chunk == null) continue;

                        for (BlockEntity be : chunk.getBlockEntities().values()) {
                            BlockPos pos = be.getPos();
                            if (pos.getSquaredDistance(playerPos) > radiusSq) continue;

                            Block block = be.getCachedState().getBlock();
                            if (block instanceof SpawnerBlock) {
                                found.put(pos, block);
                            }
                        }
                    }
                }

                spawnerBlocks.clear();
                spawnerBlocks.putAll(found);

            } finally {
                isScanning.set(false);
            }
        });
    }

    private void render(WorldRenderContext context) {
        if (!this.isEnabled()) return;
        if (mc.player == null || mc.world == null || spawnerBlocks.isEmpty() || !blockEnabled[0]) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
        if (matrices == null || vcp == null) return;

        Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

        for (Map.Entry<BlockPos, Block> entry : spawnerBlocks.entrySet()) {
            BlockPos pos = entry.getKey();

            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getOutlineShape(mc.world, pos);
            Box camBox;

            if (shape == null || shape.isEmpty()) {
                camBox = new Box(pos).offset(-camPos.x, -camPos.y, -camPos.z);
            } else {
                Box box = shape.getBoundingBox().offset(pos.getX(), pos.getY(), pos.getZ());
                Box expanded = box.expand(0.025);
                camBox = new Box(
                        expanded.minX - camPos.x, expanded.minY - camPos.y, expanded.minZ - camPos.z,
                        expanded.maxX - camPos.x, expanded.maxY - camPos.y, expanded.maxZ - camPos.z
                );
            }

            int color = renderBox(matrices, vcp, camBox);

            if (tracersEnabled.isEnabled()) {

                Vec3d end = new Vec3d(
                        pos.getX() + 0.5,
                        pos.getY() + 0.5,
                        pos.getZ() + 0.5
                );

                org.joml.Vector3f forward = new org.joml.Vector3f(0, 0, -1);

                mc.gameRenderer.getCamera()
                        .getRotation()
                        .transform(forward);

                Vec3d start = mc.gameRenderer.getCamera()
                        .getCameraPos()
                        .add(
                                forward.x() * 0.2,
                                forward.y() * 0.2,
                                forward.z() * 0.2
                        );

                float width = (float) (tracerWidth.get() / TRACER_WIDTH_SCALE);

                RenderUtils.drawTracerLine(
                        matrices,
                        vcp,
                        start,
                        end,
                        color,
                        width
                );
            }
        }

        // DRAW EVERYTHING ALL AT ONCE AT THE END (Prevents the Not Building crash!)
        vcp.draw();
    }

    private int renderBox(MatrixStack matrices, VertexConsumerProvider.Immediate vcp, Box camBox) {
        int currentColor = blockColor[0];

        int fillColor = (fillAlpha << 24) | (currentColor & 0x00FFFFFF);
        int outlineColor = (outlineAlpha << 24) | (currentColor & 0x00FFFFFF);

        if (filledEnabled) {
            RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, camBox, fillColor);
        }
        if (outlineEnabled) {
            RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, camBox, outlineColor);
        }

        return outlineColor;
    }

    public void setScanRadius(int radius) {
        this.scanRadius = Math.max(16, Math.min(512, radius));
        if (this.isEnabled()) {
            spawnerBlocks.clear();
            startScan();
        }
    }

    public void setScanInterval(int ticks) {
        this.scanInterval = Math.max(1, Math.min(100, ticks));
    }

    public void forceRescan() {
        if (this.isEnabled()) {
            spawnerBlocks.clear();
            scanTick = scanInterval;
        }
    }

    public Map<BlockPos, Block> getCachedSpawners() {
        return new HashMap<>(spawnerBlocks);
    }
}