package com.qclient.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

public class RenderUtils {

   public static void drawFilledBoxSeeThrough(
           MatrixStack matrices,
           VertexConsumerProvider.Immediate vcp,
           Box box,
           int color
   ) {
      float r = ((color >> 16) & 255) / 255f;
      float g = ((color >> 8) & 255) / 255f;
      float b = (color & 255) / 255f;
      float a = ((color >> 24) & 255) / 255f;

      GL11.glDisable(GL11.GL_DEPTH_TEST);
      GL11.glDepthMask(false);

      VertexConsumer buffer = vcp.getBuffer(RenderLayers.debugFilledBox());
      Matrix4f matrix = matrices.peek().getPositionMatrix();

      float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ;
      float x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;

      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a);

      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a);

      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a);
      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a);

      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a);

      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a);

      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a);
      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a);

      vcp.draw();

      GL11.glDepthMask(true);
      GL11.glEnable(GL11.GL_DEPTH_TEST);
   }

   public static void drawOutlineBoxSeeThrough(
           MatrixStack matrices,
           VertexConsumerProvider.Immediate vcp,
           Box box,
           int color
   ) {
      float r = ((color >> 16) & 255) / 255f;
      float g = ((color >> 8) & 255) / 255f;
      float b = (color & 255) / 255f;
      float a = ((color >> 24) & 255) / 255f;

      GL11.glDisable(GL11.GL_DEPTH_TEST);
      GL11.glDepthMask(false);

      VertexConsumer buffer = vcp.getBuffer(RenderLayers.lines());
      Matrix4f matrix = matrices.peek().getPositionMatrix();

      float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ;
      float x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;

      int lw = 1;
      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(0, 0, 1).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(0, 0, 1).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(-1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(-1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(0, 0, -1).lineWidth(lw);
      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(0, 0, -1).lineWidth(lw);

      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(0, 0, 1).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(0, 0, 1).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(-1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(-1, 0, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(0, 0, -1).lineWidth(lw);
      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(0, 0, -1).lineWidth(lw);

      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);
      buffer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(0, 1, 0).lineWidth(lw);

      vcp.draw();

      GL11.glDepthMask(true);
      GL11.glEnable(GL11.GL_DEPTH_TEST);
   }

   /**
    * Draws a simple two-vertex GL_LINES tracer from start to end.
    */
   public static void drawTracerLine(
           MatrixStack matrices,
           VertexConsumerProvider.Immediate vcp,
           Vec3d start,
           Vec3d end,
           int color,
           float thickness
   ) {
      float r = ((color >> 16) & 255) / 255f;
      float g = ((color >> 8) & 255) / 255f;
      float b = (color & 255) / 255f;
      float a = ((color >> 24) & 255) / 255f;

      MinecraftClient mc = MinecraftClient.getInstance();
      Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();

      float x1 = (float) (start.x - camPos.x);
      float y1 = (float) (start.y - camPos.y);
      float z1 = (float) (start.z - camPos.z);
      float x2 = (float) (end.x - camPos.x);
      float y2 = (float) (end.y - camPos.y);
      float z2 = (float) (end.z - camPos.z);

      Vec3d dir = end.subtract(start).normalize();
      float nx = (float) dir.x;
      float ny = (float) dir.y;
      float nz = (float) dir.z;

      GL11.glDisable(GL11.GL_DEPTH_TEST);
      GL11.glDepthMask(false);

      VertexConsumer buffer = vcp.getBuffer(RenderLayers.lines());
      Matrix4f matrix = matrices.peek().getPositionMatrix();

      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(nx, ny, nz).lineWidth((int) Math.max(1f, thickness));
      buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(nx, ny, nz).lineWidth((int) Math.max(1f, thickness));

      vcp.draw();

      GL11.glDepthMask(true);
      GL11.glEnable(GL11.GL_DEPTH_TEST);
   }
}
