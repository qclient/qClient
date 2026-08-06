package com.qclient.client.module.settings;

public class StringSetting extends Setting<String> {

    public StringSetting(String name, String description, String defaultValue) {
        super(name, description, defaultValue);
    }

    @Override
    public void reset() {
        // Automatically reverts back to the default value saved in the super class
        this.value = this.defaultValue;
    }
}