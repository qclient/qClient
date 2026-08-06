package com.qclient.client;

import com.qclient.client.gui.GuiManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * Listens for the configured menu key each client tick and toggles the ClickGUI open/closed.
 *
 * The default is Right Shift (GLFW_KEY_RIGHT_SHIFT), changeable from the ClickGUI's
 * "Menu Keybind" row. We use a one-shot edge trigger (wasPressed last tick) so holding
 * the key doesn't open/close repeatedly.
 */
public class KeybindHandler implements ClientTickEvents.EndTick {

   private final GuiManager guiManager;
   private boolean wasPressed = false;

   public KeybindHandler(GuiManager guiManager) {
      this.guiManager = guiManager;
   }

   @Override
   public void onEndTick(MinecraftClient client) {
      long handle = client.getWindow().getHandle();
      int menuKey = guiManager.getMenuKey();
      if (menuKey == GLFW.GLFW_KEY_UNKNOWN) {
         wasPressed = false;
         return;
      }
      boolean pressed = GLFW.glfwGetKey(handle, menuKey) == GLFW.GLFW_PRESS;

      if (pressed && !wasPressed) {
         guiManager.toggle();
      }
      wasPressed = pressed;
   }
}