package com.quietplease.gui;

import java.util.Locale;

/** RGB (0xRRGGBB) ile HSV (ton 0-360, doygunluk 0-1, parlaklik 0-1) arasinda donusum ve "#RRGGBB" yazimi. */
public final class ColorMath {

    private ColorMath() {}

    public static int hsvToRgb(float h, float s, float v) {
        float c = v * s;
        float hp = ((h % 360 + 360) % 360) / 60F;
        float x = c * (1 - Math.abs(hp % 2 - 1));
        float r;
        float g;
        float b;
        if (hp < 1) { r = c; g = x; b = 0; }
        else if (hp < 2) { r = x; g = c; b = 0; }
        else if (hp < 3) { r = 0; g = c; b = x; }
        else if (hp < 4) { r = 0; g = x; b = c; }
        else if (hp < 5) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        float m = v - c;
        return channel(r + m) << 16 | channel(g + m) << 8 | channel(b + m);
    }

    private static int channel(float f) {
        return net.minecraft.util.Mth.clamp(Math.round(f * 255), 0, 255);
    }

    /** @return {ton, doygunluk, parlaklik} */
    public static float[] rgbToHsv(int rgb) {
        float r = (rgb >> 16 & 0xFF) / 255F;
        float g = (rgb >> 8 & 0xFF) / 255F;
        float b = (rgb & 0xFF) / 255F;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) h = 60 * (((g - b) / d) % 6);
            else if (max == g) h = 60 * ((b - r) / d + 2);
            else h = 60 * ((r - g) / d + 4);
            if (h < 0) h += 360;
        }
        return new float[] {h, max == 0 ? 0 : d / max, max};
    }

    /** a'dan b'ye t oraninda karisim (t = 0 ise a, 1 ise b). */
    public static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }

    public static String toHex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** "#FFC966" ya da "FFC966" (buyuk/kucuk harf fark etmez). Gecersizse -1. */
    public static int parseHex(String text) {
        if (text == null) return -1;
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() != 6) return -1;
        for (int i = 0; i < 6; i++) {
            if (Character.digit(s.charAt(i), 16) < 0) return -1;
        }
        return Integer.parseInt(s, 16);
    }
}
