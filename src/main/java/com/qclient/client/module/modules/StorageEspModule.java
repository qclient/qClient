package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting; // adjust import/class to match your actual numeric setting
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class StorageEspModule extends Module {

   private final MinecraftClient mc = MinecraftClient.getInstance();
   private boolean registered = false;

   public final BooleanSetting tracersEnabled = new BooleanSetting("Tracers", "Draws lines to storage containers", true, false);
   // Scale factor used to convert the user-facing width value into the
   // small NDC-space float RenderUtils.drawTracerLine expects. Chosen so
   // that the default of 20 reproduces the previous hardcoded 0.0001f
   // exactly (20 / 200000 = 0.0001). Adjust if your renderer's scale differs.
   private static final float TRACER_WIDTH_SCALE = 200000f;
   public final NumberSetting tracerWidth = new NumberSetting("Tracer Width", "Width of the line drawn to storage containers", 20.0, 1.0, 100.0, 1.0);
   public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block colors", false, false);

   // Hardcoded settings as requested
   public boolean filledEnabled = true;
   public boolean outlineEnabled = true;
   public boolean renderEmptyShulkers = true;
   public boolean onlyFullContainers = false;

   // Block settings stored in arrays
   public final boolean[] blockEnabled;
   public final int[] blockColor;

   public static final String[] BLOCK_NAMES = new String[]{
           "Chest", "Trapped Chest", "Ender Chest", "Barrel", "Hopper",
           "Furnace", "Dispenser", "Dropper", "Jukebox",
           "Shulker White", "Shulker Orange", "Shulker Magenta", "Shulker Light Blue", "Shulker Yellow",
           "Shulker Lime", "Shulker Pink", "Shulker Gray", "Shulker Light Gray", "Shulker Cyan",
           "Shulker Purple", "Shulker Blue", "Shulker Brown", "Shulker Green", "Shulker Red", "Shulker Black"
   };

   private final Map<BlockPos, Block> storageBlocks = new ConcurrentHashMap<>();
   private final Map<BlockPos, Integer> inventoryCounts = new ConcurrentHashMap<>();
   private final ExecutorService scanner = Executors.newSingleThreadExecutor();
   private final AtomicBoolean isScanning = new AtomicBoolean(false);
   private int scanTick = 0;

   private int scanRadius = 256;
   private int scanInterval = 10;

   public StorageEspModule() {
      super("Storage ESP", "Highlights all types of storage containers through walls", Category.RENDER);
      addSetting(tracersEnabled);
      addSetting(tracerWidth);
      addSetting(configureBlocks);

      blockEnabled = new boolean[BLOCK_NAMES.length];
      blockColor = new int[BLOCK_NAMES.length];
      Arrays.fill(blockEnabled, true);

      blockColor[0] = 0xFFFFAA00; // Chest
      blockColor[1] = 0xFFFF4400; // Trapped
      blockColor[2] = 0xFFAA00FF; // Ender
      blockColor[3] = 0xFFFFCC44; // Barrel
      blockColor[4] = 0xFF8888AA; // Hopper
      blockColor[5] = 0xFFFF6644; // Furnace
      blockColor[6] = 0xFF44CC88; // Dispenser
      blockColor[7] = 0xFF44AA77; // Dropper
      blockColor[8] = 0xFFCC88FF; // Jukebox

      blockColor[9] = 0xFFFFFFFF;  // White
      blockColor[10] = 0xFFFF8800; // Orange
      blockColor[11] = 0xFFFF00FF; // Magenta
      blockColor[12] = 0xFF44BBFF; // Light Blue
      blockColor[13] = 0xFFFFFF00; // Yellow
      blockColor[14] = 0xFF88FF44; // Lime
      blockColor[15] = 0xFFFF99CC; // Pink
      blockColor[16] = 0xFF888888; // Gray
      blockColor[17] = 0xFFCCCCCC; // Light Gray
      blockColor[18] = 0xFF44CCCC; // Cyan
      blockColor[19] = 0xFFCC44CC; // Purple
      blockColor[20] = 0xFF4444FF; // Blue
      blockColor[21] = 0xFF884400; // Brown
      blockColor[22] = 0xFF44AA44; // Green
      blockColor[23] = 0xFFFF4444; // Red
      blockColor[24] = 0xFF222222; // Black
   }

   @Override
   public void onEnable() {
      if (!registered) {
         WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::render);
         registered = true;
      }
      storageBlocks.clear();
      inventoryCounts.clear();
      scanTick = 0;
      startScan();
   }

   @Override
   public void onDisable() {
      storageBlocks.clear();
      inventoryCounts.clear();
   }

   @Override
   public void onTick() {
      if (mc.player == null || mc.world == null) {
         storageBlocks.clear();
         inventoryCounts.clear();
         return;
      }

      if (++scanTick >= scanInterval && !isScanning.get()) {
         scanTick = 0;
         startScan();
      }
   }

   private void startScan() {
      if (mc.player == null || mc.world == null) return;
      BlockPos playerPos = mc.player.getBlockPos();
      isScanning.set(true);

      scanner.execute(() -> {
         try {
            Map<BlockPos, Block> found = new HashMap<>();
            Map<BlockPos, Integer> counts = new HashMap<>();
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
                     if (!isStorageBlock(block)) continue;

                     found.put(pos, block);

                     if (be instanceof ChestBlockEntity) {
                        ChestBlockEntity chest = (ChestBlockEntity) be;
                        int nonEmpty = 0;
                        for (int i = 0; i < chest.size(); i++) {
                           if (!chest.getStack(i).isEmpty()) nonEmpty++;
                        }
                        if (nonEmpty > 0) counts.put(pos, nonEmpty);
                     } else if (be instanceof BarrelBlockEntity) {
                        BarrelBlockEntity barrel = (BarrelBlockEntity) be;
                        int nonEmpty = 0;
                        for (int i = 0; i < barrel.size(); i++) {
                           if (!barrel.getStack(i).isEmpty()) nonEmpty++;
                        }
                        if (nonEmpty > 0) counts.put(pos, nonEmpty);
                     } else if (be instanceof ShulkerBoxBlockEntity) {
                        ShulkerBoxBlockEntity shulker = (ShulkerBoxBlockEntity) be;
                        int nonEmpty = 0;
                        for (int i = 0; i < shulker.size(); i++) {
                           if (!shulker.getStack(i).isEmpty()) nonEmpty++;
                        }
                        if (nonEmpty > 0) counts.put(pos, nonEmpty);
                     }
                  }
               }
            }

            if (onlyFullContainers) {
               Map<BlockPos, Block> filtered = new HashMap<>();
               for (BlockPos pos : counts.keySet()) {
                  if (found.containsKey(pos)) {
                     filtered.put(pos, found.get(pos));
                  }
               }
               storageBlocks.clear();
               storageBlocks.putAll(filtered);
            } else {
               storageBlocks.clear();
               storageBlocks.putAll(found);
            }

            inventoryCounts.clear();
            inventoryCounts.putAll(counts);

         } finally {
            isScanning.set(false);
         }
      });
   }

   private int getShulkerIndex(DyeColor color) {
      if (color == null) return 9; // Default to white
      switch(color) {
         case WHITE: return 9;
         case ORANGE: return 10;
         case MAGENTA: return 11;
         case LIGHT_BLUE: return 12;
         case YELLOW: return 13;
         case LIME: return 14;
         case PINK: return 15;
         case GRAY: return 16;
         case LIGHT_GRAY: return 17;
         case CYAN: return 18;
         case PURPLE: return 19;
         case BLUE: return 20;
         case BROWN: return 21;
         case GREEN: return 22;
         case RED: return 23;
         case BLACK: return 24;
         default: return 9;
      }
   }

   private boolean isStorageBlock(Block block) {
      if (block instanceof ChestBlock) return blockEnabled[0];
      if (block instanceof TrappedChestBlock) return blockEnabled[1];
      if (block instanceof EnderChestBlock) return blockEnabled[2];
      if (block instanceof BarrelBlock) return blockEnabled[3];
      if (block instanceof HopperBlock) return blockEnabled[4];
      if (block instanceof FurnaceBlock || block instanceof BlastFurnaceBlock || block instanceof SmokerBlock) return blockEnabled[5];
      if (block instanceof DispenserBlock) return blockEnabled[6];
      if (block instanceof DropperBlock) return blockEnabled[7];
      if (block instanceof JukeboxBlock) return blockEnabled[8];
      if (block instanceof ShulkerBoxBlock) {
         DyeColor dye = ((ShulkerBoxBlock) block).getColor();
         return blockEnabled[getShulkerIndex(dye)];
      }
      return false;
   }

   private int getBaseColor(Block block) {
      if (block instanceof ChestBlock) return blockColor[0];
      if (block instanceof TrappedChestBlock) return blockColor[1];
      if (block instanceof EnderChestBlock) return blockColor[2];
      if (block instanceof BarrelBlock) return blockColor[3];
      if (block instanceof HopperBlock) return blockColor[4];
      if (block instanceof FurnaceBlock || block instanceof BlastFurnaceBlock || block instanceof SmokerBlock) return blockColor[5];
      if (block instanceof DispenserBlock) return blockColor[6];
      if (block instanceof DropperBlock) return blockColor[7];
      if (block instanceof JukeboxBlock) return blockColor[8];
      if (block instanceof ShulkerBoxBlock) {
         DyeColor dye = ((ShulkerBoxBlock) block).getColor();
         return blockColor[getShulkerIndex(dye)];
      }
      return 0xFFFFFFFF;
   }

   private void render(WorldRenderContext context) {
      if (!this.isEnabled()) return;
      if (mc.player == null || mc.world == null || storageBlocks.isEmpty()) return;

      MatrixStack matrices = context.matrices();
      VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
      if (matrices == null || vcp == null) return;

      Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

      for (Map.Entry<BlockPos, Block> entry : storageBlocks.entrySet()) {
         BlockPos pos = entry.getKey();
         Block block = entry.getValue();

         if (block instanceof ShulkerBoxBlock && !renderEmptyShulkers) {
            BlockEntity be = mc.world.getBlockEntity(pos);
            if (be instanceof ShulkerBoxBlockEntity) {
               ShulkerBoxBlockEntity shulker = (ShulkerBoxBlockEntity) be;
               boolean hasItems = false;
               for (int i = 0; i < shulker.size(); i++) {
                  if (!shulker.getStack(i).isEmpty()) {
                     hasItems = true;
                     break;
                  }
               }
               if (!hasItems) continue;
            }
         }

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

         int color = renderBox(matrices, vcp, camBox, block, pos);

         if (tracersEnabled.get()) {
            Vec3d end = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            org.joml.Vector3f forward = new org.joml.Vector3f(0, 0, -1);
            mc.gameRenderer.getCamera().getRotation().transform(forward);
            Vec3d start = mc.gameRenderer.getCamera().getCameraPos().add(forward.x() * 0.2, forward.y() * 0.2, forward.z() * 0.2);

            float width = (float) (tracerWidth.get() / TRACER_WIDTH_SCALE);
            RenderUtils.drawTracerLine(matrices, vcp, start, end, color, width);
         }
      }
      vcp.draw();
   }

   private int renderBox(MatrixStack matrices, VertexConsumerProvider.Immediate vcp, Box camBox, Block block, BlockPos pos) {
      int base = getBaseColor(block);

      if (inventoryCounts.containsKey(pos)) {
         int count = inventoryCounts.getOrDefault(pos, 0);
         if (count > 0) {
            float brightness = Math.min(1.0f, 0.5f + (count / 27.0f) * 0.5f);
            int r = (int)(((base >> 16) & 0xFF) * brightness);
            int g = (int)(((base >> 8) & 0xFF) * brightness);
            int b = (int)((base & 0xFF) * brightness);
            base = (base & 0xFF000000) | (r << 16) | (g << 8) | b;
         } else {
            base = (base & 0xFF000000) | 0x444444;
         }
      }

      int fillAlpha = 120;
      int outlineAlpha = 255;

      int fillColor = (fillAlpha << 24) | (base & 0x00FFFFFF);
      int outlineColor = (outlineAlpha << 24) | (base & 0x00FFFFFF);

      if (filledEnabled) {
         RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, camBox, fillColor);
      }
      if (outlineEnabled) {
         RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, camBox, outlineColor);
      }

      return outlineColor;
   }
}