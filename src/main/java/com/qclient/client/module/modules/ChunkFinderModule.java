// ============================================================
// FILE: ChunkFinderModule.java - WITH TRACERS CHECKBOX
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
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class ChunkFinderModule extends Module {

   private final MinecraftClient mc = MinecraftClient.getInstance();
   private boolean registered = false;

   // ========== PERFORMANCE TUNING ==========
   private static final int SCAN_RADIUS = 10;
   private static final int SCAN_INTERVAL_TICKS = 20;
   private static final int MAX_BLOCKS_TO_SCAN_PER_CHUNK = 16000;
   private static final int MIN_CHESTS = 6;
   private static final int MIN_PLAYER_BLOCKS = 5;
   private static final int MIN_TUNNEL_BLOCKS = 4;
   private static final int MIN_CLUSTER_COUNT = 3;
   private static final int HOLOGRAPHIC_Y = 62;
   private static final double HOLOGRAPHIC_HEIGHT = 0.1;

   private static final int FILL_ALPHA = 80;

   private static final Set<Block> PLAYER_BLOCKS = new HashSet<>();
   private static final Set<Block> CHEST_BLOCKS = new HashSet<>();
   private static final Set<Block> TUNNEL_BLOCKS = new HashSet<>();

   static {
      // Building blocks
      PLAYER_BLOCKS.add(Blocks.CHERRY_PLANKS);
      PLAYER_BLOCKS.add(Blocks.CRIMSON_PLANKS);
      PLAYER_BLOCKS.add(Blocks.WARPED_PLANKS);
      PLAYER_BLOCKS.add(Blocks.CRIMSON_STEM);
      PLAYER_BLOCKS.add(Blocks.WARPED_STEM);
      PLAYER_BLOCKS.add(Blocks.SMOOTH_STONE);
      PLAYER_BLOCKS.add(Blocks.STONE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.MOSSY_STONE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.CRACKED_STONE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.CHISELED_STONE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.POLISHED_GRANITE);
      PLAYER_BLOCKS.add(Blocks.POLISHED_DIORITE);
      PLAYER_BLOCKS.add(Blocks.POLISHED_ANDESITE);
      PLAYER_BLOCKS.add(Blocks.POLISHED_DEEPSLATE);
      PLAYER_BLOCKS.add(Blocks.DEEPSLATE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.CRACKED_DEEPSLATE_BRICKS);
      PLAYER_BLOCKS.add(Blocks.CHISELED_DEEPSLATE);
      PLAYER_BLOCKS.add(Blocks.DEEPSLATE_TILES);

      // Functional blocks
      PLAYER_BLOCKS.add(Blocks.CRAFTING_TABLE);
      PLAYER_BLOCKS.add(Blocks.FURNACE);
      PLAYER_BLOCKS.add(Blocks.BLAST_FURNACE);
      PLAYER_BLOCKS.add(Blocks.SMOKER);
      PLAYER_BLOCKS.add(Blocks.BOOKSHELF);
      PLAYER_BLOCKS.add(Blocks.ENCHANTING_TABLE);
      PLAYER_BLOCKS.add(Blocks.ANVIL);
      PLAYER_BLOCKS.add(Blocks.CHIPPED_ANVIL);
      PLAYER_BLOCKS.add(Blocks.DAMAGED_ANVIL);
      PLAYER_BLOCKS.add(Blocks.BREWING_STAND);
      PLAYER_BLOCKS.add(Blocks.CAULDRON);
      PLAYER_BLOCKS.add(Blocks.BARREL);
      PLAYER_BLOCKS.add(Blocks.LECTERN);
      PLAYER_BLOCKS.add(Blocks.LOOM);
      PLAYER_BLOCKS.add(Blocks.STONECUTTER);
      PLAYER_BLOCKS.add(Blocks.GRINDSTONE);
      PLAYER_BLOCKS.add(Blocks.JUKEBOX);
      PLAYER_BLOCKS.add(Blocks.NOTE_BLOCK);

      // Redstone
      PLAYER_BLOCKS.add(Blocks.PISTON);
      PLAYER_BLOCKS.add(Blocks.STICKY_PISTON);
      PLAYER_BLOCKS.add(Blocks.DISPENSER);
      PLAYER_BLOCKS.add(Blocks.DROPPER);
      PLAYER_BLOCKS.add(Blocks.OBSERVER);
      PLAYER_BLOCKS.add(Blocks.REPEATER);
      PLAYER_BLOCKS.add(Blocks.COMPARATOR);

      CHEST_BLOCKS.add(Blocks.CHEST);
      CHEST_BLOCKS.add(Blocks.TRAPPED_CHEST);

      // Shulkers
      PLAYER_BLOCKS.add(Blocks.SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.WHITE_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.ORANGE_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.MAGENTA_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.LIGHT_BLUE_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.YELLOW_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.LIME_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.PINK_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.GRAY_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.LIGHT_GRAY_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.CYAN_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.PURPLE_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.BLUE_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.BROWN_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.GREEN_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.RED_SHULKER_BOX);
      PLAYER_BLOCKS.add(Blocks.BLACK_SHULKER_BOX);

      // Tunnel blocks - cobblestone, cobbled deepslate, and endstone tunnels
      TUNNEL_BLOCKS.add(Blocks.COBBLESTONE);
      TUNNEL_BLOCKS.add(Blocks.COBBLED_DEEPSLATE);
      TUNNEL_BLOCKS.add(Blocks.END_STONE);
   }

   private final Map<ChunkPos, BlockPos> suspiciousChunks = new ConcurrentHashMap<>();
   private final Map<ChunkPos, Long> chunkCacheTime = new ConcurrentHashMap<>();
   private static final long CACHE_DURATION_MS = 30000;
   private volatile ExecutorService scanner;
   private final AtomicBoolean isScanning = new AtomicBoolean(false);
   private int scanTick = 0;
   private final AtomicLong lastScanTime = new AtomicLong(0);

   public final BooleanSetting tracersEnabled = new BooleanSetting("Tracers", "Draws lines to highlighted chunks", true, false);
   public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit block colors", false, false);

   // Block settings stored in arrays to match configuration architecture
   public final boolean[] blockEnabled;
   public final int[] blockColor;

   public static final String[] BLOCK_NAMES = new String[]{"Suspicious Chunk"};

   public ChunkFinderModule() {
      super("Chunk Finder", "Highlights chunks containing player structures", Category.RENDER);
      addSetting(tracersEnabled);
      addSetting(configureBlocks);

      blockEnabled = new boolean[BLOCK_NAMES.length];
      blockColor = new int[BLOCK_NAMES.length];

      blockEnabled[0] = true;
      blockColor[0] = 0xFFBD2A36; // Default color #bd2a36
   }

   @Override
   public void onEnable() {
      if (!registered) {
         WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::render);
         registered = true;
      }
      if (scanner == null || scanner.isShutdown()) {
         scanner = Executors.newSingleThreadExecutor();
      }
      suspiciousChunks.clear();
      chunkCacheTime.clear();
      scanTick = 0;
      startScan();
   }

   @Override
   public void onDisable() {
      suspiciousChunks.clear();
      chunkCacheTime.clear();
      isScanning.set(false);
   }

   @Override
   public void onTick() {
      if (mc.player == null || mc.world == null) {
         suspiciousChunks.clear();
         return;
      }

      if (!blockEnabled[0]) {
         suspiciousChunks.clear();
         return;
      }

      if (++scanTick >= SCAN_INTERVAL_TICKS && !isScanning.get()) {
         scanTick = 0;
         long now = System.currentTimeMillis();
         if (now - lastScanTime.get() > 5000) {
            startScan();
         }
      }
   }

   private void startScan() {
      if (mc.player == null || mc.world == null || !blockEnabled[0]) return;
      if (scanner == null || scanner.isShutdown()) {
         scanner = Executors.newSingleThreadExecutor();
      }
      if (!isScanning.compareAndSet(false, true)) return;

      lastScanTime.set(System.currentTimeMillis());

      scanner.execute(() -> {
         try {
            World world = mc.world;
            if (world == null) return;

            BlockPos playerPos = mc.player.getBlockPos();
            int playerChunkX = playerPos.getX() >> 4;
            int playerChunkZ = playerPos.getZ() >> 4;

            Map<ChunkPos, BlockPos> found = new HashMap<>();
            long now = System.currentTimeMillis();

            for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
               for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                  int chunkX = playerChunkX + dx;
                  int chunkZ = playerChunkZ + dz;
                  ChunkPos chunkPos = new ChunkPos(chunkX, chunkZ);

                  Long cachedTime = chunkCacheTime.get(chunkPos);
                  if (cachedTime != null && (now - cachedTime) < CACHE_DURATION_MS) {
                     if (suspiciousChunks.containsKey(chunkPos)) {
                        found.put(chunkPos, suspiciousChunks.get(chunkPos));
                     }
                     continue;
                  }

                  if (!world.getChunkManager().isChunkLoaded(chunkX, chunkZ)) {
                     continue;
                  }

                  WorldChunk chunk = world.getChunk(chunkX, chunkZ);
                  if (chunk == null) continue;

                  BlockPos hit = findSuspiciousBlock(chunk, chunkPos);

                  if (hit != null && isSuspiciousChunk(chunk, chunkPos)) {
                     found.put(chunkPos, hit);
                     chunkCacheTime.put(chunkPos, now);
                  } else {
                     chunkCacheTime.put(chunkPos, now);
                     suspiciousChunks.remove(chunkPos);
                  }
               }
            }

            if (this.isEnabled()) {
               suspiciousChunks.clear();
               suspiciousChunks.putAll(found);
            }

         } catch (Exception e) {
            // Silent fail
         } finally {
            isScanning.set(false);
         }
      });
   }

   private boolean isSuspiciousChunk(WorldChunk chunk, ChunkPos chunkPos) {
      int chestCount = 0;
      List<BlockPos> playerBlocks = new ArrayList<>();
      Map<Block, List<BlockPos>> tunnelBlocksByType = new HashMap<>();
      int amethystClusterCount = 0;
      int blocksScanned = 0;

      int minY = chunk.getBottomY(); // Scan down to lowest point (for modern Minecraft depths)
      int maxY = 64;

      for (int x = 0; x < 16 && blocksScanned < MAX_BLOCKS_TO_SCAN_PER_CHUNK; x++) {
         for (int z = 0; z < 16 && blocksScanned < MAX_BLOCKS_TO_SCAN_PER_CHUNK; z++) {
            for (int y = minY; y < maxY && blocksScanned < MAX_BLOCKS_TO_SCAN_PER_CHUNK; y++) {
               BlockPos pos = new BlockPos(chunkPos.x * 16 + x, y, chunkPos.z * 16 + z);
               Block block = chunk.getBlockState(pos).getBlock();
               blocksScanned++;

               // Instantly skip chunk if mossy cobblestone is detected (natural spawner dungeons)
               if (block == Blocks.MOSSY_COBBLESTONE) {
                  return false;
               }

               // Check for chests underground
               if (CHEST_BLOCKS.contains(block) && y < 60) {
                  chestCount++;
                  if (chestCount >= MIN_CHESTS) {
                     return true;
                  }
               }

               // Check for player-placed blocks underground
               if (PLAYER_BLOCKS.contains(block) && y < 60) {
                  playerBlocks.add(pos);
                  if (playerBlocks.size() >= MIN_PLAYER_BLOCKS && hasStraightLineFast(playerBlocks)) {
                     return true;
                  }
               }

               // Check for tunnel blocks (cobblestone, cobbled deepslate, endstone) - check per type
               if (TUNNEL_BLOCKS.contains(block) && y < 60) {
                  tunnelBlocksByType.computeIfAbsent(block, k -> new ArrayList<>()).add(pos);

                  // Check this block type for tunnel pattern
                  List<BlockPos> typeBlocks = tunnelBlocksByType.get(block);
                  if (typeBlocks.size() >= MIN_TUNNEL_BLOCKS
                          && hasTunnelPattern(typeBlocks)
                          && !hasAirTunnelNearby(typeBlocks, chunk)) {

                     return true;
                  }
               }

               // Check for fully grown amethyst clusters
               if (block == Blocks.AMETHYST_CLUSTER) {
                  amethystClusterCount++;
                  if (amethystClusterCount >= MIN_CLUSTER_COUNT) {
                     return true;
                  }
               }
            }
         }
      }

      return false;
   }

   private BlockPos findSuspiciousBlock(WorldChunk chunk, ChunkPos chunkPos) {
      Map<String, List<BlockPos>> columns = new HashMap<>();
      int minY = chunk.getBottomY(); // Scan down to lowest point (for modern Minecraft depths)

      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            for (int y = minY; y < 63; y++) {

               BlockPos pos = new BlockPos(
                       chunkPos.x * 16 + x,
                       y,
                       chunkPos.z * 16 + z
               );

               Block block = chunk.getBlockState(pos).getBlock();

               // Instantly skip chunk if mossy cobblestone is detected (natural spawner dungeons)
               if (block == Blocks.MOSSY_COBBLESTONE) {
                  return null;
               }

               if (TUNNEL_BLOCKS.contains(block)) {

                  String key = x + "," + z;

                  columns.computeIfAbsent(key, k -> new ArrayList<>())
                          .add(pos);
               }
            }
         }
      }

      for (List<BlockPos> column : columns.values()) {

         if (column.size() >= MIN_TUNNEL_BLOCKS) {

            column.sort(Comparator.comparingInt(BlockPos::getY));

            if (hasTunnelPattern(column)
                    && !hasAirTunnelNearby(column, chunk)) {

               return column.get(column.size() / 2);
            }
         }
      }

      return null;
   }

   private boolean hasStraightLineFast(List<BlockPos> positions) {
      if (positions.size() < MIN_PLAYER_BLOCKS) return false;

      Map<Integer, Integer> xCount = new HashMap<>();
      Map<Integer, Integer> zCount = new HashMap<>();
      Map<String, Integer> xzCount = new HashMap<>();

      for (BlockPos pos : positions) {
         xCount.merge(pos.getX(), 1, Integer::sum);
         zCount.merge(pos.getZ(), 1, Integer::sum);
         xzCount.merge(pos.getX() + "," + pos.getZ(), 1, Integer::sum);
      }

      for (int count : xCount.values()) {
         if (count >= MIN_PLAYER_BLOCKS) return true;
      }
      for (int count : zCount.values()) {
         if (count >= MIN_PLAYER_BLOCKS) return true;
      }
      for (int count : xzCount.values()) {
         if (count >= MIN_PLAYER_BLOCKS) return true;
      }

      return false;
   }

   private boolean hasTunnelPattern(List<BlockPos> positions) {
      if (positions.size() < MIN_TUNNEL_BLOCKS) return false;

      // Only check vertical shafts (same X/Z, different Y)
      Map<String, List<BlockPos>> vertical = new HashMap<>();

      for (BlockPos pos : positions) {
         String key = pos.getX() + "," + pos.getZ();
         vertical.computeIfAbsent(key, k -> new ArrayList<>()).add(pos);
      }

      for (List<BlockPos> column : vertical.values()) {

         if (column.size() < MIN_TUNNEL_BLOCKS)
            continue;

         column.sort(Comparator.comparingInt(BlockPos::getY));

         int consecutive = 1;

         for (int i = 1; i < column.size(); i++) {

            int previousY = column.get(i - 1).getY();
            int currentY = column.get(i).getY();

            int diff = currentY - previousY;

            // allow small gaps
            if (diff >= 1 && diff <= 3) {

               consecutive++;

               if (consecutive >= MIN_TUNNEL_BLOCKS)
                  return true;

            } else {
               consecutive = 1;
            }
         }
      }

      return false;
   }

   private boolean hasAirTunnelNearby(List<BlockPos> positions, WorldChunk chunk) {

      for (BlockPos pos : positions) {

         // Check the vertical space inside the tunnel
         for (int y = pos.getY(); y >= 0; y--) {

            BlockPos check = new BlockPos(
                    pos.getX(),
                    y,
                    pos.getZ()
            );

            Block block = chunk.getBlockState(check).getBlock();

            if (block == Blocks.AIR) {

               int airCount = 0;

               // count vertical air column
               for (int yy = y; yy >= 0; yy--) {

                  BlockPos airCheck = new BlockPos(
                          pos.getX(),
                          yy,
                          pos.getZ()
                  );

                  if (chunk.getBlockState(airCheck).getBlock() == Blocks.AIR) {
                     airCount++;
                  } else {
                     break;
                  }
               }

               // Ignore 1x1 and 1x3 vertical air shafts
               if (airCount >= 3) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void render(WorldRenderContext context) {
      if (!this.isEnabled()) return;
      if (mc.player == null || mc.world == null || suspiciousChunks.isEmpty() || !blockEnabled[0]) return;

      MatrixStack matrices = context.matrices();
      VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
      if (matrices == null || vcp == null) return;

      Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();

      int color = blockColor[0];
      int fillColor = (FILL_ALPHA << 24) | (color & 0x00FFFFFF);

      for (ChunkPos chunkPos : suspiciousChunks.keySet()) {
         int minX = chunkPos.x * 16;
         int minZ = chunkPos.z * 16;
         int maxX = minX + 16;
         int maxZ = minZ + 16;

         Box holographicBox = new Box(
                 minX,
                 HOLOGRAPHIC_Y - HOLOGRAPHIC_HEIGHT / 2,
                 minZ,
                 maxX,
                 HOLOGRAPHIC_Y + HOLOGRAPHIC_HEIGHT / 2,
                 maxZ
         ).offset(-camPos.x, -camPos.y, -camPos.z);

         RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, holographicBox, fillColor);

         // Draw Tracer
         if (tracersEnabled.isEnabled()) {

            // Aim at the center of the holographic box rather than the
            // specific block that triggered the detection
            Vec3d end = new Vec3d(
                    minX + 8.0,
                    HOLOGRAPHIC_Y,
                    minZ + 8.0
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

            RenderUtils.drawTracerLine(
                    matrices,
                    vcp,
                    start,
                    end,
                    (255 << 24) | (color & 0x00FFFFFF),
                    0.0001f
            );
         }
      }

      vcp.draw();
   }
}