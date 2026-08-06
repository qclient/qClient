package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public class AutoCrystalModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final NumberSetting delay = new NumberSetting(
            "Delay",
            "Tick delay between placing and breaking the crystal",
            2, 0, 20, 1
    );

    private enum MacroState {
        IDLE,
        PLACED
    }

    private MacroState currentState = MacroState.IDLE;
    private int delayTimer = 0;
    private BlockPos targetPos = null;

    public AutoCrystalModule() {
        super("Auto Crystal", "Automatically places and breaks End Crystals on obsidian while holding right click with a crystal in hand.", Category.COMBAT);
        addSetting(delay);
    }

    @Override
    public void onDisable() {
        resetMacro();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.options == null) {
            return;
        }

        // If a crystal is already down, finish the cycle regardless of key state
        // so we don't leave a live crystal sitting there unbroken.
        if (currentState == MacroState.PLACED) {
            if (delayTimer < delay.get().intValue()) {
                delayTimer++;
                return;
            }

            if (targetPos != null) {
                EndCrystalEntity crystal = findCrystalAt(targetPos);
                if (crystal != null) {
                    mc.interactionManager.attackEntity(mc.player, crystal);
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            }

            resetMacro();
            return;
        }

        // Gate everything on right click actually being held down
        if (!mc.options.useKey.isPressed()) {
            return;
        }

        HitResult hit = mc.crosshairTarget;
        if (hit == null) {
            return;
        }

        // Looking directly at a live crystal - just break it, no placing needed.
        // Still requires an End Crystal to be the item actually in hand.
        if (hit.getType() == HitResult.Type.ENTITY) {
            EntityHitResult entityHit = (EntityHitResult) hit;
            if (entityHit.getEntity() instanceof EndCrystalEntity crystal && isHoldingCrystal()) {
                mc.interactionManager.attackEntity(mc.player, crystal);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockHitResult blockHit = (BlockHitResult) hit;
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);

        if (!state.isOf(Blocks.OBSIDIAN)) {
            return;
        }

        // Only place if an End Crystal is the item currently held - this is what
        // stops placing an obsidian block itself from ever triggering a crystal.
        if (!isHoldingCrystal()) {
            return;
        }

        // Don't stack a second crystal on top of one that's already there
        if (findCrystalAt(pos) != null) {
            return;
        }

        Vec3d hitVec = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        BlockHitResult placeHitResult = new BlockHitResult(hitVec, Direction.UP, pos, false);

        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, placeHitResult);
        mc.player.swingHand(Hand.MAIN_HAND);

        targetPos = pos;
        currentState = MacroState.PLACED;
        delayTimer = 0;
    }

    private boolean isHoldingCrystal() {
        if (mc.player == null) {
            return false;
        }
        ItemStack stack = mc.player.getMainHandStack();
        return stack != null && !stack.isEmpty() && stack.isOf(Items.END_CRYSTAL);
    }

    private EndCrystalEntity findCrystalAt(BlockPos pos) {
        if (mc.world == null) {
            return null;
        }
        Box searchBox = new Box(
                pos.getX(), pos.getY() + 1, pos.getZ(),
                pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1
        );
        List<EndCrystalEntity> crystals = mc.world.getEntitiesByClass(EndCrystalEntity.class, searchBox, e -> true);
        return crystals.isEmpty() ? null : crystals.getFirst();
    }

    private void resetMacro() {
        currentState = MacroState.IDLE;
        delayTimer = 0;
        targetPos = null;
    }
}