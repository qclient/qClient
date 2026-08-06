package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class AutoTotemModule extends Module {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    public final NumberSetting delay = new NumberSetting(
            "Delay",
            "Tick delay before equipping a new totem (simulates human reaction)",
            0.0,
            0.0,
            20.0,
            1.0
    );
    public final BooleanSetting openInventory = new BooleanSetting(
            "Open Inventory",
            "Opens the inventory UI immediately, waits the delay, then swaps",
            true
    );
    private int delayTimer = 0;
    private int closeTimer = 0;
    private boolean swapped = false;
    public AutoTotemModule() {
        super("Auto Totem", "Automatically equips a Totem of Undying in your offhand.", Category.COMBAT);
        addSetting(delay);
        addSetting(openInventory);
    }
    @Override
    public void onDisable() {
        resetTimers();
    }
    @Override
    public void onTick() {
        if (mc.player == null || mc.interactionManager == null) {
            return;
        }
        if (mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING && !swapped) {
            resetTimers();
            return;
        }
        int totemSlot = findTotemSlot();
        if (totemSlot == -1 && !swapped) {
            resetTimers();
            return;
        }
        if (openInventory.get()) {
            if (swapped && !(mc.currentScreen instanceof InventoryScreen)) {
                resetTimers();
                return;
            }
            if (!(mc.currentScreen instanceof InventoryScreen) && !swapped) {
                mc.setScreen(new InventoryScreen(mc.player));
                return;
            }
            if (!swapped) {
                if (delayTimer < delay.get().intValue()) {
                    delayTimer++;
                    return;
                }
                executeSwap(totemSlot);
                swapped = true;
                return;
            }
            if (swapped) {
                if (closeTimer < 5) {
                    closeTimer++;
                    return;
                }
                mc.player.closeHandledScreen();
                resetTimers();
            }
        } else {
            if (delayTimer < delay.get().intValue()) {
                delayTimer++;
                return;
            }
            executeSwap(totemSlot);
            resetTimers();
        }
    }
    private int findTotemSlot() {
        for (int i = 9; i <= 44; i++) {
            if (mc.player.playerScreenHandler.getSlot(i).getStack().getItem() == Items.TOTEM_OF_UNDYING) {
                return i;
            }
        }
        return -1;
    }
    private void executeSwap(int totemSlot) {
        int syncId = mc.player.playerScreenHandler.syncId;
        int offhandSlot = 45;
        mc.interactionManager.clickSlot(syncId, totemSlot, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, offhandSlot, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, totemSlot, 0, SlotActionType.PICKUP, mc.player);
    }
    private void resetTimers() {
        delayTimer = 0;
        closeTimer = 0;
        swapped = false;
    }
}