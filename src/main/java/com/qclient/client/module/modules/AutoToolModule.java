package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public class AutoToolModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final NumberSetting switchDelay = new NumberSetting(
            "Delay",
            "Tick delay before switching tools",
            0.0,
            0.0,
            20.0,
            1.0
    );

    private int delayTimer = 0;
    private BlockPos currentBlock = null;

    public AutoToolModule() {
        super("Auto Tool", "Automatically switches to the best tool when breaking a block.", Category.PLAYER);
        addSetting(switchDelay);
    }

    @Override
    public void onDisable() {
        delayTimer = 0;
        currentBlock = null;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;

        if (player == null || world == null || mc.interactionManager == null) {
            return;
        }

        if (mc.options.attackKey.isPressed() && mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) mc.crosshairTarget;
            BlockPos pos = blockHit.getBlockPos();

            if (currentBlock == null || !currentBlock.equals(pos)) {
                currentBlock = pos;
                delayTimer = 0;
            }

            if (delayTimer >= switchDelay.get().intValue()) {
                equipBestTool(player, world, pos);
            } else {
                delayTimer++;
            }
        } else {
            delayTimer = 0;
            currentBlock = null;
        }
    }

    private void equipBestTool(ClientPlayerEntity player, ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return;

        int currentSlot = player.getInventory().getSelectedSlot();
        int bestSlot = currentSlot;
        float bestSpeed = player.getMainHandStack().getMiningSpeedMultiplier(state);

        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;

            float speed = stack.getMiningSpeedMultiplier(state);

            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }

        if (bestSlot != currentSlot) {
            player.getInventory().setSelectedSlot(bestSlot);
            if (player.networkHandler != null) {
                player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(bestSlot));
            }
        }
    }
}
