// ============================================================
// FILE: FakeStashEspModule.java
// ============================================================
package com.qclient.client.module.modules;

import com.qclient.client.client.FakeStashNotifier;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class FakeStashEspModule extends Module {

    public final BooleanSetting notify = new BooleanSetting("Notifier", "Shows a notification when a fake stash is found", true, false);
    public final BooleanSetting tracers = new BooleanSetting("Tracers", "Draws lines to the stash", true, false);
    public final NumberSetting tracerWidth = new NumberSetting("Tracer Width", "Width of the line drawn to the stash", 20.0, 1.0, 100.0, 1.0);
    public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block colors", false, false);

    // Block settings stored in arrays to match configuration architecture
    public final boolean[] blockEnabled;
    public final int[] blockColor;

    public static final String[] BLOCK_NAMES = new String[]{"Fake Stash"};

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private boolean registered = false;

    // Async scanning management
    private final Map<Box, BlockPos> activeStashes = new ConcurrentHashMap<>();
    private final List<Box> notifiedStashes = new ArrayList<>();

    private ExecutorService scanner;
    private final AtomicBoolean isScanning = new AtomicBoolean(false);
    private int scanTick = 0;
    private static final int SCAN_INTERVAL = 10;
    private static final int SCAN_RADIUS = 64;
    private static final int FILL_ALPHA = 100; // ~0x64 Alpha

    // Scale factor used to convert the user-facing width value into the
    // pixel-ish width value glLineWidth expects. Chosen so
    // that the default of 20 maps to a visible ~2px line (glLineWidth is
    // clamped to >= 1px in RenderUtils regardless).
    private static final float TRACER_WIDTH_SCALE = 10f;

    public FakeStashEspModule() {
        super("Fake Stash ESP", "Detects 3x3x3 block regions matching fake stash structures", Category.RENDER);
        addSetting(notify);
        addSetting(tracers);
        addSetting(tracerWidth);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        blockEnabled[0] = true;
        blockColor[0] = 0xFFFF0000; // Default Red
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::onWorldRender);
            registered = true;
        }
        if (scanner == null || scanner.isShutdown()) {
            scanner = Executors.newSingleThreadExecutor();
        }
        activeStashes.clear();
        notifiedStashes.clear();
        scanTick = 0;
        startScan();
    }

    @Override
    public void onDisable() {
        activeStashes.clear();
        notifiedStashes.clear();
        isScanning.set(false);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            activeStashes.clear();
            return;
        }

        // If the block type is disabled in the config, clear and skip
        if (!blockEnabled[0]) {
            activeStashes.clear();
            return;
        }

        if (++scanTick >= SCAN_INTERVAL && !isScanning.get()) {
            scanTick = 0;
            startScan();
        }

        // Process HUD notifications on the main thread
        int currentColor = blockColor[0];
        for (Map.Entry<Box, BlockPos> entry : activeStashes.entrySet()) {
            Box box = entry.getKey();
            BlockPos centerPos = entry.getValue();

            if (!notifiedStashes.contains(box)) {
                notifiedStashes.add(box);
                if (notify.isEnabled()) {
                    FakeStashNotifier.notify(centerPos, currentColor);
                }
            }
        }

        // Clean out-of-range stashes
        notifiedStashes.removeIf(box -> {
            if (!activeStashes.containsKey(box)) return true;
            Vec3d center = box.getCenter();
            return center.squaredDistanceTo(mc.player.getEntityPos()) > (SCAN_RADIUS * 1.5 * SCAN_RADIUS * 1.5);
        });
    }

    private void startScan() {
        if (mc.player == null || mc.world == null || !blockEnabled[0]) return;
        BlockPos playerPos = mc.player.getBlockPos();

        if (scanner == null || scanner.isShutdown()) {
            scanner = Executors.newSingleThreadExecutor();
        }

        if (!isScanning.compareAndSet(false, true)) return;

        scanner.execute(() -> {
            try {
                Map<Box, BlockPos> found = new HashMap<>();

                // Align the starting coordinates to a 3x3x3 grid mask
                int startX = playerPos.getX() - SCAN_RADIUS;
                int startY = Math.max(mc.world.getBottomY(), playerPos.getY() - SCAN_RADIUS);
                int startZ = playerPos.getZ() - SCAN_RADIUS;

                int endX = playerPos.getX() + SCAN_RADIUS;
                int endY = Math.min(62, playerPos.getY() + SCAN_RADIUS);
                int endZ = playerPos.getZ() + SCAN_RADIUS;

                // Loop structural checks natively aligned inside the 3D volume
                for (int x = startX; x <= endX; x++) {
                    for (int z = startZ; z <= endZ; z++) {
                        // Check if chunk is loaded to prevent synchronous loads off-thread
                        if (!mc.world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;

                        for (int y = startY; y <= endY; y++) {
                            BlockPos minPos = new BlockPos(x, y, z);

                            // Prevent scanning far corners of the bounding sphere radius
                            if (minPos.getSquaredDistance(playerPos) > SCAN_RADIUS * SCAN_RADIUS) continue;

                            // Count contents within a 3x3x3 volume
                            int targetCount = 0;
                            boolean hasSpawner = false;

                            for (int dx = 0; dx < 3; dx++) {
                                for (int dy = 0; dy < 3; dy++) {
                                    for (int dz = 0; dz < 3; dz++) {
                                        BlockState state = mc.world.getBlockState(minPos.add(dx, dy, dz));
                                        if (isTargetBlock(state)) {
                                            targetCount++;
                                        }
                                        if (state.isOf(Blocks.SPAWNER)) {
                                            hasSpawner = true;
                                        }
                                    }
                                }
                            }

                            // Must contain at least 1 spawner and 3 total target blocks inside the 3x3x3 space
                            if (hasSpawner && targetCount >= 3) {
                                Box box = new Box(x, y, z, x + 3, y + 3, z + 3);
                                found.put(box, minPos.add(1, 1, 1));
                            }
                        }
                    }
                }

                if (this.isEnabled() && blockEnabled[0]) {
                    activeStashes.clear();
                    activeStashes.putAll(found);
                }

            } catch (Exception e) {
                // Silent fail to prevent executor crashes
            } finally {
                isScanning.set(false);
            }
        });
    }

    private boolean isTargetBlock(BlockState state) {
        Block b = state.getBlock();

        if (b == Blocks.SMOOTH_BASALT || b == Blocks.CALCITE || b == Blocks.AMETHYST_BLOCK ||
                b == Blocks.LOOM || b == Blocks.FURNACE || b == Blocks.CHEST ||
                b == Blocks.SHULKER_BOX || b == Blocks.CRAFTING_TABLE ||
                b == Blocks.FLOWER_POT || b == Blocks.BARREL || b == Blocks.SPAWNER) {
            return true;
        }

        // Full cake (not eaten)
        if (b == Blocks.CAKE) {
            return state.contains(Properties.BITES) && state.get(Properties.BITES) == 0;
        }

        // Normal candles (Not dyed)
        if (b == Blocks.CANDLE) {
            return true;
        }

        return false;
    }

    private void onWorldRender(WorldRenderContext context) {
        if (!this.isEnabled() || activeStashes.isEmpty() || !blockEnabled[0]) return;
        if (mc == null || mc.player == null) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
        if (matrices == null || vcp == null) return;

        Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

        // Calculate colors dynamically based on the current config setting
        int color = blockColor[0];
        int outlineColor = (255 << 24) | (color & 0x00FFFFFF);
        int fillColor = (FILL_ALPHA << 24) | (color & 0x00FFFFFF);

        for (Box box : activeStashes.keySet()) {
            Box camBox = box.offset(-camPos.x, -camPos.y, -camPos.z);

            RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, camBox, fillColor);
            RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, camBox, outlineColor);

            if (tracers.isEnabled()) {
                Vec3d end = box.getCenter();

                org.joml.Vector3f forward = new org.joml.Vector3f(0, 0, -1);
                mc.gameRenderer.getCamera().getRotation().transform(forward);

                Vec3d start = mc.gameRenderer.getCamera().getCameraPos().add(
                        forward.x() * 0.2,
                        forward.y() * 0.2,
                        forward.z() * 0.2
                );

                float width = (float) (tracerWidth.get() / TRACER_WIDTH_SCALE);

                RenderUtils.drawTracerLine(matrices, vcp, start, end, outlineColor, width);
            }
        }
        vcp.draw();
    }
}