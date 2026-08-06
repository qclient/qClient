package com.qclient.client.module.settings;

public class BooleanSetting extends Setting<Boolean> {

    private final boolean defaultValue;

    public BooleanSetting(String name, String description, boolean value) {
        this(name, description, value, value);
    }

    // Keeps compatibility with old modules
    public BooleanSetting(String name, String description, boolean value, boolean defaultValue) {
        super(name, description, value);
        this.defaultValue = defaultValue;
    }

    public boolean isEnabled() {
        return get();
    }

    public void set(boolean value) {
        super.set(value);
    }

    @Override
    public void reset() {
        set(defaultValue);
    }
}