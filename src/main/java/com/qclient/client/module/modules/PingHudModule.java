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

public class PingHudModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    private static final int HUD_BACKGROUND = 0x800F0F0F;
    private static final int CORNER_RADIUS = 5;
    private static final int PADDING = 8;

    private int posX = -1;
    private int posY = -1;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    public PingHudModule() {
        super("Ping Display", "Show your network ping on the HUD.", Category.QCLIENT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Ping Display", -1, 5);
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
        QClient.getInstance().getGuiManager().setHudPosition("Ping Display", posX, posY);
    }

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!this.isEnabled() || mc.player == null || mc.world == null || mc.currentScreen instanceof ClickGuiScreen) {
            return;
        }

        if (mc.getNetworkHandler() == null) return;
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        if (entry == null) return;

        GuiManager gm = QClient.getInstance().getGuiManager();
        float scale = (float) gm.getGuiScale();

        TextRenderer tr = mc.textRenderer;
        Style style = Style.EMPTY.withColor(0xFFAAAAAA);
        int ping = entry.getLatency();
        Text pingText = Text.literal(ping + "ms").setStyle(style);

        int textWidth = tr.getWidth(pingText);
        int boxWidth = textWidth + PADDING * 2;
        int boxHeight = tr.fontHeight + PADDING * 2;
        int visualW = (int) (boxWidth * scale);
        int visualH = (int) (boxHeight * scale);

        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();

        if (posY == -1) {
            posY = 5;
            posX = 320;
        }

        handleDragging(screenWidth, screenHeight, visualW, visualH);

        int boxX = posX;
        int boxY = posY;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) boxX, (float) boxY);
        context.getMatrices().scale(scale, scale);

        RenderUtil.drawRoundedRect(context, 0, 0, boxWidth, boxHeight, CORNER_RADIUS, HUD_BACKGROUND, false);

        int textX = PADDING;
        int textY = (boxHeight - tr.fontHeight) / 2;
        context.drawText(tr, pingText, textX, textY, 0xFFAAAAAA, false);

        context.getMatrices().popMatrix();
    }

    private void handleDragging(int width, int height, int boxWidth, int boxHeight) {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX = mc.mouse.getX() * width / mc.getWindow().getWidth();
        double mouseY = mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside = mouseX >= posX && mouseX <= posX + boxWidth && mouseY >= posY && mouseY <= posY + boxHeight;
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
            posX = MathHelper.clamp(posX, 0, width - boxWidth);
            posY = MathHelper.clamp(posY, 0, height - boxHeight);
        }
    }
}
