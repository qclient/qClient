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

public class HudModule extends Module {

   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final HudRenderCallback renderCallback = this::onRender;
   private boolean registered = false;

   private static final int HUD_BACKGROUND = 0x800F0F0F; // dark semi‑transparent background
   private static final int BASE_TEXT_WHITE = 0xFFF0EEF2;
   private static final float TEXT_TINT_AMOUNT = 1.0f;
   private static final int CORNER_RADIUS = 5; // Controls the roundness of the box edges

   // Same left margin as the compass (CompassHudModule uses POS_X = 60)
   private int posX = 10;
   private int posY = -1;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

   public HudModule() {
      super("Coordinates", "Show current position with a rounded background.", Category.QCLIENT);
   }

    @Override
    public void onEnable() {
       int[] pos = QClient.getInstance().getGuiManager().getHudPosition("Coordinates", 207, 50);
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
      QClient.getInstance().getGuiManager().setHudPosition("Coordinates", posX, posY);
   }

   private void onRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
      if (!this.isEnabled() || mc.player == null || mc.world == null || mc.currentScreen instanceof ClickGuiScreen) {
         return;
      }

      GuiManager gm = QClient.getInstance().getGuiManager();
      int accentColor = gm.getAccentColor();
      int colorBg = HUD_BACKGROUND;
      int colorText = tintRgb(BASE_TEXT_WHITE, accentColor, TEXT_TINT_AMOUNT);

      TextRenderer tr = mc.textRenderer;

      // Format coordinates
      double x = mc.player.getX();
      double y = mc.player.getY();
      double z = mc.player.getZ();
      String coordString = String.format("%.1f / %.1f / %.1f", x, y, z);

      Style style = Style.EMPTY.withColor(colorText);
      Text coords = Text.literal(coordString).setStyle(style);

      int textWidth = tr.getWidth(coords);
      int paddingLeftRight = 8;
      int paddingTopBottom = 5;

      int boxWidth = textWidth + paddingLeftRight * 2;
      int boxHeight = tr.fontHeight + paddingTopBottom * 2;

      int screenWidth = context.getScaledWindowWidth();
      int screenHeight = context.getScaledWindowHeight();

      if (posY == -1) {
         posY = screenHeight - boxHeight - 10; // Default offset slightly off the bottom edge
      }

      handleDragging(screenWidth, screenHeight, boxWidth, boxHeight);

      int boxX = posX - boxWidth / 2;
      int boxY = posY;

      // Draw beautiful, clean rounded rectangle background
      drawRoundedRect(context, boxX, boxY, boxWidth, boxHeight, CORNER_RADIUS, colorBg);

      // Draw coordinates text (vertically & horizontally centered)
      int textX = boxX + paddingLeftRight;
      int textY = boxY + (boxHeight - tr.fontHeight) / 2;
      context.drawText(tr, coords, textX, textY, colorText, false);
   }

   /**
    * Draws a mathematically rounded rectangle using procedural horizontal stripes.
    */
   private void drawRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
      RenderUtil.drawRoundedRect(context, x, y, width, height, radius, color, false);
   }

   // ==================== COLOR HELPERS & DRAGGING ====================

   private void handleDragging(int width, int height, int boxWidth, int boxHeight) {
      if (!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))
         return;

      double mouseX =
              mc.mouse.getX() * width / mc.getWindow().getWidth();

      double mouseY =
              mc.mouse.getY() * height / mc.getWindow().getHeight();

      boolean inside =
               mouseX >= posX - boxWidth / 2 &&
                       mouseX <= posX + boxWidth / 2 &&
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

         posX = MathHelper.clamp(
                  posX,
                  boxWidth / 2,
                  width - boxWidth / 2
          );

         posY = MathHelper.clamp(
                 posY,
                 0,
                 height - boxHeight
         );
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