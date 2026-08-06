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
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public class SpotifyHudModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    public static final int W = 212, H = 58;
    private static final Identifier SPOTIFY_LOGO = Identifier.of("qclient", "textures/gui/spotifylogo.png");

    private int posX = 5;
    private int posY = 5;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    public SpotifyHudModule() {
        super("Spotify HUD", "Show the currently playing Spotify track using Windows media controls.", Category.QCLIENT);
    }

    @Override
    public void onEnable() {
        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Spotify Hud", 5, 5);
        posX = pos[0];
        posY = pos[1];

        if (!registered) {
            HudRenderCallback.EVENT.register(renderCallback);
            registered = true;
        }
        SpotifyData.start();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        SpotifyData.stop();
        super.onDisable();
    }

    private void savePosition() {
        QClient.getInstance().getGuiManager().setHudPosition("Spotify Hud", posX, posY);
    }

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (mc.options.hudHidden) return;
        if (!this.isEnabled()) return;

        int x = posX;
        int y = posY;
        int a = 255;
        int rgb = QClient.getInstance().getGuiManager().getAccentColor() & 0xFFFFFF;
        int accent = (a << 24) | rgb;
        int bg = (218 << 24) | 0x141414;
        int dim = (160 << 24) | 0xB0B0B0;
        int white = (a << 24) | 0xFFFFFF;

        String t = SpotifyData.title != null ? SpotifyData.title : "Spotify";
        String ar = SpotifyData.title != null ? SpotifyData.artist : "nothing playing";

        handleDragging();

        roundRect(context, x, y, W, H, 5, bg);

        int sq = 40, sx = x + 9, sy = y + 9;
        if (SpotifyData.albumTex != null) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, SpotifyData.albumTex, sx, sy, 0.0f, 0.0f, sq, sq, sq, sq, white);
        } else {
            roundRect(context, sx, sy, sq, sq, 4, (255 << 24) | 0x282828);
            int logoSz = 24;
            int lx = sx + (sq - logoSz) / 2;
            int ly = sy + (sq - logoSz) / 2;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(lx, ly);
            float s = logoSz / 256f;
            context.getMatrices().scale(s, s);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, SPOTIFY_LOGO, 0, 0, 0.0f, 0.0f, 256, 256, 256, 256, accent);
            context.getMatrices().popMatrix();
        }

        int tx = sx + sq + 9;
        int maxTextW = (x + W - 24) - tx;
        context.drawText(mc.textRenderer, Text.literal(trim(t, maxTextW)), tx, y + 11, white, false);
        context.drawText(mc.textRenderer, Text.literal(trim(ar, maxTextW)), tx, y + 26, dim, false);

        long p = SpotifyData.progressMs;
        if (SpotifyData.playing && SpotifyData.updatedAt > 0) p += System.currentTimeMillis() - SpotifyData.updatedAt;
        if (SpotifyData.durationMs > 0) p = Math.min(p, SpotifyData.durationMs);

        long leftMs = SpotifyData.durationMs > p ? SpotifyData.durationMs - p : 0;
        String nowStr = time(p);
        String leftStr = time(leftMs);
        int nowW = mc.textRenderer.getWidth(nowStr);
        int leftW = mc.textRenderer.getWidth(leftStr);
        int barsX = tx + nowW + 5, barsY = y + 43;
        int barsW = Math.max(10, x + W - 15 - leftW - 5 - barsX);
        float songProg = SpotifyData.durationMs > 0 ? Math.min(1f, p / (float) SpotifyData.durationMs) : 0f;
        drawBars(context, barsX, barsY, barsW, 9, light(accent), dark(accent), songProg, (65 << 24) | 0xFFFFFF);
        context.drawText(mc.textRenderer, Text.literal(nowStr), tx, y + 39, white, false);
        context.drawText(mc.textRenderer, Text.literal(leftStr), x + W - 12 - leftW, y + 39, white, false);

        int logoX = x + W - 20, logoY = y + 9;
        int logoSz2 = 14;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(logoX, logoY);
        float s2 = logoSz2 / 256f;
        context.getMatrices().scale(s2, s2);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, SPOTIFY_LOGO, 0, 0, 0.0f, 0.0f, 256, 256, 256, 256, accent);
        context.getMatrices().popMatrix();
    }

    private void drawBars(DrawContext g, int x, int y, int w, int h, int light, int dark, float songProg, int ghost) {
        int count = Math.max(8, w / 6);
        int gap = 2;
        int bw = Math.max(2, (w - gap * (count - 1)) / count);
        float base = SpotifyData.playing ? Math.min(1f, SpotifyData.level / 100f) : 0.05f;
        long now = System.currentTimeMillis();
        for (int i = 0; i < count; i++) {
            float wave = 0.55f + 0.45f * (float) Math.sin(now / 95.0 + i * 0.88 + (SpotifyData.title == null ? 0 : SpotifyData.title.hashCode() * 0.001));
            float v = Math.min(1f, 0.12f + base * (0.55f + wave * 0.75f));
            int bh = Math.max(2, (int) (h * v));
            int bx = x + i * (bw + gap);
            int col = ((i + 0.5f) / count) <= songProg ? light : dark;
            roundRect(g, bx, y + h - 2, bw, 2, 1, ghost);
            roundRect(g, bx, y + h - bh, bw, bh, 1, col);
        }
    }

    private static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static int light(int c) {
        int a = c & 0xFF000000;
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        r = r + (int) ((255 - r) * 0.28f);
        g = g + (int) ((255 - g) * 0.28f);
        b = b + (int) ((255 - b) * 0.28f);
        return a | (r << 16) | (g << 8) | b;
    }

    private static int dark(int c) {
        int a = c & 0xFF000000;
        int r = (int) (((c >> 16) & 0xFF) * 0.62f);
        int g = (int) (((c >> 8) & 0xFF) * 0.62f);
        int b = (int) ((c & 0xFF) * 0.62f);
        return a | (r << 16) | (g << 8) | b;
    }

    private void roundRect(DrawContext g, int x, int y, int w, int h, int r, int c) {
        RenderUtil.drawRoundedRect(g, x, y, w, h, r, c, false);
    }

    private String trim(String s, int maxPx) {
        if (mc.textRenderer.getWidth(s) <= maxPx) return s;
        while (s.length() > 1 && mc.textRenderer.getWidth(s + "...") > maxPx) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private void handleDragging() {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();

        double mouseX = mc.mouse.getX() * width / mc.getWindow().getWidth();
        double mouseY = mc.mouse.getY() * height / mc.getWindow().getHeight();

        boolean inside =
                mouseX >= posX && mouseX <= posX + W &&
                        mouseY >= posY && mouseY <= posY + H;

        boolean leftDown =
                GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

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
            posX = MathHelper.clamp(posX, 0, width - W);
            posY = MathHelper.clamp(posY, 0, height - H);
        }
    }
}
