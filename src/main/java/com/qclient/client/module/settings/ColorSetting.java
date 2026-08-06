package com.qclient.client.module.settings;

public class ColorSetting extends Setting<Integer> {
    private boolean pickerOpen = false;
    private boolean rainbow = false;

    public ColorSetting(String name, String description, int defaultColor) {
        super(name, description, defaultColor);
    }

    public ColorSetting(String name, String description, int defaultColor, boolean rainbow) {
        this(name, description, defaultColor);
        this.rainbow = rainbow;
    }

    public boolean isPickerOpen() {
        return pickerOpen;
    }

    public void setPickerOpen(boolean open) {
        this.pickerOpen = open;
    }

    public boolean isRainbow() {
        return rainbow;
    }

    public void setRainbow(boolean rainbow) {
        this.rainbow = rainbow;
    }

    public int getRGB() {
        return get(); // Calls the inherited get() which returns the Integer value
    }

    @Override
    public void reset() {
        set(defaultValue); // Setting it back to the default color provided in the constructor
        rainbow = false;
    }
}