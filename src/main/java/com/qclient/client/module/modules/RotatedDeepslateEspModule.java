package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.util.RenderUtils;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;


public class RotatedDeepslateEspModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();

    private final Map<Long, List<BlockPos>> rotatedBlocks = new java.util.concurrent.ConcurrentHashMap<>();

    private boolean registered = false;

    private int timer = 0;

    private static final int SCAN_DELAY = 20;
    private static final int FILL_ALPHA = 80;

    // Scale factor used to convert the user-facing width value into the
    // pixel-ish width value glLineWidth expects. Chosen so
    // that the default of 20 maps to a visible ~2px line (glLineWidth is
    // clamped to >= 1px in RenderUtils regardless).
    private static final float TRACER_WIDTH_SCALE = 10f;


    public final BooleanSetting checkAboveZero =
            new BooleanSetting(
                    "Check Above Y 0",
                    "Also scans rotated deepslate above Y=0",
                    false,
                    false
            );

    public final BooleanSetting tracers =
            new BooleanSetting(
                    "Tracers",
                    "Draw lines to rotated deepslate",
                    true,
                    false
            );

    public final NumberSetting tracerWidth =
            new NumberSetting(
                    "Tracer Width",
                    "Width of the line drawn to rotated deepslate",
                    20.0,
                    1.0,
                    100.0,
                    1.0
            );

    public final BooleanSetting configureBlocks =
            new BooleanSetting(
                    "Configure",
                    "Open menu to edit block colors",
                    false,
                    false
            );

    // Block settings stored in arrays to match configuration architecture
    public final boolean[] blockEnabled;
    public final int[] blockColor;

    public static final String[] BLOCK_NAMES = new String[]{"Rotated Deepslate"};


    public RotatedDeepslateEspModule() {
        super(
                "Rotated ESP",
                "Highlights rotated deepslate",
                Category.RENDER

        );
        addSetting(checkAboveZero);
        addSetting(tracers);
        addSetting(tracerWidth);
        addSetting(configureBlocks);

        blockEnabled = new boolean[BLOCK_NAMES.length];
        blockColor = new int[BLOCK_NAMES.length];

        blockEnabled[0] = true;
        blockColor[0] = 0xFF6600FF; // Default color #6600ff
    }


    @Override
    public void onEnable() {

        if (!registered) {

            WorldRenderEvents.BEFORE_TRANSLUCENT.register(
                    this::render
            );

            registered = true;
        }

        rotatedBlocks.clear();
        timer = 0;
    }


    @Override
    public void onDisable() {
        rotatedBlocks.clear();
    }



    @Override
    public void onTick() {

        if (mc.player == null || mc.world == null)
            return;

        if (!blockEnabled[0]) {
            rotatedBlocks.clear();
            return;
        }


        if (++timer < SCAN_DELAY)
            return;


        timer = 0;


        rotatedBlocks.clear();


        int playerY = mc.player.getBlockY();

        int radius;
        int minY;
        int maxY;

        if (checkAboveZero.isEnabled()) {

            // Check overworld height
            radius = 128;
            minY = 0;
            maxY = 160;

        } else {

            // Only check deepslate layer
            radius = 32;
            minY = -63;
            maxY = 0;
        }


        int centerX =
                mc.player.getBlockPos().getX() >> 4;

        int centerZ =
                mc.player.getBlockPos().getZ() >> 4;


        int chunkRadius =
                (radius / 16) + 1;


        for (int cx = centerX - chunkRadius;
             cx <= centerX + chunkRadius;
             cx++) {


            for (int cz = centerZ - chunkRadius;
                 cz <= centerZ + chunkRadius;
                 cz++) {


                if (!mc.world.getChunkManager()
                        .isChunkLoaded(cx, cz))
                    continue;


                scanChunk(cx, cz, minY, maxY);
            }
        }
    }



    private void scanChunk(int cx, int cz, int minY, int maxY) {

        if (mc.world == null)
            return;

        WorldChunk chunk = mc.world.getChunk(cx, cz);

        List<BlockPos> found = new ArrayList<>();

        int startX = cx << 4;
        int startZ = cz << 4;



        for (int x = 0; x < 16; x++) {

            for (int z = 0; z < 16; z++) {

                for (int y = minY; y < maxY; y++) {


                    BlockPos pos =
                            new BlockPos(
                                    startX + x,
                                    y,
                                    startZ + z
                            );


                    BlockState state =
                            chunk.getBlockState(pos);



                    if (isRotatedDeepslate(state)) {

                        found.add(pos);
                    }
                }
            }
        }



        if (!found.isEmpty()) {

            rotatedBlocks.put(
                    ChunkPos.toLong(cx, cz),
                    found
            );
        }
    }





    private boolean isRotatedDeepslate(BlockState state) {


        if (!state.isOf(Blocks.DEEPSLATE))
            return false;


        if (!state.contains(Properties.AXIS))
            return false;


        return state.get(Properties.AXIS)
                != Direction.Axis.Y;
    }







    private void render(WorldRenderContext context) {


        if (!isEnabled())
            return;


        if (mc.player == null ||
                mc.world == null ||
                !blockEnabled[0])
            return;


        MatrixStack matrices =
                context.matrices();


        VertexConsumerProvider.Immediate consumers =
                (VertexConsumerProvider.Immediate)
                        context.consumers();


        if (matrices == null ||
                consumers == null)
            return;



        Vec3d camera =
                context.gameRenderer().getCamera().getCameraPos();



        int color =
                blockColor[0];



        for (List<BlockPos> list :
                rotatedBlocks.values()) {


            for (BlockPos pos : list) {


                double x =
                        pos.getX() - camera.x;

                double y =
                        pos.getY() - camera.y;

                double z =
                        pos.getZ() - camera.z;



                Box box =
                        new Box(
                                x,
                                y,
                                z,
                                x + 1,
                                y + 1,
                                z + 1
                        );



                RenderUtils.drawFilledBoxSeeThrough(
                        matrices,
                        consumers,
                        box,
                        (FILL_ALPHA << 24) | (color & 0x00FFFFFF)
                );



                RenderUtils.drawOutlineBoxSeeThrough(
                        matrices,
                        consumers,
                        box,
                        (255 << 24) | (color & 0x00FFFFFF)
                );



                if (tracers.isEnabled()) {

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
                            consumers,
                            start,
                            end,
                            (255 << 24) | (color & 0x00FFFFFF),
                            width
                    );
                }
            }
        }


        consumers.draw();
    }
}