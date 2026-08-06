package com.qclient.client.module.settings;

public abstract class Setting<T> {
    public String name;
    public final String description;
    protected final T defaultValue;
    protected T value;

    public Setting(String name, String description, T value) {
        this.name = name;
        this.description = description;
        this.value = value;
        this.defaultValue = value;
    }

    public T get() { return value; }
    public void set(T value) { this.value = value; }
    public void setName(String name) { this.name = name; }
    public abstract void reset();
}