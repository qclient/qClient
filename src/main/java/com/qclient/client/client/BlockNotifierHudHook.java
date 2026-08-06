package com.qclient.client.client;

import com.qclient.client.QClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

public final class BlockNotifierHudHook {

    // Keep these so ConfigManager doesn't crash
    private static int posX = 0;
    private static int posY = -1;

    public static void setPosition(int x, int y) {
        posX = x;
        posY = y;
    }
    public static int getPosX() { return posX; }
    public static int getPosY() { return posY; }

    private BlockNotifierHudHook() {}

    public static void notify(ItemStack icon, String blockName, BlockPos pos, int color) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        int accentColor = QClient.getInstance().getGuiManager().getAccentColor();

        // Convert accentColor (ARGB/RGB) into a TextColor that Minecraft's Style system accepts
        int rgb = accentColor & 0xFFFFFF;
        Style accentStyle = Style.EMPTY.withColor(TextColor.fromRgb(rgb));
        Style darkGray = Style.EMPTY.withColor(Formatting.DARK_GRAY); // &8
        Style gray = Style.EMPTY.withColor(Formatting.GRAY); // &7

        String formattedName = formatBlockName(blockName);

        // Format: qClient » Block Name Found at x y z
        MutableText message = Text.empty()
                .append(Text.literal("Block Notifier").setStyle(accentStyle))
                .append(Text.literal(" » ").setStyle(darkGray))
                .append(Text.literal(formattedName + " ").setStyle(accentStyle))
                .append(Text.literal("found at ").setStyle(gray))
                .append(Text.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()).setStyle(accentStyle));

        // Send to Chat
        mc.player.sendMessage(message, false);

        // Play Sound (1.0f volume, 1.0f pitch)
        mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
    }

    /**
     * Converts raw block names like "DEEPSLATE_TILES" or "minecraft:spawner"
     * into clean, readable words like "Deepslate Tiles" or "Spawner".
     */
    private static String formatBlockName(String name) {
        if (name == null || name.isEmpty()) return "";

        // Strip namespace if it exists (e.g., "minecraft:spawner" -> "spawner")
        if (name.contains(":")) {
            name = name.substring(name.indexOf(":") + 1);
        }

        // Replace underscores with spaces and split into words
        String[] words = name.replace('_', ' ').split("\\s+");
        StringBuilder sb = new StringBuilder();

        for (String word : words) {
            if (!word.isEmpty()) {
                // Capitalize first letter, lowercase the rest
                sb.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1).toLowerCase())
                        .append(" ");
            }
        }

        return sb.toString().trim();
    }
}