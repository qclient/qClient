package com.qclient.client.module;

import com.qclient.client.module.modules.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Maintains the registered set of modules and provides lookup/filter helpers.
 */
public class ModuleManager {

   private final List<Module> modules = new ArrayList<>();
   private final Map<Integer, Boolean> keyStates = new HashMap<>();

   /** Registers the default set of BBQ Client modules. */
   public void registerDefaults() {
      register(new ChunkFinderModule());
      register(new HudModule());
      register(new FullbrightModule());
      register(new RotatedDeepslateEspModule());
      register(new StorageEspModule());
      register(new PlayerEspModule());
      register(new SpawnerEspModule());
      register(new FastPlaceModule());
      register(new FreelookModule());
      register(new CompassHudModule());
      register(new RegionMapModule());
      register(new PearlPredictModule());
      register(new SwingSpeedModule());
      register(new DonutMonitorModule());
      register(new NicknameModule());
      register(new FreecamModule());
      register(new FakePayModule());
      register(new BlockEspModule());
      register(new FakeStatsModule());
      register(new NameTagsModule());
      register(new OldRtpModule());
      register(new FakeStashEspModule());
      register(new AutoToolModule());
      register(new AutoTotemModule());
      register(new HoverTotemModule());
      register(new AnchorMacroModule());
      register(new AutoCrystalModule());
       register(new PotionsHudModule());
       register(new EnabledModulesModule());
       register(new SpotifyHudModule());

      ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
         Module freecam = getByName("Freecam");
         if (freecam != null && freecam.isEnabled()) {
            freecam.toggle();
         }

         Module freelook = getByName("Freelook");
         if (freelook != null && freelook.isEnabled()) {
            freelook.toggle();
         }
      });
   }

   public void register(Module module) {
      modules.add(module);
   }

   public List<Module> getModules() {
      return Collections.unmodifiableList(modules);
   }

   /** Returns modules belonging to the given category, preserving registration order. */
   public List<Module> getByCategory(Category category) {
      return modules.stream()
              .filter(m -> m.getCategory() == category)
              .collect(Collectors.toList());
   }

   /**
    * Returns modules whose name contains the given (lowercased) query,
    * searching across all categories. Used by the SEARCH panel.
    */
   public List<Module> search(String query) {
      String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
      if (q.isEmpty()) return Collections.emptyList();
      return modules.stream()
              .filter(m -> m.getName().toLowerCase(Locale.ROOT).contains(q))
              .collect(Collectors.toList());
   }

   public Module getByName(String name) {
      return modules.stream()
              .filter(m -> m.getName().equalsIgnoreCase(name))
              .findFirst()
              .orElse(null);
   }

   /**
    * Retrieves a module by its class type.
    */
   @SuppressWarnings("unchecked")
   public <T extends Module> T getByClass(Class<T> clazz) {
      return (T) modules.stream()
              .filter(m -> m.getClass() == clazz)
              .findFirst()
              .orElse(null);
   }

   /**
    * Handles keybind presses - called from the main tick loop
    */
   public void handleKeybinds() {
      MinecraftClient mc = MinecraftClient.getInstance();

      if (mc.player == null || mc.currentScreen != null) {
         return; // Don't process keybinds if in a GUI or not in game
      }

      long handle = mc.getWindow().getHandle();

      for (Module module : getModules()) {
         int keybind = module.getKeybind();

         if (keybind == GLFW.GLFW_KEY_UNKNOWN) {
            continue;
         }

         boolean pressed = GLFW.glfwGetKey(handle, keybind) == GLFW.GLFW_PRESS;
         boolean wasPressed = keyStates.getOrDefault(keybind, false);

         // Only toggle on the initial press
         if (pressed && !wasPressed) {
            module.toggle();

            // Enforce mutual exclusivity for camera modules
            if (module.isEnabled()) {
               if (module.getName().equalsIgnoreCase("Freecam")) {
                  Module freelook = getByName("Freelook");
                  if (freelook != null && freelook.isEnabled()) {
                     freelook.toggle();
                  }
               } else if (module.getName().equalsIgnoreCase("Freelook")) {
                  Module freecam = getByName("Freecam");
                  if (freecam != null && freecam.isEnabled()) {
                     freecam.toggle();
                  }
               }
            }
         }

         keyStates.put(keybind, pressed);
      }
   }

   /** Ticks every enabled module each client tick. */
   public void onTick() {
      // Process keybinds first
      handleKeybinds();

      // Then process module ticks
      for (Module module : getModules()) {
         if (module.isEnabled()) {
            module.onTick();
         }
      }
   }
}