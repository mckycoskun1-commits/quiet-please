package com.quietplease.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Ayar ekranlarinda bolum basligi: ortada kucuk piksel simge ve altin yazi, iki yanda simgenin renginde ince cizgi. */
public final class SectionHeader {
    public static final int HEIGHT = 16;
    public static final int HEIGHT_COMPACT = 12;

    public enum Icon {
        BRUSH(0xFFFF8A5B), MOVE(0xFF7FD4FF), TEXT(0xFFFF9EC7), PICTURE(0xFF8FE07A), CLOCK(0xFFC79BFF);

        final int color;

        Icon(int color) {
            this.color = color;
        }
    }

    private SectionHeader() {
    }

    /** {@code left}/{@code right}: cizgilerin uclari; yazi ve simge ikisinin ortasinda. */
    public static void draw(GuiGraphicsExtractor g, Font font, Component text, Icon icon, int left, int right, int y) {
        int tw = font.width(text);
        int total = 11 + 4 + tw;
        int x = (left + right) / 2 - total / 2;
        int lineY = y + font.lineHeight / 2;
        int line = 0x70000000 | (icon.color & 0xFFFFFF);
        g.fill(left, lineY, x - 6, lineY + 1, line);
        g.fill(x + total + 6, lineY, right, lineY + 1, line);
        drawIcon(g, icon, x, y - 1);
        g.text(font, text, x + 15, y, 0xFFFFC966, true);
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
            case MOVE -> {
                int c = icon.color;
                g.fill(x + 5, y, x + 6, y + 10, c);
                g.fill(x, y + 5, x + 11, y + 6, c);
                g.fill(x + 4, y + 1, x + 7, y + 2, c);
                g.fill(x + 4, y + 8, x + 7, y + 9, c);
                g.fill(x + 1, y + 4, x + 2, y + 7, c);
                g.fill(x + 9, y + 4, x + 10, y + 7, c);
            }
            case TEXT -> {
                int c = icon.color;
                g.fill(x + 1, y, x + 10, y + 2, c);
                g.fill(x + 4, y + 2, x + 7, y + 10, c);
                g.fill(x + 3, y + 9, x + 8, y + 10, c);
            }
            case PICTURE -> {
                g.fill(x, y, x + 11, y + 10, 0xFF8B5A2B);
                g.fill(x + 1, y + 1, x + 10, y + 9, 0xFF6EC6FF);
                g.fill(x + 7, y + 2, x + 9, y + 4, 0xFFFFE066);
                g.fill(x + 1, y + 6, x + 10, y + 9, 0xFF5DBB4A);
                g.fill(x + 3, y + 5, x + 6, y + 6, 0xFF5DBB4A);
            }
            case CLOCK -> {
                int c = icon.color;
                g.fill(x + 3, y, x + 8, y + 1, c);
                g.fill(x + 3, y + 9, x + 8, y + 10, c);
                g.fill(x + 1, y + 2, x + 2, y + 8, c);
                g.fill(x + 9, y + 2, x + 10, y + 8, c);
                g.fill(x + 2, y + 1, x + 3, y + 2, c);
                g.fill(x + 8, y + 1, x + 9, y + 2, c);
                g.fill(x + 2, y + 8, x + 3, y + 9, c);
                g.fill(x + 8, y + 8, x + 9, y + 9, c);
                g.fill(x + 5, y + 2, x + 6, y + 6, 0xFFFFFFFF);
                g.fill(x + 6, y + 5, x + 8, y + 6, 0xFFFFFFFF);
            }
        }
    }
}
