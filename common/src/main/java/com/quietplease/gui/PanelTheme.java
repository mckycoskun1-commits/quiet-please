package com.quietplease.gui;

import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import net.minecraft.network.chat.Component;

/**
 * Panel, calma listesi ve dinleme gecmisi ekranlarinin renk temalari. Renkler 0xRRGGBB; saydamliklar apply() icinde
 * eklenir. "Calan" yesili ve "kapali" kirmizisi anlam tasidigi icin her temada aynidir.
 */
public enum PanelTheme {
    AMBER("amber", 0xE89A3C, 0x100C08, 0x3A2210, 0xFFD9A0, 0xFFC966, 0xF2E6C9, 0x9A8C78, 0x6A6058),
    SLATE("slate", 0x7FA3C8, 0x0C1016, 0x223042, 0xC8DCF0, 0x9FD0FF, 0xE4EAF2, 0x8A96A6, 0x5A6472),
    FOREST("forest", 0x6CBF5A, 0x08100A, 0x1E3A1C, 0xC8F0C0, 0xD8F07A, 0xE6F2DC, 0x8CA088, 0x5E6A5A),
    OCEAN("ocean", 0x3CA8E8, 0x060E16, 0x10324A, 0xA0D8FF, 0x7FE0FF, 0xDCEEF8, 0x7E98AC, 0x52646E),
    ROSE("rose", 0xE8708F, 0x120A0C, 0x3E1A24, 0xFFC0D0, 0xFFB0C8, 0xF6E4E8, 0xA48890, 0x6E5A60),
    MONO("mono", 0xC8C8C8, 0x0C0C0C, 0x2A2A2A, 0xFFFFFF, 0xFFFFFF, 0xE8E8E8, 0x909090, 0x606060);

    public final String id;
    final int accent;
    final int base;
    final int header;
    final int hover;
    final int highlight;
    final int text;
    final int muted;
    final int disabled;

    PanelTheme(String id, int accent, int base, int header, int hover, int highlight, int text, int muted, int disabled) {
        this.id = id;
        this.accent = accent;
        this.base = base;
        this.header = header;
        this.hover = hover;
        this.highlight = highlight;
        this.text = text;
        this.muted = muted;
        this.disabled = disabled;
    }

    public Component displayName() {
        return Lang.tr("theme." + id).withStyle(s -> s.withColor(accent));
    }

    public static PanelTheme byId(String id) {
        for (PanelTheme t : values()) if (t.id.equals(id)) return t;
        return AMBER;
    }

    /** Secili temayi ve saydamligi ekranlarin kullandigi renk alanlarina yazar. Ekranlar init'te cagirir. */
    public static void apply() {
        PanelTheme t = ModOptions.panelTheme;
        int alpha = Math.round(ModOptions.panelOpacity * 255 / 100F) << 24;
        QuietPleaseScreen.ACCENT = 0xFF000000 | t.accent;
        QuietPleaseScreen.ACCENT_SOFT = 0x80000000 | t.accent;
        QuietPleaseScreen.ACCENT_GLOW = 0x30000000 | t.accent;
        QuietPleaseScreen.ACCENT_CLEAR = t.accent;
        QuietPleaseScreen.PANEL_BG = alpha | t.base;
        QuietPleaseScreen.HEADER_BG = 0x80000000 | t.header;
        QuietPleaseScreen.ROW_HOVER = 0x24000000 | t.hover;
        QuietPleaseScreen.GOLD = 0xFF000000 | t.highlight;
        QuietPleaseScreen.TEXT = 0xFF000000 | t.text;
        QuietPleaseScreen.MUTED = 0xFF000000 | t.muted;
        QuietPleaseScreen.DISABLED = 0xFF000000 | t.disabled;
        QuietPleaseScreen.ICON_DIM = 0xA0000000 | t.base;
    }

    /** Satir boyu: kompakt satirda dugmeler 16 piksel. */
    public static boolean compact() {
        return ModOptions.panelCompact;
    }
}
