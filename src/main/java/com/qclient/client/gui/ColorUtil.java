package com.qclient.client.gui;

import net.minecraft.util.math.MathHelper;

/**
 * Flat theme color helpers. Zero custom rendering to prevent lag.
 */
public final class ColorUtil {

   // Flat Theme matching reference
   public static final int HEADER_BG      = 0xFF17181C; // Darker strip at the top of each panel
   public static final int BG_PANEL       = 0xFF232429; // Lighter body behind the module rows
   public static final int HEADER_SEPARATOR = 0xFF3A3B40; // Gray line separating header from rows
   public static final int PANEL_DIVIDER  = 0xFF000000; // Hairline seam between adjacent panels
   public static final int HEADER_TEXT    = 0xFF6FE86B; // Green category title text
   public static final int ACCENT         = 0xFFCC2B33; // Red accent
   public static final int TEXT_ON        = 0xFFEDEDF2; // Off-white row text
   public static final int TEXT_OFF       = 0xFF7A7A82; // Muted gray when disabled
   public static final int HOVER_ROW      = 0x33FFFFFF; // Translucent row hover
   public static final int TOGGLE_OFF     = 0xFF2C2D31; // Dark gray toggle track (off)
   public static final int KEYBIND_TEXT   = 0xFF7A7A82; // Gray keybind text
   public static final int TOGGLE_ON      = 0xFFCC2B33; // Red toggle track (on)
   public static final int TOGGLE_KNOB    = 0xFFFFFFFF; // White diamond knob, on or off

   private ColorUtil() {}

   public static int withAlpha(int argb, int alpha) {
      alpha = MathHelper.clamp(alpha, 0, 255);
      return (alpha << 24) | (argb & 0x00FFFFFF);
   }
}