package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;

public class HoverTotemModule extends Module {

    private static final Logger LOGGER = LoggerFactory.getLogger(HoverTotemModule.class);

    private final MinecraftClient mc = MinecraftClient.getInstance();

    // Changed values to integers to force the GUI to step by 1 instead of 0.1
    public final NumberSetting delay = new NumberSetting(
            "Delay",
            "Tick delay while hovering before moving the totem",
            2,
            0,
            20,
            1
    );

    // Added the Totem Slot setting to map directly with your AnchorMacro
    public final NumberSetting totemSlot = new NumberSetting(
            "Totem Slot",
            "The hotbar slot (1-9) to place a backup totem in if offhand is full",
            1,
            1,
            9,
            10
    );

    private int delayTimer = 0;
    private Slot lastHoveredSlot = null;
    private Field focusedSlotField = null;

    public HoverTotemModule() {
        super("Hover Totem", "Automatically equips or hotkeys a totem when hovered, in your own inventory only.", Category.COMBAT);
        addSetting(delay);
        addSetting(totemSlot); // Register the new setting

        // Find the focusedSlot field dynamically by its class type to make it environment-independent
        try {
            for (Field field : HandledScreen.class.getDeclaredFields()) {
                if (field.getType() == Slot.class) {
                    field.setAccessible(true);
                    focusedSlotField = field;
                    break;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to locate focusedSlot field on HandledScreen", e);
        }
    }

    @Override
    public void onDisable() {
        delayTimer = 0;
        lastHoveredSlot = null;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.interactionManager == null || focusedSlotField == null) {
            return;
        }

        // Only run in the player's own inventory screen - not chests, shulker
        // boxes, furnaces, or any other generic container menu.
        if (mc.currentScreen instanceof InventoryScreen screen) {
            Slot hoveredSlot = getFocusedSlot(screen);

            // Check if we are hovering over a valid slot containing a Totem
            if (hoveredSlot != null && hoveredSlot.hasStack() && hoveredSlot.getStack().getItem() == Items.TOTEM_OF_UNDYING) {

                boolean offhandHasTotem = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;

                // Hotbar arrays are 0-8, so we subtract 1 from the 1-9 setting
                int hotbarIndex = totemSlot.get().intValue() - 1;
                boolean hotbarHasTotem = mc.player.getInventory().getStack(hotbarIndex).getItem() == Items.TOTEM_OF_UNDYING;

                // If both our offhand and our backup hotbar slot have totems, do nothing
                if (offhandHasTotem && hotbarHasTotem) {
                    delayTimer = 0;
                    return;
                }

                // If the user moved their mouse to a different totem slot, reset the timer tracker
                if (hoveredSlot != lastHoveredSlot) {
                    lastHoveredSlot = hoveredSlot;
                    delayTimer = 0;
                    return;
                }

                // Wait until the hovering duration matches the configured delay setting
                if (delayTimer < delay.get().intValue()) {
                    delayTimer++;
                    return;
                }

                if (!offhandHasTotem) {
                    // Priority 1: Equip to offhand (button '40' in Minecraft natively targets the offhand)
                    mc.interactionManager.clickSlot(
                            screen.getScreenHandler().syncId,
                            hoveredSlot.id,
                            40,
                            SlotActionType.SWAP,
                            mc.player
                    );
                } else {
                    // Priority 2: Offhand is full, so swap hovered totem to the backup hotbar slot
                    // Using SlotActionType.SWAP with button 0-8 swaps hovered item with that hotbar slot
                    mc.interactionManager.clickSlot(
                            screen.getScreenHandler().syncId,
                            hoveredSlot.id,
                            hotbarIndex,
                            SlotActionType.SWAP,
                            mc.player
                    );
                }

                // Reset trackers after executing the action
                delayTimer = 0;
            } else {
                // Clear state if the mouse leaves a totem slot
                delayTimer = 0;
                lastHoveredSlot = null;
            }
        } else {
            // Clear state if no player inventory screen is currently open
            delayTimer = 0;
            lastHoveredSlot = null;
        }
    }

    /**
     * Safe wrapper to extract the private focusedSlot value from HandledScreen
     */
    private Slot getFocusedSlot(HandledScreen<?> screen) {
        try {
            return (Slot) focusedSlotField.get(screen);
        } catch (IllegalAccessException e) {
            return null;
        }
    }
}