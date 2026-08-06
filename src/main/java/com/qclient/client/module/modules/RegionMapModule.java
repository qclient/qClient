package com.qclient.client.module.modules;

import com.qclient.client.QClient;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Map;

public class RegionMapModule extends Module {

    // Hardcoded defaults – scaled to 85%
    private static final int CELL_SIZE = 17; // 20 * 0.85
    private static final boolean SHOW_PLAYER = true;
    private static final boolean DRAW_GRID = true;
    private static final float TEXT_SCALE = 0.8f; // 80% of original font size

    private final RegionDataStore dataStore = new RegionDataStore();
    private boolean registered = false;

    private int posX = -1;
    private int posY = 10;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    public RegionMapModule() {
        super("Region Map", "Displays region mapping info.", Category.DONUT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Region Map", -1, 10);
        posX = pos[0];
        posY = pos[1];

        if (!registered) {
            HudRenderCallback.EVENT.register((context, tickCounter) -> {
                if (this.isEnabled() && MinecraftClient.getInstance().player != null) {
                    renderMap(context, tickCounter);
                }
            });
            registered = true;
        }

        super.onEnable();
    }

    private void savePosition() {
        QClient.getInstance().getGuiManager().setHudPosition("Region Map", posX, posY);
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }

    private void renderMap(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        // Hide ONLY when ClickGuiScreen (right-shift menu) is open – same as CompassHudModule
        if (mc.player == null || mc.world == null || mc.currentScreen instanceof ClickGuiScreen) return;

        double pX = mc.player.getX();
        double pZ = mc.player.getZ();

        int cS = CELL_SIZE;
        int totalSize = 9 * cS;

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();


        if (posX == -1) {
            posX = screenWidth - totalSize - 10;
        }


        handleDragging(screenWidth, screenHeight);


        int mX = posX;
        int mY = posY;

        drawFrame(context, mX, mY, totalSize, totalSize);
        drawCells(context, mX, mY, cS, pX, pZ, mc.textRenderer);

        if (SHOW_PLAYER) {
            drawPointer(context, mX, mY, cS, pX, pZ);
        }

        drawOverlayText(context, mX, mY, totalSize, pX, pZ, mc.textRenderer);
    }

    private void drawFrame(DrawContext context, int x, int y, int w, int h) {
        int bgColor = 0xA00F0F0F;
        context.fill(x - 4, y - 4, x + w + 4, y + h + 4, bgColor);
    }

    private void drawCells(DrawContext context, int x, int y, int s, double px, double pz, TextRenderer textRenderer) {
        int[] playerGrid = dataStore.worldToGrid(px, pz);

        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                RegionEntry entry = dataStore.getEntry(r, c);
                if (entry == null) continue;

                int cx = x + c * s;
                int cy = y + r * s;
                int color = (dataStore.typeColors[entry.type] & 0x00FFFFFF) | 0xFF000000;
                context.fill(cx + 1, cy + 1, cx + s - 1, cy + s - 1, color);

                if (DRAW_GRID && c == playerGrid[0] && r == playerGrid[1]) {
                    int focusColor = 0xFFFFFFFF;
                    context.fill(cx, cy, cx + s, cy + 1, focusColor);
                    context.fill(cx, cy + s - 1, cx + s, cy + s, focusColor);
                    context.fill(cx, cy, cx + 1, cy + s, focusColor);
                    context.fill(cx + s - 1, cy, cx + s, cy + s, focusColor);
                }

                // Draw region ID with TEXT_SCALE (80%) using matrix operations
                String id = String.valueOf(entry.id);
                var matrices = context.getMatrices();
                matrices.pushMatrix();
                float tx = cx + (s - textRenderer.getWidth(id) * TEXT_SCALE) / 2f;
                float ty = cy + (s - 9f * TEXT_SCALE) / 2f;
                matrices.translate(tx, ty);
                matrices.scale(TEXT_SCALE, TEXT_SCALE);
                context.drawText(textRenderer, id, 0, 0, 0xFFFFFFFF, false);
                matrices.popMatrix();
            }
        }
    }

    private void handleDragging(int width, int height) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;


        double mouseX = MinecraftClient.getInstance().mouse.getX()
                * width / MinecraftClient.getInstance().getWindow().getWidth();

        double mouseY = MinecraftClient.getInstance().mouse.getY()
                * height / MinecraftClient.getInstance().getWindow().getHeight();


        int totalSize = 9 * CELL_SIZE;


        boolean inside =
                mouseX >= posX &&
                        mouseX <= posX + totalSize &&
                        mouseY >= posY &&
                        mouseY <= posY + totalSize;


        boolean leftDown =
                GLFW.glfwGetMouseButton(
                        MinecraftClient.getInstance().getWindow().getHandle(),
                        GLFW.GLFW_MOUSE_BUTTON_LEFT
                ) == GLFW.GLFW_PRESS;


        if (leftDown && inside && !dragging && !GuiManager.isHudDragLocked()) {
            dragging = true;
            GuiManager.setHudDragLock(true);
            dragOffsetX = (int) mouseX - posX;
            dragOffsetY = (int) mouseY - posY;
        }

        if (!leftDown) {
            if (dragging) {
                savePosition();
                GuiManager.setHudDragLock(false);
            }
            dragging = false;
        }


        if (dragging) {
            posX = (int) mouseX - dragOffsetX;
            posY = (int) mouseY - dragOffsetY;


            posX = MathHelper.clamp(
                    posX,
                    0,
                    width - totalSize
            );

            posY = MathHelper.clamp(
                    posY,
                    0,
                    height - totalSize
            );
        }
    }

    private void drawPointer(DrawContext context, int x, int y, int s, double px, double pz) {
        int[] grid = dataStore.worldToGrid(px, pz);
        if (grid[0] < 0 || grid[0] >= 9 || grid[1] < 0 || grid[1] >= 9) return;

        double[] cellPos = dataStore.worldToCellInternal(px, pz);
        double centerX = (double) (x + grid[0] * s) + cellPos[0] * s;
        double centerY = (double) (y + grid[1] * s) + cellPos[1] * s;

        // Fixed up-facing marker
        MinecraftClient mc = MinecraftClient.getInstance();
        Text tri = Text.literal("\u25B2");
        int tw = mc.textRenderer.getWidth(tri);
        int triX = (int) centerX - tw / 2;
        int triY = (int) centerY - mc.textRenderer.fontHeight / 2;
        context.drawText(mc.textRenderer, tri, triX, triY, 0xFFFFFFFF, false);
    }

    private void drawOverlayText(DrawContext context, int x, int y, int w, double px, double pz, TextRenderer textRenderer) {
        int id = dataStore.getRegionId(px, pz);
        if (id != -1) {
            String info = "Region: " + id + " [" + dataStore.getRegionName(px, pz) + "]";
            context.drawText(textRenderer, info, x, y + w + 6, 0xFFFFFFFF, true);
        }
    }

    // ---- Inner data classes (unchanged) ----
    private static class RegionDataStore {
        final int gridSize = 9;
        final double regionSize = 50000.0;
        final double offset = 225000.0;
        final Map<Integer, RegionEntry> entries = new HashMap<>();
        final String[] typeNames = {"Central", "West", "East North", "East South", "North", "South"};
        final int[] typeColors = {0x64CCFF, 0x65D7D6, 0xFF6A64, 0xFF8C64, 0xC864FF, 0xFFD864};

        RegionDataStore() {
            int[][] layout = {
                    {82,5},{100,3},{101,3},{102,3},{103,2},{104,2},{105,2},{106,2},{91,2},
                    {83,5},{44,3},{75,3},{42,3},{41,2},{40,2},{39,2},{38,2},{92,2},
                    {84,5},{45,3},{14,3},{13,3},{12,2},{11,2},{10,2},{37,2},{93,2},
                    {85,5},{46,5},{74,5},{3,3},{2,2},{1,2},{25,2},{36,2},{94,2},
                    {86,4},{47,4},{72,4},{71,4},{5,2},{4,2},{24,2},{35,2},{95,2},
                    {87,4},{51,1},{17,1},{9,0},{8,0},{7,0},{23,0},{34,0},{96,2},
                    {88,4},{54,1},{18,1},{61,0},{62,0},{21,0},{22,0},{33,0},{97,0},
                    {89,0},{26,1},{27,0},{28,0},{29,0},{30,0},{59,0},{32,0},{98,0},
                    {90,0},{107,1},{108,1},{109,1},{110,1},{111,1},{112,1},{113,1},{99,0}
            };
            for (int i = 0; i < layout.length; i++) {
                entries.put(i, new RegionEntry(layout[i][0], layout[i][1]));
            }
        }

        RegionEntry getEntry(int r, int c) {
            return entries.get(r * 9 + c);
        }

        int[] worldToGrid(double x, double z) {
            return new int[]{
                    (int) ((x + offset) / regionSize),
                    (int) ((z + offset) / regionSize)
            };
        }

        double[] worldToCellInternal(double x, double z) {
            return new double[]{
                    ((x + offset) % regionSize) / regionSize,
                    ((z + offset) % regionSize) / regionSize
            };
        }

        int getRegionId(double x, double z) {
            int[] g = worldToGrid(x, z);
            if (g[0] < 0 || g[0] >= 9 || g[1] < 0 || g[1] >= 9) return -1;
            RegionEntry e = entries.get(g[1] * 9 + g[0]);
            return e == null ? -1 : e.id;
        }

        String getRegionName(double x, double z) {
            int[] g = worldToGrid(x, z);
            if (g[0] < 0 || g[0] >= 9 || g[1] < 0 || g[1] >= 9) return "Unknown";
            RegionEntry e = entries.get(g[1] * 9 + g[0]);
            return e == null ? "Unknown" : typeNames[e.type];
        }
    }

    private static class RegionEntry {
        final int id;
        final int type;

        RegionEntry(int id, int type) {
            this.id = id;
            this.type = type;
        }
    }
}