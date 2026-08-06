package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AnchorMacroModule extends Module {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnchorMacroModule.class);

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final NumberSetting placeDelay = new NumberSetting(
            "Delay",
            "Tick delay between charging and exploding",
            2, 0, 20, 1
    );

    public final NumberSetting anchorSlot = new NumberSetting(
            "Anchor Slot",
            "The hotbar slot (1-9) where your Respawn Anchor is located",
            1, 1, 9, 1
    );

    public final NumberSetting glowstoneSlot = new NumberSetting(
            "Glowstone Slot",
            "The hotbar slot (1-9) where your Glowstone is located",
            2, 1, 9, 1
    );

    public final NumberSetting totemSlot = new NumberSetting(
            "Totem Slot",
            "The hotbar slot (1-9) where your Totem is located",
            3, 1, 9, 1
    );

    private enum MacroState {
        IDLE,
        CHARGING,
        EXPLODING
    }

    private MacroState currentState = MacroState.IDLE;
    private int delayTimer = 0;
    private BlockPos targetAnchorPos = null;

    public AnchorMacroModule() {
        super("Anchor Macro", "Automatically charges and detonates placed Respawn Anchors.", Category.COMBAT);
        addSetting(placeDelay);
        addSetting(anchorSlot);
        addSetting(glowstoneSlot);
        addSetting(totemSlot);
        // No reflection needed: as of 1.21.8, PlayerInventory exposes
        // getSelectedSlot()/setSelectedSlot(int) as public accessors.
    }

    @Override
    public void onDisable() {
        resetMacro();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        PlayerInventory inventory = mc.player.getInventory();
        if (inventory == null) {
            return;
        }

        // 1. Scan crosshair targets to see if an anchor was placed
        if (currentState == MacroState.IDLE) {
            HitResult hit = mc.crosshairTarget;
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                BlockHitResult blockHit = (BlockHitResult) hit;
                BlockPos pos = blockHit.getBlockPos();
                BlockState state = mc.world.getBlockState(pos);

                // Start the sequence if we target a Respawn Anchor
                if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
                    int charges = state.get(RespawnAnchorBlock.CHARGES);
                    if (charges > 0) {
                        // Already has a charge from a previous fill - only fill once,
                        // so skip straight to the detonation step.
                        targetAnchorPos = pos;
                        currentState = MacroState.EXPLODING;
                        delayTimer = 0;
                    } else if (hasGlowstone(inventory)) {
                        // No charge yet - only proceed if we actually have glowstone to place
                        targetAnchorPos = pos;
                        currentState = MacroState.CHARGING;
                        delayTimer = 0;
                    }
                }
            }
            return;
        }

        // Verify the target block remains an anchor while executing phases
        if (targetAnchorPos == null || !mc.world.getBlockState(targetAnchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
            resetMacro();
            return;
        }

        // 2. Execute Action Sequences using the configured delay
        if (delayTimer < placeDelay.get().intValue()) {
            delayTimer++;
            return;
        }

        // Target the physical center top face of the block
        Vec3d hitVec = new Vec3d(targetAnchorPos.getX() + 0.5, targetAnchorPos.getY() + 0.5, targetAnchorPos.getZ() + 0.5);
        BlockHitResult currentHitResult = new BlockHitResult(hitVec, Direction.UP, targetAnchorPos, false);

        if (currentState == MacroState.CHARGING) {
            if (!hasGlowstone(inventory)) {
                resetMacro();
                return;
            }

            int glowSlotIndex = glowstoneSlot.get().intValue() - 1;

            switchToHotbarSlot(glowSlotIndex, inventory);

            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, currentHitResult);
            mc.player.swingHand(Hand.MAIN_HAND);

            currentState = MacroState.EXPLODING;
            delayTimer = 0;

        } else if (currentState == MacroState.EXPLODING) {
            int safetySlotIndex = totemSlot.get().intValue() - 1;
            int returnAnchorSlotIndex = anchorSlot.get().intValue() - 1;

            switchToHotbarSlot(safetySlotIndex, inventory);

            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, currentHitResult);
            mc.player.swingHand(Hand.MAIN_HAND);

            switchToHotbarSlot(returnAnchorSlotIndex, inventory);

            resetMacro();
        }
    }

    private boolean hasGlowstone(PlayerInventory inventory) {
        int slotIndex = glowstoneSlot.get().intValue() - 1;
        if (slotIndex < 0 || slotIndex >= 9) {
            return false;
        }
        ItemStack stack = inventory.getStack(slotIndex);
        return stack != null && !stack.isEmpty() && stack.isOf(Items.GLOWSTONE);
    }

    private void switchToHotbarSlot(int slotIndex, PlayerInventory inventory) {
        if (mc.player == null) {
            return;
        }
        if (inventory.getSelectedSlot() != slotIndex) {
            inventory.setSelectedSlot(slotIndex);
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slotIndex));
            }
        }
    }

    private void resetMacro() {
        currentState = MacroState.IDLE;
        delayTimer = 0;
        targetAnchorPos = null;
    }
}