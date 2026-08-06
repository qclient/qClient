package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.lwjgl.glfw.GLFW;

public class FullbrightModule extends Module {
   private int previousNightVisionLevel = -1;
   private boolean hadNightVision = false;

   public FullbrightModule() {
      super("Full Bright", "Gives permanent night vision", Category.PLAYER);
   }

   @Override
   public void onEnable() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;

      StatusEffectInstance existing = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
      if (existing != null) {
         hadNightVision = true;
         previousNightVisionLevel = existing.getAmplifier();
      }

      mc.player.addStatusEffect(new StatusEffectInstance(
              StatusEffects.NIGHT_VISION,
              StatusEffectInstance.INFINITE,
              0,
              true,
              false
      ));
   }

   @Override
   public void onDisable() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) return;

      if (!hadNightVision) {
         mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
      } else {
         mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
         if (previousNightVisionLevel >= 0) {
            mc.player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION,
                    StatusEffectInstance.INFINITE,
                    previousNightVisionLevel,
                    true,
                    false
            ));
         }
      }
   }

   @Override
   public void onTick() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || !this.isEnabled()) return;

      if (!mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
         mc.player.addStatusEffect(new StatusEffectInstance(
                 StatusEffects.NIGHT_VISION,
                 StatusEffectInstance.INFINITE,
                 0,
                 true,
                 false
         ));
      }
   }
}