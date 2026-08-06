package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting; // Make sure this import matches your codebase
import com.qclient.client.module.settings.NumberSetting;

public class FastPlaceModule extends Module {
   public static FastPlaceModule INSTANCE;

   public final NumberSetting tickDelay = new NumberSetting("TickDelay", "Placement cooldown", 0.0, 0, 4, 1);

   // Added the boolean setting here
   public final BooleanSetting affectItems = new BooleanSetting("AffectItems", "Applies fast place to usable items", true);

   public FastPlaceModule() {
      super("Fast Place", "Allows you to use items at very high speeds.", Category.PLAYER);
      addSetting(tickDelay);
      addSetting(affectItems); // Register the new setting
      INSTANCE = this;
   }

   public int getCooldown() {
      return tickDelay.get().intValue();
   }

   // Added a quick helper method to check the setting
   public boolean shouldAffectItems() {
      return affectItems.get(); // Adjust this if your getter is named differently (e.g., .isEnabled() or .getValue())
   }
}