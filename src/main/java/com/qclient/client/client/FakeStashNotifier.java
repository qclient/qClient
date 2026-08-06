// ============================================================
// FILE: FakeStashNotifier.java
// ============================================================
package com.qclient.client.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

public final class FakeStashNotifier {

    private FakeStashNotifier() {}

    public static void notify(BlockPos pos, int espColor) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        // Strip the alpha channel (e.g., ARGB to RGB) so Minecraft can parse it
        int rgb = espColor & 0xFFFFFF;

        // Setup text styles
        Style customColorStyle = Style.EMPTY.withColor(TextColor.fromRgb(rgb));
        Style darkGray = Style.EMPTY.withColor(Formatting.DARK_GRAY); // &8
        Style gray = Style.EMPTY.withColor(Formatting.GRAY); // &7

        // Format: Fake Stash ESP » Fake Stash found at x y z
        MutableText message = Text.empty()
                .append(Text.literal("Fake Stash ESP").setStyle(customColorStyle))
                .append(Text.literal(" » ").setStyle(darkGray))
                .append(Text.literal("Fake Stash ").setStyle(customColorStyle))
                .append(Text.literal("found at ").setStyle(gray))
                .append(Text.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()).setStyle(customColorStyle));

        // Send to Chat (false = standard chat message, not action bar)
        mc.player.sendMessage(message, false);

        // Play Sound (1.0f volume, 1.0f pitch)
        mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
    }
}