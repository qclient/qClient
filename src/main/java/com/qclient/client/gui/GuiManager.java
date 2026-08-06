package com.qclient.client.gui;

import com.qclient.client.ConfigManager;
import com.qclient.client.module.Category;
import com.qclient.client.module.ModuleManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW; // <- ADD THIS IMPORT

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Owns the ClickGUI open/close state, animates a fade/slide smoothly using delta-time,
 * and routes mouse/keyboard input through a ClickGuiScreen when open.
 */
public class GuiManager {

   private final ModuleManager moduleManager;
   private final ConfigManager configManager;

   private Screen screen;
   private boolean open;

   private float animProgress = 0f;
   private boolean animTarget = false;
   private long lastTime = System.currentTimeMillis();

   private final Map<String, int[]> panelStates = new HashMap<>();

   private static final int DEFAULT_X = 40;
   private static final int DEFAULT_Y = 32;

   private static final int PANEL_SPACING = 160;
    private static final int PANEL_WIDTH = 100;

    // ---- HUD Drag Lock ----
    private static boolean hudDragLock = false;

    public static boolean isHudDragLocked() {
        return hudDragLock;
    }

    public static void setHudDragLock(boolean locked) {
        hudDragLock = locked;
    }


    private static final Category[] LAYOUT_CATS = {
            Category.DONUT,
            Category.COMBAT,
            Category.PLAYER,
            Category.RENDER,
            Category.QCLIENT
    };

   public static final int DEFAULT_ACCENT_COLOR = 0xFFAA99DD;
   private int accentColor = DEFAULT_ACCENT_COLOR;
   private boolean rainbow = false;

   private int menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;

   public int getMenuKey() {
      return menuKey;
   }

   public void setMenuKey(int key) {
      menuKey = key;
   }

    private double guiScale = 1.0;

    // ---- HUD Positions ----
   private final Map<String, int[]> hudPositions = new HashMap<>();

   public int[] getHudPosition(String moduleName, int defaultX, int defaultY) {
      return hudPositions.computeIfAbsent(moduleName, k -> new int[]{defaultX, defaultY});
   }

   public void setHudPosition(String moduleName, int x, int y) {
      hudPositions.put(moduleName, new int[]{x, y});
      configManager.save(moduleManager, this);
   }

   public Map<String, int[]> getHudPositions() {
      return hudPositions;
   }

   public void setHudPositions(Map<String, int[]> positions) {
      hudPositions.clear();
      hudPositions.putAll(positions);
   }

    // ---- Macros ----
   private List<ClickGuiScreen.Macro> macros = new ArrayList<>();

   public GuiManager(ModuleManager moduleManager, ConfigManager configManager) {
      this.moduleManager = moduleManager;
      this.configManager = configManager;
      initDefaultPositions();
      // Initialize with some default macros
      macros.add(new ClickGuiScreen.Macro("Hello", GLFW.GLFW_KEY_UNKNOWN));
      macros.add(new ClickGuiScreen.Macro("GG", GLFW.GLFW_KEY_UNKNOWN));
   }

   private void initDefaultPositions() {
      int screenWidth = 854;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && mc.getWindow() != null) {
         screenWidth = mc.getWindow().getScaledWidth();
      }

      // Calculate total width: (Number of panels * width) + (Number of gaps * gap size)
      // There are (LAYOUT_CATS.length - 1) gaps between panels
      int totalWidth = (LAYOUT_CATS.length * PANEL_WIDTH) + ((LAYOUT_CATS.length - 1) * PANEL_SPACING);
      int startX = (screenWidth - totalWidth) / 2;

      int i = 0;
      for (Category category : LAYOUT_CATS) {
         // Calculate position: start + (index * (width + gap))
         panelStates.put(
                 category.getDisplayName(),
                 new int[]{
                         startX + (i * (PANEL_WIDTH + PANEL_SPACING)),
                         DEFAULT_Y,
                         0
                 }
         );
         i++;
      }
   }

   public Map<String, int[]> getPanelStates() {
      return panelStates;
   }

    public int getAccentColor() {
        if (rainbow) {
            return 0xFF000000 | getRainbowColor(System.currentTimeMillis());
        }
        return accentColor;
    }

    public static int getRainbowColor(long timeMs) {
        float hue = ((timeMs % 5000) / 5000f);
        return java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f) & 0xFFFFFF;
    }

    public boolean isRainbow() {
        return rainbow;
    }

    public void setRainbow(boolean rainbow) {
        this.rainbow = rainbow;
    }

    public void setAccentColor(int color) {
      accentColor = color;
    }

    public int getStoredAccentColor() {
       return accentColor;
    }

    public double getGuiScale() {
       return guiScale;
    }

    public void setGuiScale(double scale) {
       this.guiScale = Math.max(0.1, Math.min(10.0, scale));
    }

    public void resetToDefaults() {
      panelStates.clear();
      hudPositions.clear();
      initDefaultPositions();
      accentColor = DEFAULT_ACCENT_COLOR;
      rainbow = false;
      guiScale = 1.0;
      menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
      macros.clear();
      macros.add(new ClickGuiScreen.Macro("Hello", GLFW.GLFW_KEY_UNKNOWN));
      macros.add(new ClickGuiScreen.Macro("GG", GLFW.GLFW_KEY_UNKNOWN));
   }

   public int[] getPanelState(Category category) {
      return panelStates.computeIfAbsent(
              category.getDisplayName(),
              k -> new int[]{
                      DEFAULT_X,
                      DEFAULT_Y,
                      0
              }
      );
   }

   public void setPanelState(String name, int x, int y, boolean collapsed) {
      panelStates.put(
              name,
              new int[]{
                      x,
                      y,
                      collapsed ? 1 : 0
              }
      );
   }

   public void setPanelState(Category category, int x, int y, boolean collapsed) {
      setPanelState(category.getDisplayName(), x, y, collapsed);
   }

   // ---- Macro getter/setter ----
   public List<ClickGuiScreen.Macro> getMacros() {
      return macros;
   }

   public void setMacros(List<ClickGuiScreen.Macro> macros) {
      this.macros = macros;
   }

   public void toggle() {
      MinecraftClient mc = MinecraftClient.getInstance();

      if (!open) {
         if (mc == null || mc.world == null || mc.isInSingleplayer()) {
            return;
         }
      }

      open = !open;
      animTarget = open;

      if (mc != null) {
         if (open) {
            mc.setScreen(null);
            screen = new ClickGuiScreen(
                    this,
                    moduleManager,
                    configManager
            );
            mc.setScreen(screen);
         } else {
            if (mc.currentScreen instanceof ClickGuiScreen) {
               mc.setScreen(null);
            }
            screen = null;
         }
      }
   }

   public boolean isOpen() {
      return open || animProgress > 0.001f;
   }

   public float getAnimProgress() {
      return animProgress;
   }

   public void close() {
      open = false;
      animTarget = false;
      animProgress = 0f;

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && mc.currentScreen instanceof ClickGuiScreen) {
         mc.setScreen(null);
      }
      screen = null;
   }

   private void updateAnimation() {
      long now = System.currentTimeMillis();
      float delta = (now - lastTime) / 1000f;
      lastTime = now;

      if (delta > 0.1f) {
         delta = 0.1f;
      }

      float speed = 12.0f;
      float factor = (float) (1.0f - Math.pow(1.0f - speed * delta, 2));

      if (animTarget) {
         animProgress += (1.0f - animProgress) * factor;
         if (animProgress > 0.999f) {
            animProgress = 1.0f;
         }
      } else {
         animProgress += (0.0f - animProgress) * factor;
         if (animProgress < 0.001f) {
            animProgress = 0f;
            if (!open && screen != null) {
               MinecraftClient mc = MinecraftClient.getInstance();
               if (mc != null && mc.currentScreen instanceof ClickGuiScreen) {
                  mc.setScreen(null);
               }
               screen = null;
            }
         }
      }
   }

   public void render(DrawContext context) {
      updateAnimation();

      if (!isOpen()) {
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.player == null) {
         return;
      }

      if (screen instanceof ClickGuiScreen clickGui) {
         clickGui.drawOverlay(context, animProgress);
      }
   }
}