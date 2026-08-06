package com.qclient.client.client;

import com.qclient.client.QClient;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.gui.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gl.RenderPipelines;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class PotionsHudHook {

    private static final Identifier CUSTOM_FONT_ID = Identifier.of("qclient", "minecraft_ten");

    // Effects we never want to show, even if active (e.g. granted silently / infinite).
    private static final List<net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect>> HIDDEN_EFFECTS = new ArrayList<>();

    // Design constants
    private static final int CORNER_RADIUS = 5;
    private static final int PADDING_LR = 8;
    private static final int PADDING_TB = 2;
    private static final int BOX_GAP = 2;         // Gap separating header card from potions list card
    private static final int LINE_SPACING = 3;     // Gap between status effects inside the list card
    private static final int ICON_SIZE = 18;       // vanilla effect icon is 18x18
    private static final int ICON_TEXT_GAP = 4;    // gap between icon and name text
    private static final int NAME_TIME_GAP = 6;   // minimum gap between name text and timer text

    private static final int HUD_BACKGROUND = 0x800F0F0F;
    private static final int BASE_TEXT_WHITE = 0xFFFFFFFF; // Pure white for effect names

    private static int posX = 0;
    private static int posY = -1;

    private static boolean dragging = false;
    private static int dragOffsetX;
    private static int dragOffsetY;

    private static final int INFINITE_DURATION_THRESHOLD_TICKS = 1_000_000; // ~13.9 hours

    private PotionsHudHook() {
    }

    private static boolean positionsLoaded = false;

    static {
        HIDDEN_EFFECTS.add(StatusEffects.NIGHT_VISION);
    }

    // Converts a 1-based level (amplifier + 1) into a roman numeral, e.g. 2 -> "II".
    private static String toRomanNumeral(int level) {
        String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        if (level >= 1 && level <= numerals.length) {
            return numerals[level - 1];
        }
        return String.valueOf(level);
    }

    // Builds the mm:ss (or infinity symbol) text for an effect's remaining duration.
    private static String formatDuration(StatusEffectInstance effect, float tickDelta) {
        int ticks = effect.getDuration();
        if (ticks < 0 || ticks >= INFINITE_DURATION_THRESHOLD_TICKS) {
            return "\u221E"; // ∞
        }
        int totalSeconds = Math.max(0, MathHelper.floor((ticks - tickDelta) / 20.0f));
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return minutes + ":" + (seconds < 10 ? "0" + seconds : String.valueOf(seconds));
    }

    private static void ensurePositionsLoaded() {
        if (!positionsLoaded) {
            positionsLoaded = true;
            try {
                GuiManager gm = QClient.getInstance().getGuiManager();
                if (gm != null) {
                    int[] p = gm.getHudPosition("Active Potions", 0, -1);
                    posX = p[0];
                    posY = p[1];
                }
            } catch (Exception ignored) {}
        }
    }

    private static void savePosition() {
        ensurePositionsLoaded();
        QClient.getInstance().getGuiManager().setHudPosition("Active Potions", posX, posY);
    }

    private static void handleDragging(
            MinecraftClient mc,
            int width,
            int height,
            int boxWidth,
            int boxHeight
    ) {

        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX =
                mc.mouse.getX() * width / mc.getWindow().getWidth();

        double mouseY =
                mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside =
                mouseX >= posX &&
                        mouseX <= posX + boxWidth &&
                        mouseY >= posY &&
                        mouseY <= posY + boxHeight;

        boolean leftDown =
                GLFW.glfwGetMouseButton(
                        mc.getWindow().getHandle(),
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

            posX = (int)mouseX - dragOffsetX;
            posY = (int)mouseY - dragOffsetY;

            posX = MathHelper.clamp(
                    posX,
                    0,
                    width - boxWidth
            );

            posY = MathHelper.clamp(
                    posY,
                    0,
                    height - boxHeight
            );
        }
    }

    private static final class Row {
        final StatusEffectInstance effect;
        final Text nameText;
        final Text timeText;
        final int nameWidth;
        final int timeWidth;
        final int contentWidth;

        Row(StatusEffectInstance effect, Text nameText, Text timeText, int nameWidth, int timeWidth) {
            this.effect = effect;
            this.nameText = nameText;
            this.timeText = timeText;
            this.nameWidth = nameWidth;
            this.timeWidth = timeWidth;
            this.contentWidth = ICON_SIZE + ICON_TEXT_GAP + nameWidth + NAME_TIME_GAP + timeWidth;
        }
    }

    public static void renderHud(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return;

        if (mc.currentScreen instanceof ClickGuiScreen) return;

        Collection<StatusEffectInstance> activeEffects = mc.player.getStatusEffects();

        boolean chatOpen =
                mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen;

        if (activeEffects.isEmpty() && !chatOpen)
            return;

        ensurePositionsLoaded();

        GuiManager gm = QClient.getInstance().getGuiManager();
        int accentColor = gm.getAccentColor();

        int colorBg = HUD_BACKGROUND;
        int colorText = BASE_TEXT_WHITE;
        int colorTime = accentColor;

        int textHeight = mc.textRenderer.fontHeight;

        // --- FIRST PASS: measure every row and the header, find the shared width ---
        List<Row> rows = new ArrayList<>();
        int maxContentWidth = 0;

        Style headerStyle = Style.EMPTY.withFont(new StyleSpriteSource.Font(CUSTOM_FONT_ID)).withColor(accentColor);
        Text headerText = Text.literal("Potions").setStyle(headerStyle);
        int headerTextWidth = mc.textRenderer.getWidth(headerText);

        maxContentWidth = Math.max(maxContentWidth, headerTextWidth);

        for (StatusEffectInstance effect : activeEffects) {
            if (HIDDEN_EFFECTS.contains(effect.getEffectType())) continue;

            // Force UPPERCASE to match theme
            String baseName = effect.getEffectType().value().getName().getString();
            String displayName = effect.getAmplifier() > 0
                    ? baseName + " " + toRomanNumeral(effect.getAmplifier() + 1)
                    : baseName;

            Style nameStyle = Style.EMPTY.withColor(colorText);
            Text nameText = Text.literal(displayName).setStyle(nameStyle);

            Style timeStyle = Style.EMPTY.withColor(colorTime);
            Text timeText = Text.literal(formatDuration(effect, tickDelta)).setStyle(timeStyle);

            int nameWidth = mc.textRenderer.getWidth(nameText);
            int timeWidth = mc.textRenderer.getWidth(timeText);

            Row row = new Row(effect, nameText, timeText, nameWidth, timeWidth);
            rows.add(row);
            maxContentWidth = Math.max(maxContentWidth, row.contentWidth);
        }

        if (rows.isEmpty()) {
            if (!chatOpen)
                return;

            maxContentWidth = Math.max(
                    maxContentWidth,
                    mc.textRenderer.getWidth(headerText)
            );
        }

        int sharedWidth = maxContentWidth + (PADDING_LR * 2);
        int headerHeight = textHeight + (PADDING_TB * 2);

        int itemHeight = Math.max(ICON_SIZE, textHeight);
        int potionBoxHeight = 0;

        int totalHeight = headerHeight;

        if (!rows.isEmpty()) {
            potionBoxHeight = (rows.size() * itemHeight)
                    + ((rows.size() - 1) * LINE_SPACING)
                    + PADDING_TB * 2;
            totalHeight += BOX_GAP + potionBoxHeight;
        }

        int screenWidth = mc.getWindow().getScaledWidth();
        int screenHeight = mc.getWindow().getScaledHeight();

        if (posY == -1) {
            posY = (screenHeight - totalHeight) / 2;
        }

        handleDragging(
                mc,
                screenWidth,
                screenHeight,
                sharedWidth,
                totalHeight
        );

        int boxX = posX;
        int boxY = posY;

        // --- DRAW HEADER BOX (CURVED) ---
        drawRoundedRect(ctx, boxX, boxY, sharedWidth, headerHeight, CORNER_RADIUS, colorBg);

        // Draw header text centered (no accent sidebar)
        int headerTextX = boxX + (sharedWidth - headerTextWidth) / 2;
        int headerTextY = boxY + PADDING_TB;
        ctx.drawText(mc.textRenderer, headerText, headerTextX, headerTextY, accentColor, false);

        // --- DRAW POTIONS BOX (CURVED) ---
        if (!rows.isEmpty()) {
            int potionBoxY = boxY + headerHeight + BOX_GAP;
            drawRoundedRect(ctx, boxX, potionBoxY, sharedWidth, potionBoxHeight, CORNER_RADIUS, colorBg);

            int currentY = potionBoxY + PADDING_TB;
            for (Row row : rows) {
                // Render icon
                if (row.effect != null) {
                    int iconX = boxX + PADDING_LR;
                    int iconY = currentY + (itemHeight - ICON_SIZE) / 2;

                    Identifier effectId = Identifier.of(
                            "minecraft",
                            "textures/mob_effect/" +
                                    row.effect.getEffectType()
                                            .value()
                                            .getTranslationKey()
                                            .replace("effect.minecraft.", "")
                                    + ".png"
                    );

                    ctx.drawTexture(
                            RenderPipelines.GUI_TEXTURED,
                            effectId,
                            iconX,
                            iconY,
                            0,
                            0,
                            ICON_SIZE,
                            ICON_SIZE,
                            ICON_SIZE,
                            ICON_SIZE
                    );
                }

                // Render Name Text
                int nameX = (row.effect != null) ? boxX + PADDING_LR + ICON_SIZE + ICON_TEXT_GAP : boxX + PADDING_LR;
                int nameY = currentY + (itemHeight - textHeight) / 2;

                ctx.drawText(
                        mc.textRenderer,
                        row.nameText,
                        nameX,
                        nameY,
                        colorText,
                        false
                );

                // Render Duration Text
                if (row.timeWidth > 0) {
                    int timeX = boxX + sharedWidth - PADDING_LR - row.timeWidth;

                    ctx.drawText(
                            mc.textRenderer,
                            row.timeText,
                            timeX,
                            nameY,
                            colorTime,
                            false
                    );
                }

                currentY += itemHeight + LINE_SPACING;
            }
        }
    }

    /**
     * Draws a mathematically rounded rectangle using procedural horizontal stripes.
     */
    private static void drawRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        RenderUtil.drawRoundedRect(context, x, y, width, height, radius, color, false);
    }
}