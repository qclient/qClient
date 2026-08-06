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
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class EnabledModulesModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    private static final int ENTRY_BG = 0x40000000;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int ENTRY_GAP = 3;
    private static final int ACCENT_BAR_W = 2;
    private static final int BAR_GAP = 2;
    private static final int ENTRY_PAD_H = 6;
    private static final int ENTRY_PAD_V = 2;

    private int posX = -1;
    private int posY = -1;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    public EnabledModulesModule() {
        super("Active Modules", "Show a list of enabled modules on the HUD.", Category.QCLIENT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Active Modules", -1, -1);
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
        QClient.getInstance().getGuiManager().setHudPosition("Active Modules", posX, posY);
    }

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!this.isEnabled() || mc.player == null || mc.world == null || mc.currentScreen instanceof ClickGuiScreen) {
            return;
        }

        GuiManager gm = QClient.getInstance().getGuiManager();
        float scale = (float) gm.getGuiScale();
        TextRenderer tr = mc.textRenderer;
        Style style = Style.EMPTY.withColor(TEXT_COLOR);

        List<Module> enabled = new ArrayList<>();
        for (Module m : QClient.getInstance().getModuleManager().getModules()) {
            if (m.isEnabled() && !(m instanceof EnabledModulesModule)) {
                enabled.add(m);
            }
        }
        if (enabled.isEmpty()) return;

        enabled.sort((a, b) -> {
            int wa = tr.getWidth(Text.literal(a.getName()).setStyle(style));
            int wb = tr.getWidth(Text.literal(b.getName()).setStyle(style));
            return Integer.compare(wb, wa);
        });

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();

        if (posY == -1) {
            posY = 5;
            posX = screenWidth - 5;
        }

        int entryH = tr.fontHeight + ENTRY_PAD_V * 2;

        List<Integer> textWs = new ArrayList<>();
        int maxEntryW = 0;
        for (Module m : enabled) {
            int w = tr.getWidth(Text.literal(m.getName()).setStyle(style));
            textWs.add(w);
            int entryW = w + ENTRY_PAD_H + BAR_GAP + ACCENT_BAR_W;
            if (entryW > maxEntryW) maxEntryW = entryW;
        }

        int boxW = maxEntryW;
        int totalH = enabled.size() * entryH + (enabled.size() - 1) * ENTRY_GAP;

        if (posX >= screenWidth - 5 && posY == 5) {
            posX = screenWidth - 5;
        }

        int visualW = (int) (boxW * scale);
        int visualH = (int) (totalH * scale);

        handleDragging(screenWidth, screenHeight, visualW, visualH);

        int accentColor = gm.getAccentColor();

        boolean rightSide = (posX - boxW / 2) > screenWidth / 2;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(posX - boxW, posY);
        context.getMatrices().scale(scale, scale);

        int y = 0;
        for (int i = 0; i < enabled.size(); i++) {
            Text txt = Text.literal(enabled.get(i).getName()).setStyle(style);
            int textW = textWs.get(i);
            int entryW = textW + ENTRY_PAD_H + BAR_GAP + ACCENT_BAR_W;
            int entryLeft;
            int textX;
            int barX;
            if (rightSide) {
                entryLeft = boxW - entryW;
                textX = boxW - ACCENT_BAR_W - BAR_GAP - textW;
                barX = boxW - ACCENT_BAR_W;
            } else {
                entryLeft = 0;
                textX = ENTRY_PAD_H;
                barX = 0;
            }

            RenderUtil.drawRoundedRect(context, entryLeft, y, entryW, entryH, 3, ENTRY_BG, false);

            context.drawText(tr, txt, textX, y + ENTRY_PAD_V, TEXT_COLOR, false);

            context.fill(barX, y, barX + ACCENT_BAR_W, y + entryH, accentColor);

            y += entryH + ENTRY_GAP;
        }

        context.getMatrices().popMatrix();
    }

    private void handleDragging(int width, int height, int boxWidth, int boxHeight) {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX = mc.mouse.getX() * width / mc.getWindow().getWidth();
        double mouseY = mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside = mouseX >= posX - boxWidth && mouseX <= posX && mouseY >= posY && mouseY <= posY + boxHeight;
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
            posX = MathHelper.clamp(posX, boxWidth, width);
            posY = MathHelper.clamp(posY, 0, height - boxHeight);
        }
    }
}
