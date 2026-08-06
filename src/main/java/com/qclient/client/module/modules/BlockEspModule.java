package com.qclient.client.module.modules;

import com.qclient.client.client.BlockNotifierHudHook;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class BlockEspModule extends Module {

    public static final List<Block> BLOCK_LIST = new ArrayList<>();
    public static final Map<Block, Integer> BLOCK_INDEX_MAP = new HashMap<>();
    public static final String[] BLOCK_NAMES;
    public static final ItemStack[] BLOCK_ICONS;

    static {
        List<Block> blocks = new ArrayList<>();
        for (Block block : Registries.BLOCK) {
            blocks.add(block);
        }

        blocks.sort(Comparator.comparing(b -> Registries.BLOCK.getId(b).getPath()));

        List<String> names = new ArrayList<>();
        List<ItemStack> icons = new ArrayList<>();

        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            BLOCK_LIST.add(block);
            BLOCK_INDEX_MAP.put(block, i);

            String path = Registries.BLOCK.getId(block).getPath();
            String[] words = path.split("_");
            StringBuilder nameBuilder = new StringBuilder();
            for (String word : words) {
                if (nameBuilder.length() > 0) nameBuilder.append(" ");
                nameBuilder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            names.add(nameBuilder.toString());

            icons.add(new ItemStack(block));
        }

        BLOCK_NAMES = names.toArray(new String[0]);
        BLOCK_ICONS = icons.toArray(new ItemStack[0]);
    }

    public final boolean[] blockEnabled;
    public final int[] blockColor;

    public final BooleanSetting notify = new BooleanSetting("Notifier", "Shows a notification when a block is found", true, false);
    public final BooleanSetting tracers = new BooleanSetting("Tracers", "Draws lines to the blocks", true, false);
    public final NumberSetting tracerWidth = new NumberSetting("Tracer Width", "Width of the line drawn to the blocks", 20.0, 1.0, 100.0, 1.0);
    public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block selection", false, false);

    public boolean filledEnabled = true;
    public boolean outlineEnabled = true;
    public int outlineAlpha = 255;
    public int fillAlpha = 100;

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private boolean registered = false;

    // Asynchronous state control
    private final Map<BlockPos, Integer> activeBlocks = new ConcurrentHashMap<>();
    private final List<BlockPos> notifiedBlocks = new ArrayList<>();

    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final AtomicBoolean isScanning = new AtomicBoolean(false);
    private int scanTick = 0;
    private final int scanInterval = 10;

    // Hardcoded scan radius for performance stability
    private final int scanRadius = 64;

    // Scale factor used to convert the user-facing width value into the
    // pixel-ish width value glLineWidth expects. Chosen so
    // that the default of 20 maps to a visible ~2px line (glLineWidth is
    // clamped to >= 1px in RenderUtils regardless).
    private static final float TRACER_WIDTH_SCALE = 10f;

    public BlockEspModule() {
        super("Block ESP", "Highlights selected blocks and shows notifications", Category.RENDER);
        addSetting(notify);
        addSetting(tracers);
        addSetting(tracerWidth);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        for (int i = 0; i < BLOCK_NAMES.length; i++) {
            blockEnabled[i] = false;
            blockColor[i] = 0xFF00FFFF;
        }

        Integer diamondIndex = BLOCK_INDEX_MAP.get(Blocks.DIAMOND_ORE);
        if (diamondIndex != null) {
            blockEnabled[diamondIndex] = true;
        }
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::onWorldRender);
            registered = true;
        }
        activeBlocks.clear();
        scanTick = 0;
        startScan();
    }

    @Override
    public void onDisable() {
        activeBlocks.clear();
        notifiedBlocks.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            activeBlocks.clear();
            return;
        }

        if (++scanTick >= scanInterval && !isScanning.get()) {
            scanTick = 0;
            startScan();
        }

        // Process HUD notifications on the main thread
        for (Map.Entry<BlockPos, Integer> entry : activeBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            int index = entry.getValue();

            if (!notifiedBlocks.contains(pos)) {
                notifiedBlocks.add(pos);
                if (notify.get()) {
                    BlockNotifierHudHook.notify(BLOCK_ICONS[index], BLOCK_NAMES[index], pos, blockColor[index]);
                }
            }
        }

        // Clean up out-of-range or removed block notifications
        notifiedBlocks.removeIf(pos -> {
            if (!activeBlocks.containsKey(pos)) return true;
            return Math.sqrt(pos.getSquaredDistance(mc.player.getEntityPos())) > (scanRadius * 1.5);
        });
    }

    private void startScan() {
        if (mc.player == null || mc.world == null) return;
        BlockPos playerPos = mc.player.getBlockPos();
        isScanning.set(true);

        scanner.execute(() -> {
            try {
                Map<BlockPos, Integer> found = new HashMap<>();
                int chunkRadius = (scanRadius >> 4) + 2;
                int cx0 = playerPos.getX() >> 4;
                int cz0 = playerPos.getZ() >> 4;
                int radiusSq = scanRadius * scanRadius;

                for (int cx = cx0 - chunkRadius; cx <= cx0 + chunkRadius; cx++) {
                    for (int cz = cz0 - chunkRadius; cz <= cz0 + chunkRadius; cz++) {
                        if (mc.world == null || !mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;

                        WorldChunk chunk = mc.world.getChunk(cx, cz);
                        if (chunk == null) continue;

                        int startX = cx << 4;
                        int startZ = cz << 4;
                        int minY = Math.max(mc.world.getBottomY(), playerPos.getY() - scanRadius);
                        int maxY = Math.min(playerPos.getY() + scanRadius, mc.world.getBottomY() + 512);

                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                for (int y = minY; y <= maxY; y++) {
                                    BlockPos pos = new BlockPos(startX + x, y, startZ + z);
                                    if (pos.getSquaredDistance(playerPos) > radiusSq) continue;

                                    BlockState state = chunk.getBlockState(pos);
                                    int index = getIndexForBlock(state.getBlock());

                                    if (index != -1 && blockEnabled[index]) {
                                        found.put(pos, index);
                                    }
                                }
                            }
                        }
                    }
                }

                activeBlocks.clear();
                activeBlocks.putAll(found);

            } finally {
                isScanning.set(false);
            }
        });
    }

    private void onWorldRender(WorldRenderContext context) {
        if (!this.isEnabled() || activeBlocks.isEmpty()) return;
        if (mc == null || mc.player == null) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
        if (matrices == null || vcp == null) return;

        Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

        for (Map.Entry<BlockPos, Integer> entry : activeBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            int index = entry.getValue();

            int currentColor = blockColor[index];
            int fillColor = (fillAlpha << 24) | (currentColor & 0x00FFFFFF);
            int outlineColor = (outlineAlpha << 24) | (currentColor & 0x00FFFFFF);

            Box camBox = new Box(pos).offset(-camPos.x, -camPos.y, -camPos.z);

            if (filledEnabled) RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, camBox, fillColor);
            if (outlineEnabled) RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, camBox, outlineColor);

            if (tracers.isEnabled()) {
                Vec3d end = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);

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

    private int getIndexForBlock(Block block) {
        return BLOCK_INDEX_MAP.getOrDefault(block, -1);
    }
}