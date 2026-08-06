package com.qclient.client.module;

import com.qclient.client.module.settings.Setting;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.Camera;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Module {
   private final String name;
   private final String description;
   private final Category category;
   private boolean enabled;
   private int keybind = GLFW.GLFW_KEY_UNKNOWN;
   private boolean hiddenFromGui = false;

   // ---- Settings system ----
   private final List<Setting<?>> settings = new ArrayList<>();

   public Module(String name, String description, Category category) {
      this.name = name;
      this.description = description;
      this.category = category;
      this.enabled = false;
   }

   public void toggle() {
      this.enabled = !this.enabled;
      if (this.enabled) {
         onEnable();
      } else {
         onDisable();
      }
   }

   public void onEnable() {
      // Override this in your modules
   }

   public void onDisable() {
      // Override this in your modules
   }

   public void onTick() {
      // Override this in your modules
   }

   // ---- Modern 3D Rendering Method ----
   @SuppressWarnings("unused")
   public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
      // Override this in individual modules (e.g., ESP, Tracers) to draw in the world
   }

   // ---- Settings methods ----
   public void addSetting(Setting<?> setting) {
      settings.add(setting);
   }

   public List<Setting<?>> getSettings() {
      return settings;
   }

   @SuppressWarnings("unused")
   public Setting<?> getSettingByName(String name) {
      for (Setting<?> s : settings) {
         if (s.name.equalsIgnoreCase(name)) return s;
      }
      return null;
   }

   // ---- Reset all settings to their default values ----
   @SuppressWarnings("unused")
   public void resetSettings() {
      for (Setting<?> s : settings) {
         s.reset();
      }
   }

   // --- Keybind Methods ---
   public int getKeybind() {
      return keybind;
   }

   public void setKeybind(int keybind) {
      this.keybind = keybind;
   }

    public String getKeybindName() {
       return getKeyName(keybind);
    }

    private static final Map<Integer, String> KEY_NAMES = new HashMap<>();
    static {
       KEY_NAMES.put(GLFW.GLFW_KEY_SPACE, "Space");
       KEY_NAMES.put(GLFW.GLFW_KEY_ESCAPE, "Esc");
       KEY_NAMES.put(GLFW.GLFW_KEY_ENTER, "Enter");
       KEY_NAMES.put(GLFW.GLFW_KEY_TAB, "Tab");
       KEY_NAMES.put(GLFW.GLFW_KEY_BACKSPACE, "Backspace");
       KEY_NAMES.put(GLFW.GLFW_KEY_INSERT, "Insert");
       KEY_NAMES.put(GLFW.GLFW_KEY_DELETE, "Delete");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT, "Right Arrow");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT, "Left Arrow");
       KEY_NAMES.put(GLFW.GLFW_KEY_DOWN, "Down Arrow");
       KEY_NAMES.put(GLFW.GLFW_KEY_UP, "Up Arrow");
       KEY_NAMES.put(GLFW.GLFW_KEY_PAGE_UP, "Page Up");
       KEY_NAMES.put(GLFW.GLFW_KEY_PAGE_DOWN, "Page Down");
       KEY_NAMES.put(GLFW.GLFW_KEY_HOME, "Home");
       KEY_NAMES.put(GLFW.GLFW_KEY_END, "End");
       KEY_NAMES.put(GLFW.GLFW_KEY_CAPS_LOCK, "Caps Lock");
       KEY_NAMES.put(GLFW.GLFW_KEY_SCROLL_LOCK, "Scroll Lock");
       KEY_NAMES.put(GLFW.GLFW_KEY_NUM_LOCK, "Num Lock");
       KEY_NAMES.put(GLFW.GLFW_KEY_PRINT_SCREEN, "Print Screen");
       KEY_NAMES.put(GLFW.GLFW_KEY_PAUSE, "Pause");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT_SHIFT, "Left Shift");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT_CONTROL, "Left Control");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT_ALT, "Left Alt");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT_SUPER, "Left Super");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT_SHIFT, "Right Shift");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT_CONTROL, "Right Control");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT_ALT, "Right Alt");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT_SUPER, "Right Super");
       KEY_NAMES.put(GLFW.GLFW_KEY_APOSTROPHE, "'");
       KEY_NAMES.put(GLFW.GLFW_KEY_SEMICOLON, ";");
       KEY_NAMES.put(GLFW.GLFW_KEY_EQUAL, "=");
       KEY_NAMES.put(GLFW.GLFW_KEY_COMMA, ",");
       KEY_NAMES.put(GLFW.GLFW_KEY_MINUS, "-");
       KEY_NAMES.put(GLFW.GLFW_KEY_PERIOD, ".");
       KEY_NAMES.put(GLFW.GLFW_KEY_SLASH, "/");
       KEY_NAMES.put(GLFW.GLFW_KEY_LEFT_BRACKET, "[");
       KEY_NAMES.put(GLFW.GLFW_KEY_BACKSLASH, "\\");
       KEY_NAMES.put(GLFW.GLFW_KEY_RIGHT_BRACKET, "]");
       KEY_NAMES.put(GLFW.GLFW_KEY_GRAVE_ACCENT, "`");
       KEY_NAMES.put(GLFW.GLFW_KEY_WORLD_1, "World 1");
       KEY_NAMES.put(GLFW.GLFW_KEY_WORLD_2, "World 2");
       for (int i = 0; i <= 9; i++) KEY_NAMES.put(GLFW.GLFW_KEY_KP_0 + i, "Num " + i);
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_DECIMAL, "Num .");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_DIVIDE, "Num /");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_MULTIPLY, "Num *");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_SUBTRACT, "Num -");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_ADD, "Num +");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_ENTER, "Num Enter");
       KEY_NAMES.put(GLFW.GLFW_KEY_KP_EQUAL, "Num =");
       for (int i = 1; i <= 25; i++) KEY_NAMES.put(GLFW.GLFW_KEY_F1 + (i - 1), "F" + i);
    }

    public static String getKeyName(int key) {
       if (key == GLFW.GLFW_KEY_UNKNOWN) return "None";
       String mapped = KEY_NAMES.get(key);
       if (mapped != null) return mapped;
       String name = GLFW.glfwGetKeyName(key, 0);
       return name != null ? name : "Key " + key;
    }

    // --- Getters and Setters ---
    public boolean isEnabled() { return enabled; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }

    public boolean isHiddenFromGui() { return hiddenFromGui; }
    public void setHiddenFromGui(boolean hidden) { this.hiddenFromGui = hidden; }

   public void setEnabled(boolean enabled) {
      if (this.enabled != enabled) {
         this.enabled = enabled;
         if (enabled) {
            onEnable();
         } else {
            onDisable();
         }
      }
   }
}