package com.qclient.client.module.modules;

import com.qclient.client.module.Module;
import com.qclient.client.module.Category;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.module.settings.BooleanSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class FreecamModule extends Module {
    public static FreecamModule INSTANCE;
    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final NumberSetting sensitivity = new NumberSetting(
            "Sensitivity",
            "Freecam camera sensitivity",
            8.0,
            1.0,
            16.0,
            1.0
    );

    public final NumberSetting speed = new NumberSetting(
            "Speed",
            "Freecam flight speed",
            10.0,
            1.0,
            10.0,
            1.0
    );

    public final BooleanSetting autoSneak = new BooleanSetting(
            "Auto Sneak",
            "Forces your player to sneak while Freecam is active",
            false
    );

    // How far out to force chunk rendering while Freecam is active.
    // 0 = leave the user's normal render distance alone.
    public final NumberSetting extraRenderDistance = new NumberSetting(
            "Render Distance",
            "Chunk render distance while Freecam is active (0 = unchanged)",
            32.0,
            0.0,
            32.0,
            1.0
    );

    // Current positions
    public double x, y, z;
    public float yaw, pitch;

    // Previous positions
    public double prevX, prevY, prevZ;
    public float prevYaw, prevPitch;

    // Render distance bookkeeping
    private int prevRenderDistance;
    private boolean renderDistanceChanged;

    // Whether WE forced the server-side sneak state (so we know whether
    // it's our job to undo it, vs. the player genuinely holding shift).
    private boolean forcedSneakActive;

    public FreecamModule() {
        super("Freecam", "Free camera movement", Category.PLAYER);
        addSetting(sensitivity);
        addSetting(speed);
        addSetting(autoSneak);
        addSetting(extraRenderDistance);
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        if (mc.player == null) return;

        x = mc.player.getX();
        y = mc.player.getY();
        z = mc.player.getZ();
        yaw = mc.player.getYaw();
        pitch = mc.player.getPitch();

        prevX = x;
        prevY = y;
        prevZ = z;
        prevYaw = yaw;
        prevPitch = pitch;

        // Temporarily bump render distance so terrain stays loaded
        // around wherever the camera flies, not just around the player.
        prevRenderDistance = mc.options.getViewDistance().getValue();
        int target = (int) extraRenderDistance.get().doubleValue();
        renderDistanceChanged = false;

        if (target > 0 && target > prevRenderDistance) {
            mc.options.getViewDistance().setValue(target);
            if (mc.worldRenderer != null) {
                mc.worldRenderer.reload();
            }
            renderDistanceChanged = true;
        }

        // 1.21.6+ moved sneak/sprint signaling out of ClientCommandC2SPacket
        // and into PlayerInputC2SPacket, which carries a full PlayerInput
        // record (forward, backward, left, right, jump, sneak, sprint).
        if (autoSneak.get() && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(
                    new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, true, false))
            );
            mc.player.setSneaking(true);
            forcedSneakActive = true;
        }
    }

    @Override
    public void onDisable() {
        // If we were the ones forcing sneak, actively release it: flip the
        // local flag back and tell the server we've released shift, rather
        // than assuming vanilla will notice and do it for us.
        if (forcedSneakActive) {
            mc.player.setSneaking(false);
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(
                        new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, false, false))
                );
            }
            forcedSneakActive = false;
        }

        // Restore whatever render distance the user had before enabling Freecam.
        if (renderDistanceChanged) {
            mc.options.getViewDistance().setValue(prevRenderDistance);
            if (mc.worldRenderer != null) {
                mc.worldRenderer.reload();
            }
            renderDistanceChanged = false;
        }
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;

        prevX = x;
        prevY = y;
        prevZ = z;
        prevYaw = yaw;
        prevPitch = pitch;

        double forward = 0.0;
        double strafe = 0.0;
        double up = 0.0;

        if (mc.options.forwardKey.isPressed()) forward += 1.0;
        if (mc.options.backKey.isPressed()) forward -= 1.0;

        if (mc.options.leftKey.isPressed()) strafe -= 1.0;
        if (mc.options.rightKey.isPressed()) strafe += 1.0;

        if (mc.options.jumpKey.isPressed()) up += 1.0;
        if (mc.options.sneakKey.isPressed()) up -= 1.0;

        float radYaw = (float) Math.toRadians(yaw);
        double moveX = (-Math.sin(radYaw) * forward) + (-Math.cos(radYaw) * strafe);
        double moveZ = (Math.cos(radYaw) * forward) + (-Math.sin(radYaw) * strafe);

        double currentSpeed = speed.get() / 10.0;

        x += moveX * currentSpeed;
        y += up * currentSpeed;
        z += moveZ * currentSpeed;
    }

    public void updateRotation(double deltaX, double deltaY) {
        float sens = getSensitivity();
        float multiplier = 0.05f;

        yaw += (float) (deltaX * sens * multiplier);
        pitch += (float) (deltaY * sens * multiplier);

        pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
    }

    public float getSensitivity() {
        return sensitivity.get().floatValue();
    }

    public Vec3d getInterpolatedPos(float tickDelta) {
        double lerpedX = MathHelper.lerp(tickDelta, prevX, x);
        double lerpedY = MathHelper.lerp(tickDelta, prevY, y);
        double lerpedZ = MathHelper.lerp(tickDelta, prevZ, z);
        return new Vec3d(lerpedX, lerpedY, lerpedZ);
    }
}