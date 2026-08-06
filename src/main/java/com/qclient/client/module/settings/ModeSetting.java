package com.qclient.client.module.settings;

public class ModeSetting extends Setting<String> {

    private final String defaultValue;

    public ModeSetting(String name, String description, String value, String... modes) {
        super(name, description, value);
        this.defaultValue = value;
    }

    @Override
    public void reset() {
        set(defaultValue);
    }
}