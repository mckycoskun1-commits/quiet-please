package com.quietplease.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Ayar ekranlarinda bolum basligi: ortada altin yazi (Ozellestirmede firca simgesiyle), iki yanda ince cizgi. */
public final class SectionHeader {
    public static final int HEIGHT = 16;
    public static final int HEIGHT_COMPACT = 12;

    public enum Icon {
        BRUSH(0xFFFF8A5B);

        final int color;

        Icon(int color) {
            this.color = color;
        }
    }

    private SectionHeader() {
    }

    /** Sadece yazi: ortada altin baslik, iki yanda ince cizgi. */
    public static void draw(GuiGraphicsExtractor g, Font font, Component text, int left, int right, int y) {
        draw(g, font, text, null, left, right, y);
    }

    /** {@code left}/{@code right}: cizgilerin uclari; yazi (ve varsa simge) ikisinin ortasinda. */
    public static void draw(GuiGraphicsExtractor g, Font font, Component text, @javax.annotation.Nullable Icon icon, int left, int right, int y) {
        int tw = font.width(text);
        int iconW = icon == null ? 0 : 15;
        int total = iconW + tw;
        int x = (left + right) / 2 - total / 2;
        int lineY = y + font.lineHeight / 2;
        int line = icon == null ? 0x70FFC966 : 0x70000000 | (icon.color & 0xFFFFFF);
        g.fill(left, lineY, x - 6, lineY + 1, line);
        g.fill(x + total + 6, lineY, right, lineY + 1, line);
        if (icon != null) drawIcon(g, icon, x, y - 1);
        g.text(font, text, x + iconW, y, 0xFFFFC966, true);
    }

    /** 11x10 piksel simgeler. */
    static void drawIcon(GuiGraphicsExtractor g, Icon icon, int x, int y) {
        switch (icon) {
            case BRUSH -> {
                int[] colors = {0xFF6B4226, 0xFF8B5A2B, 0xFF8B5A2B, 0xFFA0703C, 0xFFB8B8B8, 0xFFE0E0E0, 0xFFFFC966, 0xFFFF8A5B, 0xFFE0507A};
                for (int i = 0; i < 9; i++) {
                    int px = x + i;
                    int py = y + 9 - i;
                    g.fill(px, py, px + 2, py + 1, colors[i]);
                    if (i >= 6) g.fill(px, py - 1, px + 2, py, colors[i]);
                }
                g.fill(x + 9, y, x + 11, y + 2, 0xFFE0507A);
            }
        }
    }
}
