package com.qclient.client.module.settings;

public class NumberSetting extends Setting<Double> {

    public final double min;
    public final double max;
    private final double increment;

    private final double defaultValue;


    public NumberSetting(
            String name,
            String description,
            double value,
            double min,
            double max,
            double increment
    ) {
        super(name, description, value);

        this.min = min;
        this.max = max;
        this.increment = increment;

        this.defaultValue = value;
    }

    private double snapToIncrement(double value) {
        if (increment <= 0) return value;
        double snapped = Math.round((value - min) / increment) * increment + min;
        return Math.max(min, Math.min(max, snapped));
    }

    public void setValue(double value) {
        this.value = snapToIncrement(value);
    }

    @Override
    public void set(Double value) {
        this.value = snapToIncrement(value);
    }

    public Double get() {
        return value;
    }


    public double getMin() {
        return min;
    }


    public double getMax() {
        return max;
    }


    public double getIncrement() {
        return increment;
    }


    @Override
    public void reset() {
        this.value = defaultValue;
    }
}