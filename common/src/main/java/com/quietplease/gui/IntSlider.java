package com.quietplease.gui;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Tam sayi kaydirici: en kucuk / en buyuk deger ve adim; yazisi degerden uretilir, her degisiklik hemen bildirilir. */
public class IntSlider extends AbstractSliderButton {
    private final int min;
    private final int max;
    private final int step;
    private final IntFunction<Component> label;
    private final IntConsumer onChange;

    public IntSlider(int x, int y, int width, int min, int max, int step, int value,
            IntFunction<Component> label, IntConsumer onChange) {
        super(x, y, width, 20, Component.empty(), (net.minecraft.util.Mth.clamp(value, min, max) - min) / (double) (max - min));
        this.min = min;
        this.max = max;
        this.step = step;
        this.label = label;
        this.onChange = onChange;
        updateMessage();
    }

    public int current() {
        int v = min + (int) Math.round(value * (max - min) / step) * step;
        return net.minecraft.util.Mth.clamp(v, min, max);
    }

    @Override
    protected void updateMessage() {
        setMessage(label.apply(current()));
    }

    @Override
    protected void applyValue() {
        onChange.accept(current());
    }
}
