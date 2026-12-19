package com.quietplease;

import com.mojang.blaze3d.platform.InputConstants;
import com.quietplease.gui.ColorPicker;
import com.quietplease.gui.SongPopup;
import com.quietplease.gui.SongPopupSettingsScreen;
import com.quietplease.music.ModOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

/**
 * Sadece gelistirmede (QUIETPLEASE_AUTODUMP=custom): 2.3.1 ozellestirme ekranlarini acar, fareyle dener, ekran
 * goruntusu alir, sonuclari "CUSTOMTEST ... BASARILI/HATA" olarak loga yazar ve oyunu kapatir. Ayarlari sonunda geri alir.
 */
final class DevCustomizeTest {

    private static int tick = -1;
    private static com.google.gson.JsonObject backup;

    private DevCustomizeTest() {}

    static void start() {
        tick = 0;
        backup = com.quietplease.music.MusicSettings.snapshotOptions();
    }

    static void tick(Minecraft mc) {
        if (tick < 0) return;
        tick++;
        Screen s = mc.gui.screen();
        switch (tick) {
            case 20 -> {
                ModOptions.resetPopup();
                mc.gui.setScreen(new SongPopupSettingsScreen(null));
            }
            case 30 -> {
                int[] b = SongPopup.previewBounds(s.width, s.height);
                click(s, b[0] + b[2] / 2.0, b[1] + b[3] / 2.0);
                release(s, b[0] + b[2] / 2.0, b[1] + b[3] / 2.0);
            }
            case 34 -> shot(mc, "custom-popup-selected.png");
            case 36 -> {
                // Sol ust tutamaktan 40 px sola cek: buyumeli, sag alt kose yerinde kalmali
                int[] b = SongPopup.previewBounds(s.width, s.height);
                int right = b[0] + b[2];
                int bottom = b[1] + b[3];
                int before = ModOptions.popupScale;
                double hx = b[0] - 2;
                double hy = b[1] - 2;
                click(s, hx, hy);
                drag(s, hx - 40, hy - 10);
                release(s, hx - 40, hy - 10);
                int[] a = SongPopup.previewBounds(s.width, s.height);
                boolean ok = ModOptions.popupScale > before && Math.abs(a[0] + a[2] - right) <= 2 && Math.abs(a[1] + a[3] - bottom) <= 2;
                log("sol ustten buyutme", ok, "boyut " + before + " -> " + ModOptions.popupScale + ", sag alt " + right + "," + bottom
                        + " -> " + (a[0] + a[2]) + "," + (a[1] + a[3]));
            }
            case 40 -> shot(mc, "custom-popup-resized.png");
            case 42 -> {
                // Sag ust renk dugmesi: panel acilmali
                int[] b = SongPopup.previewBounds(s.width, s.height);
                double cx = Math.min(b[0] + b[2] + 1, s.width - 7);
                double cy = Math.max(b[1] - 2, 7);
                click(s, cx, cy);
                release(s, cx, cy);
                log("renk dugmesi paneli acar", hexBox(s) != null && hexBox(s).isVisible(), "");
            }
            case 46 -> shot(mc, "custom-color-panel.png");
            case 48 -> {
                // Carkta sag kenara (ton 0 = kirmizi, tam doygun) tikla
                EditBox hex = hexBox(s);
                int wheelRight = hex.getX() - 5 - 8 - 5 - 1;
                int wheelCy = hex.getY() + ColorPicker.WHEEL / 2;
                int before = ModOptions.popupTitleColor;
                click(s, wheelRight - 1, wheelCy);
                release(s, wheelRight - 1, wheelCy);
                int c = ModOptions.popupTitleColor;
                boolean red = (c >> 16 & 0xFF) > 200 && (c >> 8 & 0xFF) < 60 && (c & 0xFF) < 60;
                log("cark rengi sarki adina yazar", red && c != before, String.format("#%06X -> #%06X, kod %s", before, c, hex.getValue()));
            }
            case 50 -> {
                // Kodu yaz: carka ve sarki adina yansimali
                EditBox hex = hexBox(s);
                hex.setValue("#33CCFF");
                log("hex kodu renge yansir", ModOptions.popupTitleColor == 0x33CCFF, String.format("#%06X", ModOptions.popupTitleColor));
                hex.setValue("#33CCF");
                log("gecersiz kod rengi degistirmez", ModOptions.popupTitleColor == 0x33CCFF, String.format("#%06X", ModOptions.popupTitleColor));
                hex.setValue("#33CCFF");
            }
            case 52 -> {
                // Mod adina tikla, sonra koyu yesil yaz: mod adi rengi degismeli, sarki adi degismemeli
                int[] t = SongPopup.previewTextBounds(1, s.width, s.height);
                click(s, t[0] + t[2] / 2.0, t[1] + t[3] / 2.0);
                release(s, t[0] + t[2] / 2.0, t[1] + t[3] / 2.0);
                EditBox hex = hexBox(s);
                hex.setValue("#2E8B57");
                log("mod adi secilip boyanir", ModOptions.popupModColor == 0x2E8B57 && ModOptions.popupTitleColor == 0x33CCFF,
                        String.format("sarki #%06X, mod #%06X", ModOptions.popupTitleColor, ModOptions.popupModColor));
            }
            case 56 -> shot(mc, "custom-color-mod.png");
            case 58 -> {
                // Karartma cubugunda alta yakin tikla: renk koyulasmali
                EditBox hex = hexBox(s);
                int barX = hex.getX() - 5 - 8 + 4;
                int before = ModOptions.popupModColor;
                click(s, barX, hex.getY() + ColorPicker.WHEEL - 6);
                release(s, barX, hex.getY() + ColorPicker.WHEEL - 6);
                int after = ModOptions.popupModColor;
                log("karartma cubugu", brightness(after) < brightness(before), String.format("#%06X -> #%06X", before, after));
            }
            case 60 -> {
                // Config: hex olarak yazilip okunmali; eski renk adi da okunmali
                var o = com.quietplease.music.MusicSettings.snapshotOptions();
                String title = o.get("popupTitleColor").getAsString();
                o.addProperty("popupModColor", "aqua");
                com.quietplease.music.MusicSettings.restoreOptions(o);
                log("config hex ve eski renk adi", title.equals("#33CCFF") && ModOptions.popupModColor == 0x66FFFF,
                        title + ", aqua -> " + String.format("#%06X", ModOptions.popupModColor));
            }
            case 62 -> {
                // Bos yere tikla: secim ve panel kapanmali
                click(s, 3, s.height / 2.0);
                release(s, 3, s.height / 2.0);
                log("bos yere tiklama paneli kapatir", !hexBox(s).isVisible(), "");
            }
            case 64 -> shot(mc, "custom-popup-done.png");
            // ---- Menu dugmesi: kose, renk, mod adi
            case 66 -> {
                ModOptions.menuCorner = ModOptions.MenuCorner.LEFT_BOTTOM;
                ModOptions.nowPlayingColor = 0xFF8FD0;
                ModOptions.nowPlayingShowMod = false;
                mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new net.minecraft.client.gui.screens.TitleScreen(), mc.options));
            }
            case 68 -> {
                var b = menuButton(s);
                log("menu dugmesi sol altta", b != null && b.getX() == 6 && b.getY() + b.getHeight() == s.height - 6,
                        b == null ? "dugme yok" : b.getX() + "," + b.getY());
            }
            case 72 -> shot(mc, "custom-menu-left-bottom.png");
            case 74 -> {
                ModOptions.menuCorner = ModOptions.MenuCorner.LEFT_TOP;
                ModOptions.nowPlayingShowMod = true;
                mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new net.minecraft.client.gui.screens.TitleScreen(), mc.options));
            }
            case 76 -> {
                var b = menuButton(s);
                log("menu dugmesi sol ustte", b != null && b.getX() == 6 && b.getY() == 6, b == null ? "dugme yok" : b.getX() + "," + b.getY());
            }
            case 80 -> shot(mc, "custom-menu-left-top.png");
            case 82 -> mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(null, com.quietplease.gui.QuietPleaseSettingsScreen.Tab.DISPLAY));
            case 84 -> {
                var b = buttonWithText(s, Lang.tr("settings.now_playing_color").getString());
                if (b != null) {
                    click(s, b.getX() + 5, b.getY() + 5);
                    release(s, b.getX() + 5, b.getY() + 5);
                }
                EditBox hex = hexBox(s);
                boolean open = hex != null && hex.isVisible();
                if (open) hex.setValue("#FFA040");
                log("yazi rengi carki", open && ModOptions.nowPlayingColor == 0xFFA040, String.format("#%06X", ModOptions.nowPlayingColor));
            }
            case 88 -> shot(mc, "custom-settings-display.png");
            // ---- Oyun ekranindaki sarki gostergesi: ayar ekrani
            case 90 -> {
                ModOptions.resetHud();
                mc.gui.setScreen(new com.quietplease.gui.HudSettingsScreen(null));
            }
            case 92 -> {
                int[] b = com.quietplease.gui.HudIndicator.previewBounds(s.width, s.height);
                log("gosterge varsayilan sol ust", b[0] == 4 && b[1] == 4, b[0] + "," + b[1]);
                // Sag alta surukle
                click(s, b[0] + b[2] / 2.0, b[1] + b[3] / 2.0);
                drag(s, s.width - b[2] / 2.0 - 4, s.height - b[3] / 2.0 - 4);
                release(s, s.width - b[2] / 2.0 - 4, s.height - b[3] / 2.0 - 4);
                log("gosterge suruklenip sag alta tasinir", ModOptions.hudPosition == ModOptions.PopupPosition.RIGHT_BOTTOM,
                        ModOptions.hudPosition.id + " +" + ModOptions.hudOffsetX + "," + ModOptions.hudOffsetY);
            }
            case 94 -> {
                int[] b = com.quietplease.gui.HudIndicator.previewBounds(s.width, s.height);
                int right = b[0] + b[2];
                int bottom = b[1] + b[3];
                double hx = b[0] - 2;
                double hy = b[1] - 2;
                click(s, hx, hy);
                drag(s, hx - 60, hy);
                release(s, hx - 60, hy);
                int[] a = com.quietplease.gui.HudIndicator.previewBounds(s.width, s.height);
                log("gosterge sol ustten buyur", ModOptions.hudScale > 100 && Math.abs(a[0] + a[2] - right) <= 2 && Math.abs(a[1] + a[3] - bottom) <= 2,
                        ModOptions.hudScale + "%, sag alt " + (a[0] + a[2]) + "," + (a[1] + a[3]));
            }
            case 96 -> {
                int[] b = com.quietplease.gui.HudIndicator.previewBounds(s.width, s.height);
                double cx = Math.min(b[0] + b[2] + 1, s.width - 7);
                double cy = Math.max(b[1] - 2, 7);
                click(s, cx, cy);
                release(s, cx, cy);
                EditBox hex = hexBox(s);
                boolean open = hex != null && hex.isVisible();
                if (open) hex.setValue("#C79BFF");
                log("gosterge rengi", open && ModOptions.hudColor == 0xC79BFF, String.format("#%06X", ModOptions.hudColor));
            }
            case 99 -> shot(mc, "custom-hud-settings.png");
            // ---- Panel gorunumu
            case 101 -> {
                ModOptions.panelTheme = com.quietplease.gui.PanelTheme.OCEAN;
                ModOptions.panelOpacity = 90;
                ModOptions.panelCompact = true;
                mc.gui.setScreen(new com.quietplease.gui.PanelSettingsScreen(null));
            }
            case 104 -> shot(mc, "custom-panel-settings.png");
            case 106 -> mc.gui.setScreen(new com.quietplease.gui.QuietPleaseScreen(null));
            case 112 -> shot(mc, "custom-panel-ocean.png");
            case 113 -> {
                ModOptions.panelTheme = com.quietplease.gui.PanelTheme.ROSE;
                ModOptions.panelCompact = false;
                mc.gui.setScreen(new com.quietplease.gui.QuietPlaylistScreen(null));
            }
            case 118 -> shot(mc, "custom-playlist-rose.png");
            case 120 -> {
                com.quietplease.music.MusicSettings.save();
                com.google.gson.JsonObject o = com.quietplease.music.MusicSettings.snapshotOptions();
                log("panel ayarlari configte", "rose".equals(o.get("panelTheme").getAsString()) && o.get("panelOpacity").getAsInt() == 90
                        && !o.get("panelCompact").getAsBoolean(), o.get("panelTheme") + " " + o.get("panelOpacity") + " " + o.get("panelCompact"));
            }
            case 122 -> {
                mc.gui.setScreen(null);
                com.quietplease.music.MusicSettings.restoreOptions(backup);
                com.quietplease.music.MusicSettings.save();
                QuietPlease.LOGGER.info("CUSTOMTEST bitti");
            }
            case 130 -> mc.stop();
            default -> {}
        }
    }

    private static float brightness(int rgb) {
        return Math.max(rgb >> 16 & 0xFF, Math.max(rgb >> 8 & 0xFF, rgb & 0xFF));
    }

    private static net.minecraft.client.gui.components.Button menuButton(Screen s) {
        return buttonWithText(s, Lang.tr("options.button").getString());
    }

    private static net.minecraft.client.gui.components.Button buttonWithText(Screen s, String text) {
        for (var child : s.children()) {
            if (child instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(text)) return b;
        }
        return null;
    }

    private static EditBox hexBox(Screen s) {
        for (var child : s.children()) if (child instanceof EditBox e) return e;
        return null;
    }

    private static final MouseButtonInfo LEFT = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);

    private static void click(Screen s, double x, double y) {
        s.mouseClicked(new MouseButtonEvent(x, y, LEFT), false);
    }

    private static void drag(Screen s, double x, double y) {
        s.mouseDragged(new MouseButtonEvent(x, y, LEFT), 0, 0);
    }

    private static void release(Screen s, double x, double y) {
        s.mouseReleased(new MouseButtonEvent(x, y, LEFT));
    }

    private static void log(String what, boolean ok, String detail) {
        QuietPlease.LOGGER.info("CUSTOMTEST {}: {} {}", what, ok ? "BASARILI" : "HATA", detail);
    }

    private static void shot(Minecraft mc, String name) {
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1,
                msg -> QuietPlease.LOGGER.info("CUSTOMTEST ekran goruntusu: {}", msg.getString()));
    }
}
