package com.qclient.client.module.modules;

import com.qclient.client.QClient;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gl.RenderPipelines;
import org.lwjgl.glfw.GLFW;

public class CompassHudModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HudRenderCallback renderCallback = this::onRender;
    private boolean registered = false;

    // Fixed position in top-left corner (padding from screen edges)
    private int posX = 60;
    private int posY = 60;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    private static final int COLOR_OUTER_WASH_ALPHA  = 0x2C;
    private static final int COLOR_INNER_CORE_ALPHA  = 0x4C;
    private static final int COLOR_BORDER_RING_ALPHA = 0x90;
    private static final float BORDER_RING_LIGHTEN = 0.35f;
    private static final int COLOR_CROSSHAIR   = 0x50FFFFFF;

    private static final Identifier CUSTOM_FONT_ID = Identifier.of("qclient", "minecraft_ten");
    private static final Style CUSTOM_FONT_STYLE = Style.EMPTY.withFont(new StyleSpriteSource.Font(CUSTOM_FONT_ID));

    private int lastBakedAccentColor = -1;

    private static final int RADIUS = 48;
    private static final float CORE_RADIUS_RATIO = 0.55f;
    private static final float STROKE_WIDTH = 1.2f;
    private static final int TEX_SIZE = RADIUS * 2 + 4;

    private NativeImageBackedTexture discTexture;
    private Identifier discTextureId;

    public CompassHudModule() {
        super("Compass HUD", "Circular compass with cardinal directions.", Category.QCLIENT);
    }

    @Override
    public void onEnable() {
        if (!registered) {
            HudRenderCallback.EVENT.register(renderCallback);
            registered = true;
        }

        int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Compass Hud", 60, 60);
        posX = pos[0];
        posY = pos[1];

        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (discTexture != null) {
            discTexture.close();
            discTexture = null;
            discTextureId = null;
        }
        super.onDisable();
    }

    private void savePosition() {
        QClient.getInstance().getGuiManager().setHudPosition("Compass Hud", posX, posY);
    }

    private void bakeDiscTexture(int accentColor) {
        int tintRgb = accentColor & 0x00FFFFFF;
        int colorOuterWash  = (COLOR_OUTER_WASH_ALPHA << 24) | tintRgb;
        int colorInnerCore  = (COLOR_INNER_CORE_ALPHA << 24) | tintRgb;
        int colorBorderRing = (COLOR_BORDER_RING_ALPHA << 24) | lightenRgb(tintRgb, BORDER_RING_LIGHTEN);

        NativeImage image = new NativeImage(TEX_SIZE, TEX_SIZE, true);
        float centerPx = TEX_SIZE / 2f;
        float coreRadius = RADIUS * CORE_RADIUS_RATIO;
        float ringInner = RADIUS - STROKE_WIDTH;
        float ringOuter = RADIUS;

        for (int px = 0; px < TEX_SIZE; px++) {
            for (int py = 0; py < TEX_SIZE; py++) {
                float dx = (px + 0.5f) - centerPx;
                float dy = (py + 0.5f) - centerPx;
                float distOuter = (float) Math.sqrt(dx * dx + dy * dy);
                float distCore = distOuter;

                int argb = 0x00000000;

                float washCoverage = smoothstep(RADIUS + 1f, RADIUS - 1f, distOuter);
                if (washCoverage > 0f) {
                    argb = blend(argb, withAlphaScale(colorOuterWash, washCoverage));
                }

                float coreCoverage = smoothstep(coreRadius + 1.5f, coreRadius - 1.5f, distCore);
                if (coreCoverage > 0f) {
                    argb = blend(argb, withAlphaScale(colorInnerCore, coreCoverage));
                }

                float ringOuterCoverage = smoothstep(ringOuter + 0.75f, ringOuter - 0.75f, distOuter);
                float ringInnerCoverage = 1f - smoothstep(ringInner + 0.75f, ringInner - 0.75f, distOuter);
                float ringCoverage = Math.min(ringOuterCoverage, ringInnerCoverage);
                if (ringCoverage > 0f) {
                    argb = blend(argb, withAlphaScale(colorBorderRing, ringCoverage));
                }

                image.setColor(px, py, toAbgr(argb));
            }
        }

        if (discTexture != null) {
            discTexture.close();
        }
        discTexture = new NativeImageBackedTexture(() -> "compass_disc", image);

        discTextureId = Identifier.of("qclient", "compass_disc");
        mc.getTextureManager().registerTexture(discTextureId, discTexture);
        lastBakedAccentColor = accentColor;
    }

    private static int lightenRgb(int rgb, float amount) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        int nr = (int) (r + (255 - r) * amount);
        int ng = (int) (g + (255 - g) * amount);
        int nb = (int) (b + (255 - b) * amount);
        return (nr << 16) | (ng << 8) | nb;
    }

    private float smoothstep(float edge0, float edge1, float value) {
        float t = MathHelper.clamp((edge0 - value) / (edge0 - edge1), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private int withAlphaScale(int argb, float scale) {
        int a = (int) (((argb >> 24) & 0xFF) * scale);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private int toAbgr(int argb) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    private int blend(int dstArgb, int srcArgb) {
        float srcA = ((srcArgb >> 24) & 0xFF) / 255f;
        float dstA = ((dstArgb >> 24) & 0xFF) / 255f;
        float outA = srcA + dstA * (1 - srcA);
        if (outA <= 0f) return 0;

        int srcR = (srcArgb >> 16) & 0xFF, dstR = (dstArgb >> 16) & 0xFF;
        int srcG = (srcArgb >> 8) & 0xFF, dstG = (dstArgb >> 8) & 0xFF;
        int srcB = srcArgb & 0xFF, dstB = dstArgb & 0xFF;

        int outR = (int) ((srcR * srcA + dstR * dstA * (1 - srcA)) / outA);
        int outG = (int) ((srcG * srcA + dstG * dstA * (1 - srcA)) / outA);
        int outB = (int) ((srcB * srcA + dstB * dstA * (1 - srcA)) / outA);

        return ((int) (outA * 255) << 24) | (outR << 16) | (outG << 8) | outB;
    }

    private void handleDragging() {
        if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
            return;

        double mouseX = mc.mouse.getX() *
                mc.getWindow().getScaledWidth() /
                mc.getWindow().getWidth();

        double mouseY = mc.mouse.getY() *
                mc.getWindow().getScaledHeight() /
                mc.getWindow().getHeight();


        boolean inside =
                mouseX >= posX - RADIUS &&
                        mouseX <= posX + RADIUS &&
                        mouseY >= posY - RADIUS &&
                        mouseY <= posY + RADIUS;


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
            posX = (int) mouseX - dragOffsetX;
            posY = (int) mouseY - dragOffsetY;

            posX = MathHelper.clamp(
                    posX,
                    RADIUS,
                    mc.getWindow().getScaledWidth() - RADIUS
            );

            posY = MathHelper.clamp(
                    posY,
                    RADIUS,
                    mc.getWindow().getScaledHeight() - RADIUS
            );
        }
    }

    private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!this.isEnabled() || mc.player == null || mc.currentScreen instanceof ClickGuiScreen)
            return;

        handleDragging();

        GuiManager gm = QClient.getInstance().getGuiManager();
        int accentColor = gm.getAccentColor();

        if (discTexture == null || accentColor != lastBakedAccentColor) {
            bakeDiscTexture(accentColor);
        }
        if (discTextureId == null) return;

        // Fixed position (top-left)
        int centerX = posX;
        int centerY = posY;

        int drawX = centerX - TEX_SIZE / 2;
        int drawY = centerY - TEX_SIZE / 2;

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                discTextureId,
                drawX,
                drawY,
                0,
                0,
                TEX_SIZE,
                TEX_SIZE,
                TEX_SIZE,
                TEX_SIZE
        );

        // Crosshair
        context.fill(centerX, centerY - RADIUS, centerX + 1, centerY + RADIUS, COLOR_CROSSHAIR);
        context.fill(centerX - RADIUS, centerY, centerX + RADIUS, centerY + 1, COLOR_CROSSHAIR);

        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());

        // Draw nearby players on the compass (within 5 chunks / 80 blocks)
        if (mc.world != null) {
            float maxDistance = 80.0f; // 5 chunks
            float maxDrawRadius = RADIUS * CORE_RADIUS_RATIO - 4.0f; // Keep it safely inside the inner circle

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player || player.isInvisible()) {
                    continue; // Skip self and invisible players
                }

                double dx = player.getX() - mc.player.getX();
                double dz = player.getZ() - mc.player.getZ();
                double distanceSq = dx * dx + dz * dz;

                if (distanceSq <= maxDistance * maxDistance) {
                    double distance = Math.sqrt(distanceSq);

                    // Correct direction calculation (Map: South=0, West=90, North=180, East=-90)
                    float worldAngle = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float relativeAngle = worldAngle - yaw;
                    float rad = (float) Math.toRadians(relativeAngle);

                    // Scale the player's 3D distance dynamically to the compass rendering circle size
                    double renderDist = (distance / maxDistance) * maxDrawRadius;

                    int px = centerX + (int) (Math.sin(rad) * renderDist);
                    int py = centerY - (int) (Math.cos(rad) * renderDist);

                    int headSize = 8; // Fits beautifully on the 48px radius HUD
                    int drawHeadX = px - headSize / 2;
                    int drawHeadY = py - headSize / 2;

                    if (player instanceof AbstractClientPlayerEntity clientPlayer) {
                        SkinTextures skinTextures = clientPlayer.getSkin();

                        // 1px black background/border to make skulls look exceptionally clean and readable
                        context.fill(drawHeadX - 1, drawHeadY - 1, drawHeadX + headSize + 1, drawHeadY + headSize + 1, 0xFF000000);

                        // Render the dynamic skull (head + hair/helmet layer)
                        PlayerSkinDrawer.draw(context, skinTextures, drawHeadX, drawHeadY, headSize);
                    }
                }
            }
        }

        // Directions (Shifted angles so N/E/S/W align perfectly with your character heading)
        drawCompassText(context, "N", 180 - yaw, centerX, centerY);
        drawCompassText(context, "E", 270 - yaw, centerX, centerY);
        drawCompassText(context, "S", -yaw, centerX, centerY);
        drawCompassText(context, "W", 90 - yaw, centerX, centerY);

        // Center marker
        Text tri = Text.literal("\u25B2");
        int tw = mc.textRenderer.getWidth(tri);
        context.drawText(mc.textRenderer, tri, centerX - tw / 2, centerY - mc.textRenderer.fontHeight / 2, 0xFFFFFFFF, false);
    }

    private void drawCompassText(DrawContext context, String dir, float angle, int centerX, int centerY) {
        float rad = (float) Math.toRadians(angle);
        float coreRadius = RADIUS * CORE_RADIUS_RATIO;
        int labelRadius = (int) ((coreRadius + RADIUS) / 2f);
        Text t = Text.literal(dir).setStyle(CUSTOM_FONT_STYLE);
        int w = mc.textRenderer.getWidth(t);
        int x = centerX + (int) (Math.sin(rad) * labelRadius) - (w / 2);
        int y = centerY - (int) (Math.cos(rad) * labelRadius) - (mc.textRenderer.fontHeight / 2);
        context.drawText(mc.textRenderer, t, x, y, 0xFFFFFFFF, false);
    }
}