package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.NumberSetting;

public class SwingSpeedModule extends Module {

    public static SwingSpeedModule INSTANCE;

    public final NumberSetting speed = new NumberSetting(
            "Swing Speed",
            "Changes the visual hand swing speed",
            4.0,
            1.0,
            4.0,
            0.1
    );

    public SwingSpeedModule() {
        super("Swing Speed", "Changes hand swing animation speed", Category.PLAYER);

        INSTANCE = this;
        addSetting(speed);
    }
}