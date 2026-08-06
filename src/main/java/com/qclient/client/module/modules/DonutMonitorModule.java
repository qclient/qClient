package com.qclient.client.module.modules;

import com.qclient.client.QClient;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.gui.RenderUtil;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines; // Corrected import for 1.21.2+
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.RenderLayer;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class DonutMonitorModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    private static final Identifier CUSTOM_FONT_ID = Identifier.of("qclient", "minecraft_ten");
    private static final int HUD_BACKGROUND = 0x800F0F0F; // dark semi‑transparent background

    // Custom Mint Green (#00ff99)
    private static final int COLOR_ONLINE = 0xFFFFFFFF;

    // Design Constants
    private static final int CORNER_RADIUS = 5;
    private static final int PADDING_LR = 8;
    private static final int PADDING_TB = 2;         // Gap between text and box edges
    private static final int BOX_GAP = 2;         // Gap separating header card from staff card
    private static final int LINE_SPACING = 4;     // Gap between active player names

    // Players to monitor
    private static final List<String> MONITORED_PLAYERS = Arrays.asList(
            "archivepedro", "w1zox_", "drdonutt", "pastagamer08", "fallerfly", "lzouzmp5",
            "itszdeath", "0gsummer", "fluffymaster07", "_chaon", "dough4", "showered"
    );

    private int posX = 10;
    private int posY = 10;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    // Helper class to store player info for sorting and rendering
    private static class StaffInfo {
        String name;
        Text text;
        Identifier skin;

        StaffInfo(String name, Text text, Identifier skin) {
            this.name = name;
            this.text = text;
            this.skin = skin;
        }
    }

    public DonutMonitorModule() {
        super("Online Staff", "Tracks online status of specific players with curved HUD elements.", Category.DONUT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Online Staff", 199, 114);
        posX = pos[0];
        posY = pos[1];

        if (!registered) {
            HudRenderCallback.EVENT.register(renderCallback);
            registered = true;
        }
        super.onEnable();
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }

    private void savePosition() {
        QClient.getInstance().getGuiManager().setHudPosition("Online Staff", posX, posY);
    }

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!this.isEnabled() || mc.player == null || mc.world == null) {
            return;
        }

        GuiManager gm = QClient.getInstance().getGuiManager();
        int accentColor = gm.getAccentColor();
        int colorBg = HUD_BACKGROUND;

        TextRenderer tr = mc.textRenderer;

        // --- FIRST PASS: Filter to only online players, get skins, and measure widths ---
        List<StaffInfo> onlineStaff = new ArrayList<>();
        int maxRowWidth = 0;

        // Sizing for the skull head icon
        int headSize = tr.fontHeight;
        int headGap = 4; // Space between head and name

        if (mc.getNetworkHandler() != null) {
            for (String name : MONITORED_PLAYERS) {
                for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                    if (entry.getProfile().name().equalsIgnoreCase(name)) {
                        String displayName = Character.toUpperCase(name.charAt(0)) + name.substring(1);
                        Style nameStyle = Style.EMPTY.withColor(COLOR_ONLINE);
                        Text nameText = Text.literal(displayName).setStyle(nameStyle);

                        // Extract skin texture (1.20.2+ mapping)
                        Identifier skinId = entry.getSkinTextures().body().id();

                        int textWidth = tr.getWidth(nameText);
                        int rowWidth = headSize + headGap + textWidth;
                        maxRowWidth = Math.max(maxRowWidth, rowWidth);

                        onlineStaff.add(new StaffInfo(displayName, nameText, skinId));
                        break; // Stop looking through players once found
                    }
                }
            }
        }

        // Sort names alphabetically (A-Z conceptually "left to right")
        onlineStaff.sort(Comparator.comparing(s -> s.name));

        // Hide entirely when no staff online, unless chat is open (for dragging)
        if (onlineStaff.isEmpty() && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) {
            return;
        }

        // --- MEASURE HEADER ---
        Style headerStyle = Style.EMPTY.withFont(new StyleSpriteSource.Font(CUSTOM_FONT_ID)).withColor(accentColor);
        Text headerText = Text.literal("Online Staff").setStyle(headerStyle);
        int headerWidth = tr.getWidth(headerText);

        // Calculate layout width (Both boxes share this width so they match beautifully)
        int sharedWidth = Math.max(headerWidth, maxRowWidth) + PADDING_LR * 2;

        int headerHeight = tr.fontHeight + PADDING_TB * 2;

        // Compute total combined draggable height
        int totalHeight = headerHeight;
        int staffBoxHeight = 0;

        if (!onlineStaff.isEmpty()) {
            staffBoxHeight = (onlineStaff.size() * Math.max(tr.fontHeight, headSize))
                    + ((onlineStaff.size() - 1) * LINE_SPACING)
                    + PADDING_TB * 2;
            totalHeight += BOX_GAP + staffBoxHeight;
        }

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();

        if (posY == -1) {
            posY = 10;
        }

        handleDragging(screenWidth, screenHeight, sharedWidth, totalHeight);

        int boxX = posX - sharedWidth / 2;
        int boxY = posY;

        // --- DRAW HEADER BOX (CURVED) ---
        drawRoundedRect(context, boxX, boxY, sharedWidth, headerHeight, CORNER_RADIUS, colorBg);

        // Draw Header text perfectly centered
        int headerTextX = boxX + (sharedWidth - headerWidth) / 2;
        int headerTextY = boxY + PADDING_TB;
        context.drawText(tr, headerText, headerTextX, headerTextY, accentColor, false);

        // --- DRAW STAFF BOX (CURVED) ---
        if (!onlineStaff.isEmpty()) {
            int staffBoxY = boxY + headerHeight + BOX_GAP;
            drawRoundedRect(context, boxX, staffBoxY, sharedWidth, staffBoxHeight, CORNER_RADIUS, colorBg);

            int currentY = staffBoxY + PADDING_TB;
            for (StaffInfo staff : onlineStaff) {
                // Left aligned rendering
                int renderX = boxX + PADDING_LR;

                // 1. Draw Head (Face Base Layer) using RenderPipelines
                context.drawTexture(RenderPipelines.GUI_TEXTURED, staff.skin, renderX, currentY, 8.0f, 8.0f, headSize, headSize, 64, 64);

                // 2. Draw Hat (Outer 3D Overlay Layer) using RenderPipelines
                context.drawTexture(RenderPipelines.GUI_TEXTURED, staff.skin, renderX, currentY, 40.0f, 8.0f, headSize, headSize, 64, 64);

                int textX = renderX + headSize + headGap;
                context.drawText(tr, staff.text, textX, currentY, COLOR_ONLINE, false);

                currentY += Math.max(tr.fontHeight, headSize) + LINE_SPACING;
            }
        }
    }

    /**
     * Draws a mathematically rounded rectangle using procedural horizontal stripes.
     */
    private void drawRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        RenderUtil.drawRoundedRect(context, x, y, width, height, radius, color, false);
    }

    // ==================== DRAG & COLOR HELPERS ====================

    private void handleDragging(int width, int height, int boxWidth, int boxHeight) {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX = mc.mouse.getX() * width / mc.getWindow().getWidth();
        double mouseY = mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside = mouseX >= posX - boxWidth / 2 && mouseX <= posX + boxWidth / 2 &&
                mouseY >= posY && mouseY <= posY + boxHeight;

        boolean leftDown = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (leftDown && inside && !dragging && !GuiManager.isHudDragLocked()) {
            dragging = true;
            GuiManager.setHudDragLock(true);
            dragOffsetX = (int)mouseX - posX;
            dragOffsetY = (int)mouseY - posY;
        }

        if (!leftDown) {
            if (dragging) {
                savePosition();
                GuiManager.setHudDragLock(false);
            }
            dragging = false;
        }

        if (dragging) {
            posX = (int)mouseX - dragOffsetX;
            posY = (int)mouseY - dragOffsetY;
            posX = MathHelper.clamp(posX, boxWidth / 2, width - boxWidth / 2);
            posY = MathHelper.clamp(posY, 0, height - boxHeight);
        }
    }

    private static int tintRgb(int baseColor, int tintColor, float amount) {
        int baseAlpha = (baseColor >>> 24) & 0xFF;
        return lerpColor(baseColor, withAlpha(tintColor, baseAlpha), amount);
    }

    private static int lerpColor(int a, int b, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int aA = (a >> 24) & 0xFF, aR = (a >> 16) & 0xFF, aG = (a >> 8) & 0xFF, aB = a & 0xFF;
        int bA = (b >> 24) & 0xFF, bR = (b >> 16) & 0xFF, bG = (b >> 8) & 0xFF, bB = b & 0xFF;
        int oA = (int) (aA + (bA - aA) * t);
        int oR = (int) (aR + (bR - aR) * t);
        int oG = (int) (aG + (bG - aG) * t);
        int oB = (int) (aB + (bB - aB) * t);
        return (oA << 24) | (oR << 16) | (oG << 8) | oB;
    }

    private static int withAlpha(int color, int alpha) {
        alpha = MathHelper.clamp(alpha, 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}