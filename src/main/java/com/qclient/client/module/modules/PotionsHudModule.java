package com.qclient.client.module.modules;

import com.qclient.client.QClient;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.gui.RenderUtil;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class PotionsHudModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    private static final Identifier CUSTOM_FONT_ID = Identifier.of("qclient", "minecraft_ten");

    private static final List<RegistryEntry<net.minecraft.entity.effect.StatusEffect>> HIDDEN_EFFECTS = new ArrayList<>();

    private static final int CORNER_RADIUS = 5;
    private static final int PADDING_LR = 8;
    private static final int PADDING_TB = 2;
    private static final int BOX_GAP = 2;
    private static final int LINE_SPACING = 3;
    private static final int ICON_SIZE = 18;
    private static final int ICON_TEXT_GAP = 4;
    private static final int NAME_TIME_GAP = 6;

    private static final int HUD_BACKGROUND = 0x800F0F0F;
    private static final int BASE_TEXT_WHITE = 0xFFFFFFFF;

    private int posX = 0;
    private int posY = -1;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    private static final int INFINITE_DURATION_THRESHOLD_TICKS = 1_000_000;

    static {
        HIDDEN_EFFECTS.add(StatusEffects.NIGHT_VISION);
    }

    public PotionsHudModule() {
        super("Active Potions", "Show active potion effects on the HUD.", Category.QCLIENT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Active Potions", 75, 114);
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

    private static String toRomanNumeral(int level) {
        String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        if (level >= 1 && level <= numerals.length) {
            return numerals[level - 1];
        }
        return String.valueOf(level);
    }

    private static String formatDuration(StatusEffectInstance effect, float tickDelta) {
        int ticks = effect.getDuration();
        if (ticks < 0 || ticks >= INFINITE_DURATION_THRESHOLD_TICKS) {
            return "\u221E";
        }
        int totalSeconds = Math.max(0, MathHelper.floor((ticks - tickDelta) / 20.0f));
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return minutes + ":" + (seconds < 10 ? "0" + seconds : String.valueOf(seconds));
    }

    private void savePosition() {
        QClient.getInstance().getGuiManager().setHudPosition("Active Potions", posX, posY);
    }

    private void handleDragging(int width, int height, int boxWidth, int boxHeight) {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX = mc.mouse.getX() * width / mc.getWindow().getWidth();
        double mouseY = mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside = mouseX >= posX - boxWidth / 2 && mouseX <= posX + boxWidth / 2 && mouseY >= posY && mouseY <= posY + boxHeight;
        boolean leftDown = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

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
            posX = MathHelper.clamp(posX, boxWidth / 2, width - boxWidth / 2);
            posY = MathHelper.clamp(posY, 0, height - boxHeight);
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

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!this.isEnabled() || mc.player == null || mc.world == null) return;

        if (mc.currentScreen instanceof ClickGuiScreen) return;

        float tickDelta = 0.0F;
        Collection<StatusEffectInstance> activeEffects = mc.player.getStatusEffects();

        boolean chatOpen = mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen;

        if (activeEffects.isEmpty() && !chatOpen)
            return;

        GuiManager gm = QClient.getInstance().getGuiManager();
        int accentColor = gm.getAccentColor();

        int colorBg = HUD_BACKGROUND;
        int colorText = BASE_TEXT_WHITE;
        int colorTime = accentColor;

        int textHeight = mc.textRenderer.fontHeight;

        List<Row> rows = new ArrayList<>();
        int maxContentWidth = 0;

        Style headerStyle = Style.EMPTY.withFont(new StyleSpriteSource.Font(CUSTOM_FONT_ID)).withColor(accentColor);
        Text headerText = Text.literal("Potions").setStyle(headerStyle);
        int headerTextWidth = mc.textRenderer.getWidth(headerText);

        maxContentWidth = Math.max(maxContentWidth, headerTextWidth);

        for (StatusEffectInstance effect : activeEffects) {
            if (HIDDEN_EFFECTS.contains(effect.getEffectType())) continue;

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

            maxContentWidth = Math.max(maxContentWidth, mc.textRenderer.getWidth(headerText));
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

        handleDragging(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), sharedWidth, totalHeight);

        int boxX = posX - sharedWidth / 2;
        int boxY = posY;

        drawRoundedRect(context, boxX, boxY, sharedWidth, headerHeight, CORNER_RADIUS, colorBg);

        int headerTextX = boxX + (sharedWidth - headerTextWidth) / 2;
        int headerTextY = boxY + PADDING_TB;
        context.drawText(mc.textRenderer, headerText, headerTextX, headerTextY, accentColor, false);

        if (!rows.isEmpty()) {
            int potionBoxY = boxY + headerHeight + BOX_GAP;
            drawRoundedRect(context, boxX, potionBoxY, sharedWidth, potionBoxHeight, CORNER_RADIUS, colorBg);

            int currentY = potionBoxY + PADDING_TB;
            for (Row row : rows) {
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

                    context.drawTexture(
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

                int nameX = (row.effect != null) ? boxX + PADDING_LR + ICON_SIZE + ICON_TEXT_GAP : boxX + PADDING_LR;
                int nameY = currentY + (itemHeight - textHeight) / 2;

                context.drawText(mc.textRenderer, row.nameText, nameX, nameY, colorText, false);

                if (row.timeWidth > 0) {
                    int timeX = boxX + sharedWidth - PADDING_LR - row.timeWidth;
                    context.drawText(mc.textRenderer, row.timeText, timeX, nameY, colorTime, false);
                }

                currentY += itemHeight + LINE_SPACING;
            }
        }
    }

    private void drawRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        RenderUtil.drawRoundedRect(context, x, y, width, height, radius, color, false);
    }
}
