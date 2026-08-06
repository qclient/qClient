package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;

public class FreelookModule extends Module {

    public static FreelookModule INSTANCE;

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final NumberSetting sensitivity = new NumberSetting(
            "Sensitivity",
            "Freelook camera sensitivity",
            8.0,
            1.0,
            16.0,
            1.0
    );

    public float cameraYaw;
    public float cameraPitch;

    private Perspective prePers;

    public FreelookModule() {
        super("Freelook", "Allows more rotation options in third person.", Category.PLAYER);

        addSetting(sensitivity);

        INSTANCE = this;
    }

    public static FreelookModule get() {
        return INSTANCE;
    }

    @Override
    public void onEnable() {
        if (mc.player == null)
            return;

        cameraYaw = mc.player.getYaw();
        cameraPitch = mc.player.getPitch();

        prePers = mc.options.getPerspective();

        if (prePers != Perspective.THIRD_PERSON_BACK) {
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    @Override
    public void onDisable() {
        if (prePers != null && mc.options.getPerspective() != prePers) {
            mc.options.setPerspective(prePers);
        }
    }

    public void updateRotation(double deltaX, double deltaY) {
        float sens = getSensitivity();

        // Higher sensitivity = faster movement
        float multiplier = 0.05f;

        cameraYaw += (float) (deltaX * sens * multiplier);
        cameraPitch += (float) (deltaY * sens * multiplier);

        cameraPitch = MathHelper.clamp(
                cameraPitch,
                -90.0F,
                90.0F
        );
    }

    public float getSensitivity() {
        return sensitivity.get().floatValue();
    }

    public boolean noclipActive() {
        return isEnabled();
    }

    public float getCameraDistance() {
        return 4.0F;
    }

    public boolean cameraMode() {
        return isEnabled();
    }
}