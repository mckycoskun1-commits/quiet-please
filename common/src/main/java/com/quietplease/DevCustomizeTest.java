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
    private static com.quietplease.music.MusicTrack track;

    private DevCustomizeTest() {}

    /**
     * Ayarlarin test oncesi hali bir dosyada da tutulur: test yarida cokerse bir sonraki calismada once o geri
     * yuklenir (yoksa testin degerleri gelistirme config'inde kalir ve sonraki testleri bozar).
     */
    private static java.nio.file.Path backupFile() {
        return com.quietplease.platform.Services.PLATFORM.configDir().resolve("quietplease-customtest-backup.json");
    }

    static void start() {
        tick = 0;
        java.nio.file.Path file = backupFile();
        try {
            if (java.nio.file.Files.exists(file)) {
                com.quietplease.music.MusicSettings.restoreOptions(com.google.gson.JsonParser.parseString(
                        java.nio.file.Files.readString(file)).getAsJsonObject());
                com.quietplease.music.MusicSettings.save();
                QuietPlease.LOGGER.warn("CUSTOMTEST onceki yarim kalan testin ayarlari geri yuklendi");
            }
            backup = com.quietplease.music.MusicSettings.snapshotOptions();
            java.nio.file.Files.writeString(file, backup.toString());
        } catch (java.io.IOException | RuntimeException e) {
            QuietPlease.LOGGER.error("CUSTOMTEST yedek dosyasi okunamadi/yazilamadi", e);
            backup = com.quietplease.music.MusicSettings.snapshotOptions();
        }
    }

    private static void testLockedConfig() {
        java.nio.file.Path file = com.quietplease.platform.Services.PLATFORM.configDir().resolve("quietplease.json");
        String icon = ModOptions.popupIcon;
        try {
            java.io.InputStream shortHold = new java.io.FileInputStream(file.toFile());
            Thread release = new Thread(() -> {
                try (shortHold) {
                    Thread.sleep(150);
                } catch (InterruptedException | java.io.IOException e) {
                    QuietPlease.LOGGER.warn("CUSTOMTEST kilit birakilamadi", e);
                }
            });
            release.start();
            ModOptions.popupIcon = "item:minecraft:clock";
            com.quietplease.music.MusicSettings.save();
            com.quietplease.music.MusicSettings.flush();
            release.join();
            log("dosya kisa sure kilitliyken kayit yazilir", java.nio.file.Files.readString(file).contains("minecraft:clock"), "");

            try (java.io.InputStream longHold = new java.io.FileInputStream(file.toFile())) {
                ModOptions.popupIcon = "item:minecraft:compass";
                com.quietplease.music.MusicSettings.save();
                com.quietplease.music.MusicSettings.flush();
            }
            com.quietplease.music.MusicSettings.flush();
            log("yazilamayan kayit kilit kalkinca yazilir", java.nio.file.Files.readString(file).contains("minecraft:compass"), "");
        } catch (java.io.IOException | InterruptedException e) {
            log("kilitli dosya testi", false, e.toString());
        }
        ModOptions.popupIcon = icon;
    }

    private static void finish() {
        // Deneme resimleri oyuncunun secicisinde kalmasin
        try {
            java.nio.file.Files.deleteIfExists(com.quietplease.gui.Icons.folder().resolve("qp-test.png"));
            java.nio.file.Files.deleteIfExists(com.quietplease.gui.Icons.folder().resolve("qp-bad.png"));
            com.quietplease.gui.Icons.reload();
        } catch (java.io.IOException e) {
            QuietPlease.LOGGER.warn("CUSTOMTEST deneme resimleri silinemedi", e);
        }
        com.quietplease.music.MusicSettings.restoreOptions(backup);
        com.quietplease.music.MusicSettings.save();
        try {
            java.nio.file.Files.deleteIfExists(backupFile());
        } catch (java.io.IOException e) {
            QuietPlease.LOGGER.warn("CUSTOMTEST yedek dosyasi silinemedi", e);
        }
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
                mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new net.minecraft.client.gui.screens.TitleScreen(), mc.options, false));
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
                mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new net.minecraft.client.gui.screens.TitleScreen(), mc.options, false));
            }
            case 76 -> {
                var b = menuButton(s);
                log("menu dugmesi sol ustte", b != null && b.getX() == 6 && b.getY() == 6, b == null ? "dugme yok" : b.getX() + "," + b.getY());
            }
            case 77 -> {
                // Pencere boyutu degisince ekran yeniden yerlesir: dugme cogalmamali
                s.resize(s.width + 40, s.height + 20);
                s.resize(s.width - 40, s.height - 20);
                s.resize(s.width, s.height);
                long count = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b
                        && b.getMessage().getString().equals(Lang.tr("options.button").getString())).count();
                var b = menuButton(s);
                log("yeniden boyutlanmada tek menu dugmesi", count == 1 && b != null && b.getX() == 6 && b.getY() == 6, count + " dugme");
            }
            case 80 -> shot(mc, "custom-menu-left-top.png");
            case 82 -> mc.gui.setScreen(new com.quietplease.gui.MenuButtonSettingsScreen(null));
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
            case 87 -> shot(mc, "custom-menu-settings.png");
            case 88 -> mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(null, com.quietplease.gui.QuietPleaseSettingsScreen.Tab.DISPLAY));
            case 90 -> {
                log("ekran sekmesinde 4 satir", buttonWithText(s, Lang.tr("settings.customize.hud").getString()) != null
                        && buttonWithText(s, Lang.tr("settings.panel_settings").getString()) != null, "");
                shot(mc, "custom-settings-display.png");
            }
            // ---- Oyun ekranindaki sarki gostergesi: ayar ekrani
            case 91 -> {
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
            case 97 -> {
                pressButton(s, Lang.tr("settings.now_playing_color").getString());
                EditBox hex = hexBox(s);
                boolean open = hex != null && hex.isVisible();
                if (open) hex.setValue("#FFD060");
                log("gosterge yazi rengi dugmesi", open && ModOptions.hudColor == 0xFFD060, String.format("#%06X", ModOptions.hudColor));
            }
            case 99 -> shot(mc, "custom-hud-settings.png");
            // ---- Panel gorunumu
            case 101 -> {
                ModOptions.panelTheme = com.quietplease.gui.PanelTheme.OCEAN;
                ModOptions.panelOpacity = 90;
                ModOptions.panelCompact = true;
                mc.gui.setScreen(new com.quietplease.gui.PanelSettingsScreen(null));
            }
            case 102 -> pressButton(s, net.minecraft.network.chat.CommonComponents.optionNameValue(Lang.tr("panel.theme"), com.quietplease.gui.PanelTheme.OCEAN.displayName()).getString());
            case 103 -> shot(mc, "custom-theme-list.png");
            case 104 -> {
                var b = buttonWithText(s, net.minecraft.network.chat.CommonComponents.optionNameValue(Lang.tr("panel.theme"), com.quietplease.gui.PanelTheme.OCEAN.displayName()).getString());
                if (b != null) {
                    double x = b.getX() + 40;
                    double y = b.getY() + b.getHeight() + 2 + 2 + (com.quietplease.gui.PanelTheme.values().length - 1) * 14 + 7;
                    click(s, x, y);
                    release(s, x, y);
                }
                EditBox hex = hexBox(s);
                boolean open = hex != null && hex.isVisible();
                if (open) hex.setValue("#40E0A0");
                log("tema listesinden ozel tema ve cerceve rengi", ModOptions.panelTheme == com.quietplease.gui.PanelTheme.CUSTOM && open && ModOptions.customAccent == 0x40E0A0,
                        ModOptions.panelTheme.id + " " + String.format("#%06X", ModOptions.customAccent));
            }
            case 105 -> shot(mc, "custom-panel-settings.png");
            case 106 -> {
                ModOptions.panelTheme = com.quietplease.gui.PanelTheme.OCEAN;
                mc.gui.setScreen(new com.quietplease.gui.QuietPleaseScreen(null));
            }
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
            // ---- Sarki gorselleri
            case 122 -> {
                ModOptions.resetPanel();
                writeTestPictures();
                track = com.quietplease.music.MusicLibrary.scan().values().stream().flatMap(java.util.List::stream)
                        .filter(t -> t.kind() == com.quietplease.music.MusicTrack.Kind.MUSIC && t.namespace().equals("minecraft"))
                        .min(java.util.Comparator.comparing(com.quietplease.music.MusicTrack::title)).orElse(null);
                log("deneme resmi okunur, bozuk dosya okunmaz", com.quietplease.gui.Icons.isReadable("qp-test.png")
                        && !com.quietplease.gui.Icons.isReadable("qp-bad.png"), "");
                if (track != null) mc.gui.setScreen(new com.quietplease.gui.IconPickerScreen(null, track));
            }
            // Ana menude (dunya yok): secici "Kendi resimlerim" ile acilir; Esyalar sekmesi not gosterir, aramada cokmez
            case 124 -> log("ana menude secici resimlerle acilir", buttonWithText(s, Lang.tr("icon.open_folder").getString()) != null, "");
            case 125 -> pressButton(s, Lang.tr("icon.tab.items").getString());
            case 127 -> {
                EditBox box = hexBox(s); // secicideki tek EditBox arama kutusu
                if (box != null) box.setValue("diamond");
                double[] c = cell(s, 0);
                click(s, c[0], c[1]);
                release(s, c[0], c[1]);
            }
            case 129 -> {
                log("esya sekmesi dunya disinda cokmez", s instanceof com.quietplease.gui.IconPickerScreen && hexBox(s) != null, "");
                shot(mc, "custom-icon-items-note.png");
            }
            case 133 -> pressButton(s, Lang.tr("icon.tab.files").getString());
            case 135 -> {
                // Dosyalar alfabetik: qp-bad.png (okunamaz) once, qp-test.png sonra. Once bozuga tikla: secilmemeli.
                int bad = -1;
                int good = -1;
                java.util.List<String> names = com.quietplease.gui.Icons.listFiles();
                for (int i = 0; i < names.size(); i++) {
                    if (names.get(i).equals("qp-bad.png")) bad = i;
                    if (names.get(i).equals("qp-test.png")) good = i;
                }
                if (bad >= 0) {
                    double[] c = cell(s, bad);
                    click(s, c[0], c[1]);
                    release(s, c[0], c[1]);
                }
                if (good >= 0) {
                    double[] c = cell(s, good);
                    click(s, c[0], c[1]);
                    release(s, c[0], c[1]);
                }
            }
            case 137 -> shot(mc, "custom-icon-files.png");
            case 138 -> pressButton(s, net.minecraft.network.chat.CommonComponents.GUI_DONE.getString());
            case 139 -> {
                String spec = track == null ? null : com.quietplease.music.TrackIcons.get(track.id());
                boolean file = track != null && com.quietplease.gui.Icons.of(track) instanceof com.quietplease.gui.Icons.FileIcon;
                log("kendi resmi secilir", "file:qp-test.png".equals(spec) && file, String.valueOf(spec));
                // Config'e yazilip geri okunmali
                com.quietplease.music.MusicSettings.save();
                com.quietplease.music.MusicSettings.load();
                log("gorsel configten geri okunur", track != null && "file:qp-test.png".equals(com.quietplease.music.TrackIcons.get(track.id())), "");
                testLockedConfig();
                ModOptions.popupIconSingle = true;
                ModOptions.popupIcon = "item:minecraft:nether_star";
                var popupIcon = track == null ? null : com.quietplease.gui.Icons.forPopup(track);
                log("bildirimde tek gorsel", popupIcon instanceof com.quietplease.gui.Icons.ItemIcon, String.valueOf(popupIcon));
                ModOptions.popupIconSingle = false;
                log("bildirimde sarkinin kendi gorseli", track != null && com.quietplease.gui.Icons.forPopup(track) instanceof com.quietplease.gui.Icons.FileIcon, "");
                ModOptions.popupIconSingle = false;
                log("ana menude yedek esya resimleri", com.quietplease.gui.ItemArt.fallbackReady(net.minecraft.world.item.Items.JUKEBOX)
                        && com.quietplease.gui.ItemArt.fallbackReady(net.minecraft.world.item.Items.MUSIC_DISC_CAT), "");
                mc.gui.setScreen(com.quietplease.gui.IconPickerScreen.forPopup(null));
            }
            case 140 -> pressButton(s, Lang.tr("icon.none").getString());
            case 141 -> {
                boolean none = !ModOptions.popupShowIcon;
                mc.gui.setScreen(com.quietplease.gui.IconPickerScreen.forPopup(null));
                log("bildirim secicisi: resim yok", none, "");
            }
            case 142 -> pressButton(s, Lang.tr("icon.song_own").getString());
            case 143 -> {
                log("bildirim secicisi: sarkinin kendi", ModOptions.popupShowIcon && !ModOptions.popupIconSingle, "");
                mc.gui.setScreen(new com.quietplease.gui.QuietPleaseScreen(null));
            }
            case 145 -> shot(mc, "custom-icon-panel.png");
            case 147 -> {
                seekSound = anyMusic();
                if (seekSound != null) com.quietplease.music.MusicSeek.seek(seekSound, 30);
                else QuietPlease.LOGGER.warn("CUSTOMTEST sarma: calan muzik yok");
            }
            case 149 -> {
                var mode = ModOptions.unfocused;
                int level = ModOptions.unfocusedVolume;
                java.util.function.Function<String, String> conv = json -> {
                    ModOptions.unfocusedVolume = 30;
                    ModOptions.read(com.google.gson.JsonParser.parseString(json).getAsJsonObject());
                    return ModOptions.unfocused.id + "/" + ModOptions.unfocusedVolume;
                };
                String a = conv.apply("{\"unfocusedVolume\":0,\"muteAllUnfocused\":false}");
                String b = conv.apply("{\"unfocusedVolume\":100,\"muteAllUnfocused\":true}");
                String c = conv.apply("{\"unfocusedVolume\":100,\"muteAllUnfocused\":false}");
                String d = conv.apply("{\"unfocused\":\"lower\",\"unfocusedVolume\":40}");
                log("eski alt+tab ayarlari tek ayara cevrilir", a.equals("lower/0") && b.equals("mute/30") && c.equals("off/30") && d.equals("lower/40"),
                        a + " " + b + " " + c + " " + d);
                ModOptions.unfocused = mode;
                ModOptions.unfocusedVolume = level;
            }
            case 207 -> {
                if (seekSound != null) {
                    int pos = com.quietplease.music.MusicSeek.positionSeconds(seekSound);
                    boolean alive = anyMusic() == seekSound;
                    log("sarkida ileri sarma", alive && pos >= 30 && pos <= 36 && com.quietplease.music.MusicSeek.SWAPS.get() > 0,
                            "konum " + pos + " sn, akis " + com.quietplease.music.MusicSeek.SWAPS.get() + ", caliyor " + alive);
                }
            }
            case 209 -> shot(mc, "custom-seek.png");
            case 210 -> mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(null, com.quietplease.gui.QuietPleaseSettingsScreen.Tab.BEHAVIOR));
            case 213 -> {
                shot(mc, "custom-settings-behavior.png");
                boolean button = buttonWithText(s, Lang.tr("feedback.button").getString()) != null;
                java.net.URI uri = com.quietplease.gui.FeedbackScreen.formUri("Merhaba & test: \u00e7al\u0131yor? 100%");
                String u = uri.toString();
                QuietPlease.LOGGER.info("CUSTOMTEST geri bildirim linki: {}", u);
                log("geri bildirim dugmesi ve form linki", button && u.startsWith("https://docs.google.com/forms/") && u.contains("entry.2115497852=Merhaba%20%26%20test")
                        && u.contains("Quiet%20Please%20") && !u.contains("+"), u.length() + " karakter");
                mc.gui.setScreen(new com.quietplease.gui.FeedbackScreen(s));
            }
            case 214 -> {
                for (var c : s.children()) if (c instanceof net.minecraft.client.gui.components.MultiLineEditBox b) b.setValue("The seek bar is great. Could it also show the next song?");
            }
            case 216 -> shot(mc, "custom-feedback.png");
            case 218 -> {
                if (track != null) com.quietplease.music.TrackIcons.set(track.id(), null);
                mc.gui.setScreen(null);
                finish();
                QuietPlease.LOGGER.info("CUSTOMTEST bitti");
            }
            case 226 -> mc.stop();
            default -> {}
        }
    }

    private static float brightness(int rgb) {
        return Math.max(rgb >> 16 & 0xFF, Math.max(rgb >> 8 & 0xFF, rgb & 0xFF));
    }

    private static com.quietplease.music.MusicTrack worldTrack;

    /** GUI testinin dunya bolumunden cagrilir: secicide esya aranip secilir, panelde gorunur, sonra geri alinir. */
    static void inWorldIconStep(Minecraft mc, int step) {
        Screen s = mc.gui.screen();
        switch (step) {
            case 0 -> {
                worldTrack = com.quietplease.music.MusicLibrary.scan().values().stream().flatMap(java.util.List::stream)
                        .filter(t -> t.kind() == com.quietplease.music.MusicTrack.Kind.MUSIC && t.namespace().equals("minecraft"))
                        .min(java.util.Comparator.comparing(com.quietplease.music.MusicTrack::title)).orElse(null);
                if (worldTrack != null) mc.gui.setScreen(new com.quietplease.gui.IconPickerScreen(null, worldTrack));
            }
            case 3 -> {
                EditBox box = hexBox(s);
                if (box != null) box.setValue("diamond");
                double[] c = cell(s, 0);
                click(s, c[0], c[1]);
                release(s, c[0], c[1]);
            }
            case 5 -> shot(mc, "quietplease-icon-items.png");
            case 6 -> pressButton(s, net.minecraft.network.chat.CommonComponents.GUI_DONE.getString());
            case 7 -> {
                String spec = worldTrack == null ? null : com.quietplease.music.TrackIcons.get(worldTrack.id());
                QuietPlease.LOGGER.info("GUITEST gorsel seciciden esya: {} ({})",
                        spec != null && spec.startsWith("item:") && spec.contains("diamond") ? "BASARILI" : "HATA", spec);
                mc.gui.setScreen(new com.quietplease.gui.QuietPleaseScreen(null));
            }
            case 14 -> shot(mc, "quietplease-icon-panel.png");
            case 16 -> {
                if (worldTrack != null) com.quietplease.music.TrackIcons.set(worldTrack.id(), null);
                mc.gui.setScreen(null);
            }
            default -> {}
        }
    }

    /** Gorsel secicideki i. hucrenin ortasi (IconPickerScreen ile ayni yerlesim). */
    private static net.minecraft.client.resources.sounds.SoundInstance seekSound;

    /** Calan bir arka plan muzigi sesi (menu muzigi). */
    private static net.minecraft.client.resources.sounds.SoundInstance anyMusic() {
        var engine = ((com.quietplease.mixin.SoundManagerAccessor) Minecraft.getInstance().getSoundManager()).quietplease$getSoundEngine();
        for (var e : ((com.quietplease.mixin.SoundEngineAccessor) engine).quietplease$getInstanceToChannel().entrySet()) {
            if (e.getKey().getSource() == net.minecraft.sounds.SoundSource.MUSIC && !e.getValue().isStopped()
                    && !(e.getKey() instanceof com.quietplease.music.MusicPreview.PreviewSound)) return e.getKey();
        }
        return null;
    }

    private static double[] cell(Screen s, int i) {
        int w = Math.min(s.width - 40, 360);
        w -= w % 20;
        int cols = Math.max(1, w / 20);
        int left = (s.width - w) / 2;
        return new double[] {left + (i % cols) * 20 + 10, 78 + (i / cols) * 20 + 10};
    }

    private static void pressButton(Screen s, String text) {
        var b = buttonWithText(s, text);
        if (b == null) {
            QuietPlease.LOGGER.warn("CUSTOMTEST dugme bulunamadi: {}", text);
            return;
        }
        click(s, b.getX() + 3, b.getY() + 3);
        release(s, b.getX() + 3, b.getY() + 3);
    }

    /** config/quietplease/icons altina 80x40 iki renkli bir PNG ve PNG olmayan bir "qp-bad.png" yazar. */
    private static void writeTestPictures() {
        try {
            java.nio.file.Path dir = com.quietplease.gui.Icons.folder();
            java.nio.file.Files.createDirectories(dir);
            try (com.mojang.blaze3d.platform.NativeImage img = com.quietplease.gui.GuiTexture.newImage(80, 40)) {
                for (int y = 0; y < 40; y++) {
                    for (int x = 0; x < 80; x++) com.quietplease.gui.GuiTexture.setArgb(img, x, y, x < 40 ? 0xFFFF4060 : 0xFF40A0FF);
                }
                img.writeToFile(dir.resolve("qp-test.png"));
            }
            java.nio.file.Files.writeString(dir.resolve("qp-bad.png"), "bu bir resim degil");
            com.quietplease.gui.Icons.reload();
        } catch (java.io.IOException e) {
            QuietPlease.LOGGER.error("CUSTOMTEST deneme resimleri yazilamadi", e);
        }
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
