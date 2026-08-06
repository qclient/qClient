package com.qclient.client;

import com.qclient.client.client.BlockNotifierHudHook;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.gui.ClickGuiScreen;
import com.qclient.client.module.Module;
import com.qclient.client.module.ModuleManager;
import com.qclient.client.module.modules.BlockEspModule;
import com.qclient.client.module.modules.ChunkFinderModule;
import com.qclient.client.module.modules.PearlPredictModule;
import com.qclient.client.module.modules.PlayerEspModule;
import com.qclient.client.module.modules.RotatedDeepslateEspModule;
import com.qclient.client.module.modules.SpawnerEspModule;
import com.qclient.client.module.modules.StorageEspModule;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.ColorSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.module.settings.Setting;
import com.qclient.client.module.settings.StringSetting;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.HashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

public class ConfigManager {

   private Path configPath;
   private static boolean macroTickRegistered = false;

   private Path resolvePath() {
      if (this.configPath == null) {
         this.configPath = FabricLoader.getInstance().getConfigDir()
                 .resolve("bbclient")
                 .resolve("config.json");
      }
      return this.configPath;
   }

   // ==================== ESP HELPER METHODS ====================

    private boolean[] getBlockEnabled(Module m) {
      if (m instanceof StorageEspModule) return ((StorageEspModule) m).blockEnabled;
      if (m instanceof SpawnerEspModule) return ((SpawnerEspModule) m).blockEnabled;
      if (m instanceof RotatedDeepslateEspModule) return ((RotatedDeepslateEspModule) m).blockEnabled;
      if (m instanceof ChunkFinderModule) return ((ChunkFinderModule) m).blockEnabled;
      if (m instanceof PlayerEspModule) return ((PlayerEspModule) m).blockEnabled;
      if (m instanceof BlockEspModule) return ((BlockEspModule) m).blockEnabled;
      if (m instanceof PearlPredictModule) return ((PearlPredictModule) m).blockEnabled;
      return null;
   }

   private int[] getBlockColor(Module m) {
      if (m instanceof StorageEspModule) return ((StorageEspModule) m).blockColor;
      if (m instanceof SpawnerEspModule) return ((SpawnerEspModule) m).blockColor;
      if (m instanceof RotatedDeepslateEspModule) return ((RotatedDeepslateEspModule) m).blockColor;
      if (m instanceof ChunkFinderModule) return ((ChunkFinderModule) m).blockColor;
      if (m instanceof PlayerEspModule) return ((PlayerEspModule) m).blockColor;
      if (m instanceof BlockEspModule) return ((BlockEspModule) m).blockColor;
      if (m instanceof PearlPredictModule) return ((PearlPredictModule) m).blockColor;
      return null;
   }

   private String[] getBlockNames(Module m) {
      if (m instanceof StorageEspModule) return StorageEspModule.BLOCK_NAMES;
      if (m instanceof SpawnerEspModule) return SpawnerEspModule.BLOCK_NAMES;
      if (m instanceof RotatedDeepslateEspModule) return RotatedDeepslateEspModule.BLOCK_NAMES;
      if (m instanceof ChunkFinderModule) return ChunkFinderModule.BLOCK_NAMES;
      if (m instanceof PlayerEspModule) return PlayerEspModule.BLOCK_NAMES;
      if (m instanceof BlockEspModule) return BlockEspModule.BLOCK_NAMES;
      if (m instanceof PearlPredictModule) return PearlPredictModule.BLOCK_NAMES;
      return null;
   }

   // ==================== LOAD ====================

   public void load(ModuleManager moduleManager, GuiManager guiManager) {
      registerMacroTick(guiManager);

      Path path = this.resolvePath();
      if (!Files.exists(path, new LinkOption[0])) return;

      try {
         String content = Files.readString(path);
         if (content.isBlank()) return;

         JsonObject root = JsonParser.parseString(content).getAsJsonObject();

          // ---- Load HUD positions (before modules so onEnable gets saved positions) ----
          if (root.has("hudPositions") && root.get("hudPositions").isJsonObject()) {
             JsonObject hudPosObj = root.getAsJsonObject("hudPositions");
             Map<String, int[]> positions = new HashMap<>();
             for (Map.Entry<String, JsonElement> e : hudPosObj.entrySet()) {
                JsonObject p = e.getValue().getAsJsonObject();
                positions.put(e.getKey(), new int[]{p.get("x").getAsInt(), p.get("y").getAsInt()});
             }
             guiManager.setHudPositions(positions);
          }

          // ---- Load modules ----
          if (root.has("modules") && root.get("modules").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("modules")) {
               JsonObject mo = el.getAsJsonObject();

               String name = mo.get("name").getAsString();
               boolean enabled = mo.get("enabled").getAsBoolean();

               Module m = moduleManager.getByName(name);

               if (m != null) {
                  m.setEnabled(enabled);

                  // Load keybind
                  if (mo.has("keybind")) {
                     m.setKeybind(mo.get("keybind").getAsInt());
                  }

                  // Load settings
                  if (mo.has("settings") && mo.get("settings").isJsonObject()) {
                     JsonObject settingsObj = mo.getAsJsonObject("settings");

                     for (Setting<?> setting : m.getSettings()) {
                        if (settingsObj.has(setting.name)) {

                           if (setting instanceof NumberSetting ns) {
                               ns.setValue(settingsObj.get(setting.name).getAsDouble());

                            } else if (setting instanceof BooleanSetting bs) {
                               bs.set(settingsObj.get(setting.name).getAsBoolean());

                            } else if (setting instanceof StringSetting ss) {
                               ss.set(settingsObj.get(setting.name).getAsString());

                            } else if (setting instanceof ColorSetting cs) {
                               cs.set(settingsObj.get(setting.name).getAsInt());
                               if (settingsObj.has(setting.name + "_rainbow")) {
                                  cs.setRainbow(settingsObj.get(setting.name + "_rainbow").getAsBoolean());
                               }
                            }
                        }
                     }
                  }

                   // ---- Load ESP settings ----
                   if (mo.has("esp_settings")) {
                     JsonObject espObj = mo.getAsJsonObject("esp_settings");
                     String[] names = getBlockNames(m);
                     boolean[] enabledArr = getBlockEnabled(m);
                     int[] colorArr = getBlockColor(m);

                     if (names != null && enabledArr != null && colorArr != null) {
                        for (int i = 0; i < names.length; i++) {
                           if (espObj.has(names[i] + "_en"))
                              enabledArr[i] = espObj.get(names[i] + "_en").getAsBoolean();
                           if (espObj.has(names[i] + "_col"))
                              colorArr[i] = espObj.get(names[i] + "_col").getAsInt();
                        }
                     }
                  }
               }
            }
         }

         // ---- Load panels ----
         if (root.has("panels") && root.get("panels").isJsonObject()) {
            JsonObject panels = root.getAsJsonObject("panels");

            for (Map.Entry<String, JsonElement> e : panels.entrySet()) {
               JsonObject p = e.getValue().getAsJsonObject();

               int x = p.get("x").getAsInt();
               int y = p.get("y").getAsInt();
               boolean collapsed = p.has("collapsed")
                       && p.get("collapsed").getAsBoolean();

               guiManager.setPanelState(
                       e.getKey(),
                       x,
                       y,
                       collapsed
               );
            }
         }

         // ---- Load search panel position ----
         if (root.has("searchPanel") && root.get("searchPanel").isJsonObject()) {
            JsonObject searchPanel = root.getAsJsonObject("searchPanel");
            int sx = searchPanel.get("x").getAsInt();
            int sy = searchPanel.get("y").getAsInt();
            boolean sCollapsed = searchPanel.has("collapsed")
                    && searchPanel.get("collapsed").getAsBoolean();
            ClickGuiScreen.setSearchState(sx, sy, sCollapsed);
         }

          // ---- Load accent color ----
          if (root.has("accentColor")) {
             guiManager.setAccentColor(
                     root.get("accentColor").getAsInt()
             );
          }

           // ---- Load accent rainbow ----
           if (root.has("accentRainbow")) {
              guiManager.setRainbow(
                      root.get("accentRainbow").getAsBoolean()
              );
           }

           // ---- Load menu key ----
           if (root.has("menuKey")) {
              guiManager.setMenuKey(root.get("menuKey").getAsInt());
           }

          // ---- Load GUI scale ----
          if (root.has("guiScale")) {
             guiManager.setGuiScale(
                     root.get("guiScale").getAsDouble()
             );
          }

         // ---- Load block notifier position ----
         if (root.has("blockNotifierX") && root.has("blockNotifierY")) {
            BlockNotifierHudHook.setPosition(
                    root.get("blockNotifierX").getAsInt(),
                    root.get("blockNotifierY").getAsInt()
            );
         }

           // ---- Load macros ----
          if (root.has("macros") && root.get("macros").isJsonArray()) {
            guiManager.getMacros().clear();
            JsonArray macrosArray = root.getAsJsonArray("macros");
            for (JsonElement me : macrosArray) {
               JsonObject macroObj = me.getAsJsonObject();
               String msg = macroObj.get("message").getAsString();
               int key = macroObj.get("keybind").getAsInt();
               guiManager.getMacros().add(new ClickGuiScreen.Macro(msg, key));
            }
         }

      } catch (Exception ex) {
         System.err.println("[QClient] Failed to load config: " + ex.getMessage());
      }
   }

   private void registerMacroTick(GuiManager guiManager) {
      if (macroTickRegistered) return;
      macroTickRegistered = true;
      ClientTickEvents.END_CLIENT_TICK.register(client -> ClickGuiScreen.tickMacros(guiManager));
   }

   // ==================== SAVE ====================

   public void save(ModuleManager moduleManager, GuiManager guiManager) {
      try {
         Path path = this.resolvePath();

         Files.createDirectories(path.getParent());

         JsonObject root = new JsonObject();

         // ---- Save modules ----
         JsonArray arr = new JsonArray();
         for (Module m : moduleManager.getModules()) {

            JsonObject mo = new JsonObject();

            mo.addProperty("name", m.getName());
            mo.addProperty("enabled", m.isEnabled());
            mo.addProperty("keybind", m.getKeybind());

            // Save settings
            JsonObject settingsObj = new JsonObject();
            for (Setting<?> setting : m.getSettings()) {

                if (setting instanceof NumberSetting ns) {
                   settingsObj.addProperty(
                           setting.name,
                           ns.get()
                   );

                } else if (setting instanceof BooleanSetting bs) {
                   settingsObj.addProperty(
                           setting.name,
                           bs.get()
                   );

                } else if (setting instanceof StringSetting ss) {
                   settingsObj.addProperty(
                           setting.name,
                           ss.get()
                   );

                } else if (setting instanceof ColorSetting cs) {
                   settingsObj.addProperty(
                           setting.name,
                           cs.get()
                   );
                   settingsObj.addProperty(
                           setting.name + "_rainbow",
                           cs.isRainbow()
                   );
                }
            }

            if (settingsObj.size() > 0) {
               mo.add("settings", settingsObj);
            }

            // ---- Save ESP settings ----
            String[] names = getBlockNames(m);
            if (names != null) {
               boolean[] enabledArr = getBlockEnabled(m);
               int[] colorArr = getBlockColor(m);
               JsonObject espObj = new JsonObject();
               for (int i = 0; i < names.length; i++) {
                  espObj.addProperty(names[i] + "_en", enabledArr[i]);
                  espObj.addProperty(names[i] + "_col", colorArr[i]);
               }
               mo.add("esp_settings", espObj);
            }

            arr.add(mo);
         }
         root.add("modules", arr);

         // ---- Save panels ----
         JsonObject panels = new JsonObject();
         for (Map.Entry<String, int[]> e : guiManager.getPanelStates().entrySet()) {

            JsonObject p = new JsonObject();
            p.addProperty("x", e.getValue()[0]);
            p.addProperty("y", e.getValue()[1]);
            p.addProperty(
                    "collapsed",
                    e.getValue()[2] == 1
            );
            panels.add(e.getKey(), p);
         }
         root.add("panels", panels);

         // ---- Save search panel position ----
         JsonObject searchPanel = new JsonObject();
         searchPanel.addProperty("x", ClickGuiScreen.getSearchX());
         searchPanel.addProperty("y", ClickGuiScreen.getSearchY());
         searchPanel.addProperty("collapsed", ClickGuiScreen.isSearchCollapsed());
         root.add("searchPanel", searchPanel);

          // ---- Save accent color ----
          root.addProperty(
                  "accentColor",
                  guiManager.getStoredAccentColor()
          );

           // ---- Save accent rainbow ----
           root.addProperty(
                   "accentRainbow",
                   guiManager.isRainbow()
           );

           // ---- Save menu key ----
           root.addProperty(
                   "menuKey",
                   guiManager.getMenuKey()
           );

          // ---- Save GUI scale ----
          root.addProperty(
                  "guiScale",
                  guiManager.getGuiScale()
          );

         // ---- Save block notifier position ----
         root.addProperty("blockNotifierX", BlockNotifierHudHook.getPosX());
         root.addProperty("blockNotifierY", BlockNotifierHudHook.getPosY());

          // ---- Save HUD positions ----
          JsonObject hudPositions = new JsonObject();
          for (Map.Entry<String, int[]> e : guiManager.getHudPositions().entrySet()) {
             JsonObject pos = new JsonObject();
             pos.addProperty("x", e.getValue()[0]);
             pos.addProperty("y", e.getValue()[1]);
             hudPositions.add(e.getKey(), pos);
          }
          root.add("hudPositions", hudPositions);

          // ---- Save macros ----
          JsonArray macrosArray = new JsonArray();
         for (ClickGuiScreen.Macro macro : guiManager.getMacros()) {
            JsonObject mo = new JsonObject();
            mo.addProperty("message", macro.message);
            mo.addProperty("keybind", macro.keybind);
            macrosArray.add(mo);
         }
         root.add("macros", macrosArray);

         Files.writeString(
                 path,
                 root.toString(),
                 StandardOpenOption.CREATE,
                 StandardOpenOption.TRUNCATE_EXISTING
         );

      } catch (Exception ex) {
         System.err.println("[QClient] Failed to save config: " + ex.getMessage());
      }
   }

   public Path getConfigPath() {
      return this.resolvePath();
   }

   public void resetToDefaults(ModuleManager moduleManager, GuiManager guiManager) {

      try {
         Path path = resolvePath();

         if (Files.exists(path)) {
            Files.delete(path);
         }

         // Reset modules
         for (Module module : moduleManager.getModules()) {
            module.setEnabled(false);
            module.setKeybind(-1);
            for (Setting<?> setting : module.getSettings()) {
               setting.reset();
            }
         }

         // Reset accent color
         guiManager.setAccentColor(
                 0xFFAA99DD
         );

         // Reset menu key
         guiManager.setMenuKey(GLFW.GLFW_KEY_RIGHT_SHIFT);

         // Reset search panel position
         ClickGuiScreen.setSearchState(20, 160, false);

         // Reset block notifier position
         BlockNotifierHudHook.setPosition(-1, 8);

         // Reset macros to default
         guiManager.getMacros().clear();
         guiManager.getMacros().add(new ClickGuiScreen.Macro("Hello", GLFW.GLFW_KEY_UNKNOWN));
         guiManager.getMacros().add(new ClickGuiScreen.Macro("GG", GLFW.GLFW_KEY_UNKNOWN));

      } catch (Exception e) {
         e.printStackTrace();
      }
   }
}