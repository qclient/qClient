// ============================================================
// FILE: PlayerEspModule.java - FOR 1.21.1 + TRACERS CHECKBOX
// ============================================================
package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.Objects;

public class PlayerEspModule extends Module {

   private final MinecraftClient mc = MinecraftClient.getInstance();
   private boolean registered = false;

   public boolean boxEnabled = true;
   public boolean fillEnabled = true;
   public boolean nameTagsEnabled = true;
   public boolean teamColorEnabled = true;
   public boolean onlyVisible = false;
   public boolean onlySneaking = false;
   public boolean onlySprinting = false;
   public double maxRange = 128.0;

   public int outlineAlpha = 255;
   public int fillAlpha = 120;
   public int nameAlpha = 255;

   private static final double EXPANSION = 0.025;
   private static final double NAME_OFFSET = 0.35;

   // Scale factor used to convert the user-facing width value into the
   // pixel-ish width value glLineWidth expects. Chosen so
   // that the default of 20 maps to a visible ~2px line (glLineWidth is
   // clamped to >= 1px in RenderUtils regardless).
   private static final float TRACER_WIDTH_SCALE = 10f;

   public final BooleanSetting tracersEnabled = new BooleanSetting("Tracers", "Draws lines from you to players", true, false);
   public final NumberSetting tracerWidth = new NumberSetting("Tracer Width", "Width of the line drawn to players", 20.0, 1.0, 100.0, 1.0);
   public final BooleanSetting configureBlocks = new BooleanSetting("Configure", "Open menu to edit colors", false, false);

   // Block settings stored in arrays to match configuration architecture
   public final boolean[] blockEnabled;
   public final int[] blockColor;

   // Expanded the hardcoded color states into the GUI array architecture
   public static final String[] BLOCK_NAMES = new String[]{
           "Neutral Player",
           "Ally Player",
           "Enemy Player",
           "Sneaking Player",
           "Sprinting Player"
   };

   public PlayerEspModule() {
      super("Player ESP", "Highlights players with boxes, fills, and nametags through walls", Category.RENDER);
      addSetting(tracersEnabled);
      addSetting(tracerWidth);
      addSetting(configureBlocks);

      blockEnabled = new boolean[BLOCK_NAMES.length];
      blockColor = new int[BLOCK_NAMES.length];

      // Default all states to enabled
      for (int i = 0; i < blockEnabled.length; i++) {
         blockEnabled[i] = true;
      }

      // Default colors for each state
      blockColor[0] = 0xFFFFFFFF; // Neutral (White)
      blockColor[1] = 0xFF55FF55; // Ally (Green)
      blockColor[2] = 0xFFFF5555; // Enemy (Red)
      blockColor[3] = 0xFFFFAA00; // Sneaking (Orange)
      blockColor[4] = 0xFF55FFFF; // Sprinting (Aqua)
   }

   @Override
   public void onEnable() {
      if (!registered) {
         WorldRenderEvents.BEFORE_TRANSLUCENT.register(this::render);
         registered = true;
      }
   }

   @Override
   public void onDisable() {}

   private void render(WorldRenderContext context) {
      if (!this.isEnabled()) return;
      if (mc.player == null || mc.world == null) return;

      MatrixStack matrices = context.matrices();
      VertexConsumerProvider.Immediate vcp = (VertexConsumerProvider.Immediate) context.consumers();
      if (matrices == null || vcp == null) return;

      Vec3d camPos = context.gameRenderer().getCamera().getCameraPos();
      double maxDistSq = maxRange * maxRange;

      for (PlayerEntity player : mc.world.getPlayers()) {
         if (!shouldRenderPlayer(player, maxDistSq)) continue;

         // Get the index for the player's current state and check GUI toggle
         int stateIndex = getPlayerStateIndex(player);
         if (!blockEnabled[stateIndex]) continue;

         Box box = player.getBoundingBox().offset(-camPos.x, -camPos.y, -camPos.z);
         Box expanded = box.expand(EXPANSION);

         int color = blockColor[stateIndex];
         int fillColor = (fillAlpha << 24) | (color & 0x00FFFFFF);
         int outlineColor = (outlineAlpha << 24) | (color & 0x00FFFFFF);

         if (fillEnabled) {
            RenderUtils.drawFilledBoxSeeThrough(matrices, vcp, expanded, fillColor);
         }
         if (boxEnabled) {
            RenderUtils.drawOutlineBoxSeeThrough(matrices, vcp, expanded, outlineColor);
         }

         // Draw Tracers
         if (tracersEnabled.isEnabled()) {

            Vec3d end = new Vec3d(
                    player.getBoundingBox().getCenter().x,
                    player.getBoundingBox().getCenter().y,
                    player.getBoundingBox().getCenter().z
            );

            org.joml.Vector3f forward = new org.joml.Vector3f(0, 0, -1);

            mc.gameRenderer.getCamera()
                    .getRotation()
                    .transform(forward);

            Vec3d start = mc.gameRenderer.getCamera()
                    .getCameraPos()
                    .add(
                            forward.x() * 0.2,
                            forward.y() * 0.2,
                            forward.z() * 0.2
                    );

            float width = (float) (tracerWidth.get() / TRACER_WIDTH_SCALE);

            RenderUtils.drawTracerLine(
                    matrices,
                    vcp,
                    start,
                    end,
                    (255 << 24) | (color & 0x00FFFFFF),
                    width
            );
         }

         // Draw Nametags
         if (nameTagsEnabled) {
            Vec3d pos = player.getEntityPos();
            double ex = pos.x - camPos.x;
            double ey = pos.y - camPos.y + player.getHeight() + NAME_OFFSET;
            double ez = pos.z - camPos.z;

            String name = player.getName().getString();
            int nameColor = (nameAlpha << 24) | (color & 0x00FFFFFF);

            drawNameTag(matrices, vcp, name, ex, ey, ez, nameColor);
         }
      }

      // DRAW EVERYTHING ALL AT ONCE AT THE END (Prevents crashing)
      vcp.draw();
   }

   private boolean shouldRenderPlayer(PlayerEntity player, double maxDistSq) {
      if (player == mc.player) return false;
      if (player.isInvisible()) return false;
      if (mc.player.squaredDistanceTo(player) > maxDistSq) return false;

      if (onlyVisible && !mc.player.canSee(player)) return false;
      if (onlySneaking && !player.isSneaking()) return false;
      if (onlySprinting && !player.isSprinting()) return false;

      return true;
   }

   // Replaced getPlayerColor with index mapping for the BLOCK_NAMES array
   private int getPlayerStateIndex(PlayerEntity player) {
      if (teamColorEnabled) {
         if (player.getScoreboardTeam() != null && mc.player.getScoreboardTeam() != null) {
            if (Objects.equals(player.getScoreboardTeam().getName(), mc.player.getScoreboardTeam().getName())) {
               return 1; // Ally Player
            }
         }
      }

      if (player.getAttacker() == mc.player || mc.player.getAttacker() == player) {
         return 2; // Enemy Player
      }

      if (player.isSneaking()) return 3; // Sneaking Player
      if (player.isSprinting()) return 4; // Sprinting Player

      return 0; // Neutral Player
   }

   private void drawNameTag(MatrixStack matrices, VertexConsumerProvider.Immediate vcp, String name, double x, double y, double z, int color) {
      if (matrices == null || vcp == null) return;

      TextRenderer tr = mc.textRenderer;
      if (tr == null) return;

      Text text = Text.literal(name);
      float r = ((color >> 16) & 0xFF) / 255.0F;
      float g = ((color >> 8) & 0xFF) / 255.0F;
      float b = (color & 0xFF) / 255.0F;
      float a = ((color >> 24) & 0xFF) / 255.0F;
      int rgb = new Color(r, g, b, a).getRGB();

      matrices.push();
      matrices.translate(x, y, z);
      matrices.multiply(mc.gameRenderer.getCamera().getRotation());
      matrices.scale(-0.025f, -0.025f, 0.025f);

      int w = tr.getWidth(text);
      int h = tr.fontHeight;

      int bgColor = 0x88000000;
      tr.draw(text, -w/2f - 2, -h/2f - 2, rgb, true,
              matrices.peek().getPositionMatrix(), vcp,
              TextRenderer.TextLayerType.SEE_THROUGH, bgColor, 0x88000000);

      tr.draw(text, -w/2f, -h/2f, rgb, true,
              matrices.peek().getPositionMatrix(), vcp,
              TextRenderer.TextLayerType.SEE_THROUGH, 0, 0);

      matrices.pop();
   }
}