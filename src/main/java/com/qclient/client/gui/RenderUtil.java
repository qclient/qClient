package com.qclient.client.gui;

import net.minecraft.client.gui.DrawContext;

public class RenderUtil {

   public static void drawRoundedRect(DrawContext ctx, float x, float y, float w, float h, float radius, int color, boolean shadow) {
      radius = Math.min(radius, Math.min(w, h) / 2.0f);
      if (radius <= 0.5f) {
         ctx.fill((int) x, (int) y, (int) (x + w), (int) (y + h), color);
         return;
      }

      int alpha = (color >>> 24) & 0xFF;
      int rgb = color & 0xFFFFFF;

      ctx.fill((int) x, (int) (y + radius), (int) (x + w), (int) (y + h - radius), color);

      int r = (int) Math.ceil(radius);

      for (int i = 0; i < r; i++) {
         double dy = radius - (i + 0.5);
         double xEdge = Math.sqrt(Math.max(0, radius * radius - dy * dy));
         double exactInset = radius - xEdge;
         int solidInset = (int) Math.ceil(exactInset);
         double frac = exactInset - Math.floor(exactInset);

         int topY = (int) (y + i);
         int botY = (int) (y + h - 1 - i);

         ctx.fill((int) (x + solidInset), topY, (int) (x + w - solidInset), topY + 1, color);
         if (botY != topY) {
            ctx.fill((int) (x + solidInset), botY, (int) (x + w - solidInset), botY + 1, color);
         }

         if (alpha > 0 && frac > 0.01 && solidInset > 0) {
            int edgeAlpha = (int) Math.round(alpha * (1.0 - frac));
            int edgeColor = (edgeAlpha << 24) | rgb;

            ctx.fill((int) (x + solidInset - 1), topY, (int) (x + solidInset), topY + 1, edgeColor);
            ctx.fill((int) (x + w - solidInset), topY, (int) (x + w - solidInset + 1), topY + 1, edgeColor);
            if (botY != topY) {
               ctx.fill((int) (x + solidInset - 1), botY, (int) (x + solidInset), botY + 1, edgeColor);
               ctx.fill((int) (x + w - solidInset), botY, (int) (x + w - solidInset + 1), botY + 1, edgeColor);
            }
         }
      }
   }

   public static void drawRoundedRect(DrawContext ctx, float x, float y, float w, float h, float radiusTL, float radiusTR, float radiusBR, float radiusBL, boolean shadow, int... cornerColors) {
      drawRoundedRect(ctx, x, y, w, h, Math.min(Math.min(radiusTL, radiusTR), Math.min(radiusBR, radiusBL)), cornerColors.length > 0 ? cornerColors[0] : 0, shadow);
   }

   public static void drawOutline(DrawContext ctx, float x, float y, float w, float h, float radius, float lineW, int color, boolean shadow) {
      radius = Math.min(radius, Math.min(w, h) / 2.0f);
      if (radius <= 0.5f) {
         ctx.fill((int) x, (int) y, (int) (x + w), (int) (y + lineW), color);
         ctx.fill((int) x, (int) (y + h - lineW), (int) (x + w), (int) (y + h), color);
         ctx.fill((int) x, (int) y, (int) (x + lineW), (int) (y + h), color);
         ctx.fill((int) (x + w - lineW), (int) y, (int) (x + w), (int) (y + h), color);
         return;
      }

      int lw = Math.max(1, (int) lineW);
      int r = (int) Math.ceil(radius);

      for (int i = 0; i < r; i++) {
         double dy = radius - (i + 0.5);
         double xEdge = Math.sqrt(Math.max(0, radius * radius - dy * dy));
         int inset = (int) Math.ceil(radius - xEdge);

         int topY = (int) (y + i);
         int botY = (int) (y + h - 1 - i);

         if (i < lw) {
            ctx.fill((int) (x + inset), topY, (int) (x + w - inset), topY + 1, color);
            ctx.fill((int) (x + inset), botY, (int) (x + w - inset), botY + 1, color);
         } else {
            int leftX = (int) (x + inset);
            int rightX = (int) (x + w - inset);
            ctx.fill(leftX, topY, leftX + lw, topY + 1, color);
            ctx.fill(rightX - lw, topY, rightX, topY + 1, color);
            ctx.fill(leftX, botY, leftX + lw, botY + 1, color);
            ctx.fill(rightX - lw, botY, rightX, botY + 1, color);
         }
      }

      int topStart = (int) (y + radius);
      int topEnd = (int) (y + h - radius);
      ctx.fill((int) x, topStart, (int) (x + lw), topEnd, color);
      ctx.fill((int) (x + w - lw), topStart, (int) (x + w), topEnd, color);
      ctx.fill((int) (x + radius), (int) y, (int) (x + w - radius), (int) (y + lw), color);
      ctx.fill((int) (x + radius), (int) (y + h - lw), (int) (x + w - radius), (int) (y + h), color);
   }
}
