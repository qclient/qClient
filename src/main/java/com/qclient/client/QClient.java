package com.qclient.client;

import com.qclient.client.gui.GuiManager;
import com.qclient.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class QClient implements ClientModInitializer {
   private static QClient instance;
   private ModuleManager moduleManager;
   private GuiManager guiManager;
   private ConfigManager configManager;

   @SuppressWarnings("unused")
   private boolean paidOnJoin = false;
   @SuppressWarnings("unused")
   private int joinTicks = 0;

   @Override
   @SuppressWarnings("deprecation")
   public void onInitializeClient() {
      instance = this;

      this.configManager = new ConfigManager();
      this.moduleManager = new ModuleManager();
      this.guiManager = new GuiManager(this.moduleManager, this.configManager);
      this.moduleManager.registerDefaults();
      this.configManager.load(this.moduleManager, this.guiManager);

      KeybindHandler keybindHandler = new KeybindHandler(this.guiManager);
      ClientTickEvents.END_CLIENT_TICK.register(keybindHandler);

      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         this.moduleManager.onTick();
      });

      ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
         paidOnJoin = false;
         joinTicks = 0;
      });

      HudRenderCallback.EVENT.register((context, tickCounter) -> this.guiManager.render(context));
   }

   public static QClient getInstance() {
      return instance;
   }

   public ModuleManager getModuleManager() {
      return this.moduleManager;
   }

   public GuiManager getGuiManager() {
      return this.guiManager;
   }

   public ConfigManager getConfigManager() {
      return this.configManager;
   }
}
