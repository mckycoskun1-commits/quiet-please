package com.quietplease;

import com.mojang.logging.LogUtils;
import com.quietplease.gui.MenuButton;
import com.quietplease.gui.QuietPleaseScreen;
import com.quietplease.music.MusicSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

public class QuietPlease {
    public static final String MODID = "quietplease";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static boolean autoDumpDone = false;

    public static void init() {
        MusicSettings.load();
        com.quietplease.music.ListenStats.load();
        LOGGER.info("Quiet Please loaded.");
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        com.quietplease.music.Playlist.clientTick(mc);
        com.quietplease.music.MusicControl.clientTick(mc);
        com.quietplease.music.Loudness.clientTick(mc);
        com.quietplease.music.MusicMixer.clientTick(mc);
        com.quietplease.music.FocusMute.clientTick(mc);
        com.quietplease.music.ListenStats.clientTick();
        QuietPleaseKeys.tick(mc);
        com.quietplease.gui.HudIndicator.tick(mc);
        if (guiTestTicks >= 0) guiTestTick(mc);
        DevAudioTest.tick(mc);
        DevCustomizeTest.tick(mc);
        if (!autoDumpDone && mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) onScreenInit(mc.gui.screen());
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen
                && System.getenv("QUIETPLEASE_AUTODUMP") != null
                && com.quietplease.platform.Services.PLATFORM.isDevelopment()) {
            mc.options.onboardAccessibility = false;
            mc.options.save();
            mc.gui.setScreen(new TitleScreen(true));
        }
    }

    /**
     * Gelistirme testi (QUIETPLEASE_AUTODUMP=gui): paneli acar, ornek ayarlar ve bir onizlemeyle
     * ekran goruntusu alir, sonra ornek ayarlari geri alir.
     */
    private static int guiTestTicks = -1;

    private static void guiTestTick(Minecraft mc) {
        guiTestTicks++;
        var tracks = guiTestTicks <= 190 ? com.quietplease.music.MusicLibrary.scan().get("minecraft") : null;
        switch (guiTestTicks) {
            case 100 -> {
                normalizeBackup = com.quietplease.music.ModOptions.normalize;
                com.quietplease.music.ModOptions.normalize = true; // olcum arka planda test boyunca surer
                MusicSettings.setEnabled(tracks.get(2).id(), false);
                MusicSettings.setVolume(tracks.get(3).id(), 40);
                mc.gui.setScreen(new QuietPleaseScreen(new TitleScreen()));
            }
            case 108 -> {
                // Mod filtresine gercek fare yolundan (MouseHandler) sag tik: "Tumu"den bir geri -> son mod olmali
                int w = mc.getWindow().getGuiScaledWidth();
                int rowW = Math.min(w - 20, 420);
                double x = (w - rowW) / 2.0 + (rowW - 150 - 96 - 8) + 4 + 75;
                LOGGER.info("GUITEST mod filtresi once: {}", modFilterValue(mc));
                realMouse(mc, x, 42, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
                LOGGER.info("GUITEST mod filtresi sag tiktan sonra: {}", modFilterValue(mc));
                realMouse(mc, x, 42, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                LOGGER.info("GUITEST mod filtresi sol tiktan sonra: {}", modFilterValue(mc));
                realMouse(mc, x, 42, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
                LOGGER.info("GUITEST mod filtresi tekrar sag tik: {}", modFilterValue(mc));
            }
            case 112 -> shot(mc, "quietplease-modfilter.png");
            case 114 -> mc.gui.setScreen(new QuietPleaseScreen(new TitleScreen())); // filtre sifirlansin
            case 118 -> {
                LOGGER.info("GUITEST muzik ses seviyesi: {}", mc.options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MUSIC));
                shot(mc, "quietplease-panel.png"); // "su an calan" cubugu, onizleme yok
            }
            // Menu muzigi calarken: Ayarlar ve ESC menusundeki dugme + altindaki "calan sarki" yazisi
            case 120 -> mc.gui.setScreen(new OptionsScreen(new TitleScreen(), mc.options));
            case 135 -> shot(mc, "quietplease-options.png");
            // Ayarlar ekrani
            case 136 -> mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(new TitleScreen(),
                    com.quietplease.gui.QuietPleaseSettingsScreen.Tab.MUSIC));
            case 141 -> shot(mc, "quietplease-settings.png");
            // Calma listesi: birkac ornek sarki, ilki hemen calsin (ilerleme cubugu gorunsun)
            case 142 -> {
                playlistBackup = com.quietplease.music.Playlist.snapshot();
                playlistModeBackup = com.quietplease.music.ModOptions.playlistMode;
                com.quietplease.music.Playlist.clear();
                for (int i : new int[] {4, 9, 1, 12, 6}) {
                    if (i < tracks.size()) com.quietplease.music.Playlist.add(tracks.get(i).id());
                }
                // Dongu dugmesi ve Favoriler grubu gorunsun
                if (tracks.size() > 12) {
                    com.quietplease.music.Playlist.toggleLoop(tracks.get(9).id());
                    for (int i : new int[] {4, 12}) {
                        if (!com.quietplease.music.Playlist.isFavorite(tracks.get(i).id())) {
                            com.quietplease.music.Playlist.toggleFavorite(tracks.get(i).id());
                        }
                    }
                }
                com.quietplease.music.ModOptions.playlistMode = true;
                com.quietplease.music.Playlist.playNow(0);
                mc.gui.setScreen(new com.quietplease.gui.QuietPlaylistScreen(new TitleScreen()));
            }
            case 148 -> {
                // Imlec 3. satirin ustunde: o satirda turuncu cizgi, calan 1. satirda yesil cizgi gorunmeli
                for (var child : mc.gui.screen().children()) {
                    if (child instanceof net.minecraft.client.gui.components.AbstractSelectionList<?> rows && rows.children().size() > 2) {
                        // satirin ilk dugmesinin (▶) solundaki ad alani
                        Object row = rows.children().get(2);
                        if (row instanceof net.minecraft.client.gui.components.events.ContainerEventHandler c && !c.children().isEmpty()
                                && c.children().get(0) instanceof net.minecraft.client.gui.components.AbstractWidget play) {
                            realMouse(mc, play.getX() - 60, play.getY() + 9, -1);
                        }
                    }
                }
            }
            case 150 -> {
                var playing = com.quietplease.music.Playlist.playing();
                boolean ok = playing != null && playing.trackId.equals(com.quietplease.music.Playlist.tracks().get(0))
                        && com.quietplease.music.Playlist.size() == 5;
                LOGGER.info("GUITEST calma listesi menude: {} ({}, listede {} sarki)", ok ? "BASARILI" : "HATA",
                        playing == null ? "calmiyor" : playing.trackId, com.quietplease.music.Playlist.size());
                shot(mc, "quietplease-playlist.png");
            }
            // Kayitli liste: siradan once calar, sarkilar listede kalir
            case 151 -> {
                savedList = com.quietplease.music.Playlist.createList("Calm");
                if (savedList != null) {
                    for (int i : new int[] {2, 5, 7, 10, 13}) {
                        if (i < tracks.size()) com.quietplease.music.Playlist.listAdd(savedList, tracks.get(i).id());
                    }
                    com.quietplease.music.Playlist.createList("Building");
                    com.quietplease.music.Playlist.startList(savedList, 1);
                    mc.gui.setScreen(new com.quietplease.gui.QuietPlaylistScreen(new TitleScreen(), savedList));
                }
            }
            case 156 -> {
                var playing = com.quietplease.music.Playlist.playing();
                boolean ok = savedList != null && playing != null && playing.fromList == savedList
                        && playing.trackId.equals(savedList.tracks().get(1)) && savedList.size() == 5
                        && com.quietplease.music.Playlist.size() == 5;
                LOGGER.info("GUITEST kayitli liste: {} (calan {}, listede {}, sirada {})", ok ? "BASARILI" : "HATA",
                        playing == null ? "yok" : playing.trackId, savedList == null ? -1 : savedList.size(), com.quietplease.music.Playlist.size());
                shot(mc, "quietplease-playlist-saved.png");
            }
            case 157 -> {
                // Liste degistirme tusu: Calm -> Building -> kapali
                String first = com.quietplease.QuietPleaseKeys.nextList().getString();
                String second = com.quietplease.QuietPleaseKeys.nextList().getString();
                LOGGER.info("GUITEST liste degistirme: {} | {} | etkin {}", first, second, com.quietplease.music.Playlist.activeList());
                for (var l : java.util.List.copyOf(com.quietplease.music.Playlist.lists())) com.quietplease.music.Playlist.deleteList(l);
                mc.gui.setScreen(new QuietPleaseScreen(new TitleScreen()));
            }
            case 160 -> shot(mc, "quietplease-favorites.png");
            // (ESC menusu test edilemiyor: PauseScreen bir dunya/oyuncu ister, ana menude acilinca coker)
            // Onizleme (arka plan muzigini susturur, o yuzden en sona)
            case 165 -> {
                mc.gui.setScreen(new QuietPleaseScreen(new TitleScreen()));
                mc.getSoundManager().pauseAllExcept(); // ESC ile duraklatilmis oyunu taklit et: calan sesler bekler
                LOGGER.info("GUITEST onizleme basladi: {}", com.quietplease.music.MusicPreview.play(tracks.get(1)));
            }
            case 185 -> {
                LOGGER.info("GUITEST onizleme (duraklatilmisken) caliyor mu: {}", com.quietplease.music.MusicPreview.isActive());
                shot(mc, "quietplease-preview.png");
            }
            case 190 -> {
                mc.getSoundManager().resume();
                MusicSettings.reset(tracks.get(2).id());
                MusicSettings.reset(tracks.get(3).id());
                // Ikinci asama: bir deneme dunyasi olusturup ESC menusunu ve oyun ici paneli dene
                var settings = new net.minecraft.world.level.LevelSettings("qptest-" + System.currentTimeMillis(),
                        net.minecraft.world.level.GameType.CREATIVE,
                        new net.minecraft.world.level.LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false),
                        true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        new net.minecraft.world.level.levelgen.WorldOptions(0L, false, false),
                        net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, new TitleScreen());
                worldJoinTick = -1;
            }
            default -> {
                if (guiTestTicks <= 190) return;
                if (worldJoinTick < 0) {
                    if (mc.player != null && mc.level != null) worldJoinTick = guiTestTicks;
                    else if (guiTestTicks > 190 + 20 * 120) { LOGGER.error("GUITEST dunya 2 dakikada acilmadi"); guiTestTicks = -1; }
                    return;
                }
                int t = guiTestTicks - worldJoinTick;
                if (t == 60) {
                    com.quietplease.music.ModOptions.hudIndicator = true;
                    // Calma listesi modu acik: oyunun "oyun muzigi" yerine listedeki siradaki parca calmali
                    expectedTrack = nextUpcoming();
                    mc.getMusicManager().stopPlaying();
                    mc.getMusicManager().startPlaying(net.minecraft.sounds.Musics.GAME);
                } else if (t == 69) {
                    String shown = com.quietplease.gui.SongPopup.visibleTitle();
                    boolean ok = shown != null && expectedTrack != null && shown.equals(com.quietplease.music.MusicTrack.title(expectedTrack));
                    LOGGER.info("GUITEST sarki bildirimi: {} (kart: {})", ok ? "BASARILI" : "HATA", shown);
                    com.quietplease.gui.HudIndicator.invalidate();
                    com.quietplease.gui.HudIndicator.tick(mc);
                    String hud = com.quietplease.gui.HudIndicator.currentText();
                    LOGGER.info("GUITEST ekranda sarki gostergesi: {} ({})", hud != null && expectedTrack != null
                            && hud.contains(com.quietplease.music.MusicTrack.title(expectedTrack)) ? "BASARILI" : "HATA", hud);
                    shot(mc, "quietplease-popup.png");
                } else if (t == 70 || t == 115) {
                    var playing = com.quietplease.music.Playlist.playing();
                    boolean ok = playing != null && playing.trackId.equals(expectedTrack)
                            && expectedTrack.equals(com.quietplease.music.Playlist.currentTrack())
                            && (t == 70 || !com.quietplease.music.Playlist.contains(skippedTrack)
                                    || com.quietplease.music.Playlist.isLooping(skippedTrack));
                    LOGGER.info("GUITEST calma listesi {}: {} (beklenen {}, calan {})", t == 70 ? "oyun muzigi yerine" : "Atla sonrasi",
                            ok ? "BASARILI" : "HATA", expectedTrack, playing == null ? "yok" : playing.trackId);
                    if (t == 70) {
                        com.quietplease.music.ModOptions.hudIndicator = false;
                        skippedTrack = expectedTrack;
                        expectedTrack = nextUpcoming();
                        popupPositionBackup = com.quietplease.music.ModOptions.popupPosition;
                        com.quietplease.music.ModOptions.popupPosition = com.quietplease.music.ModOptions.PopupPosition.LEFT_MIDDLE;
                        fadingSound = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                        com.quietplease.music.MusicControl.skip();
                    }
                } else if (t == 85) {
                    float f = fadingSound == null ? -1 : com.quietplease.music.MusicControl.fadeFactor(fadingSound);
                    boolean ok = com.quietplease.music.MusicControl.isFading() && f > 0 && f < 1
                            && mc.getSoundManager().isActive(fadingSound);
                    LOGGER.info("GUITEST yumusak atlama: {} (carpan {})", ok ? "BASARILI" : "HATA", f);
                } else if (t == 116) {
                    // Duraklat: sarki "calan" kalir, oyun yeni sarki baslatmaz
                    pausedSound = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    String r = com.quietplease.music.MusicControl.togglePause();
                    LOGGER.info("GUITEST duraklat: {} ({})", r.equals("key.pause.paused")
                            && com.quietplease.music.MusicControl.isPaused(pausedSound) ? "BASARILI" : "HATA", r);
                } else if (t == 119) {
                    var now = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    boolean held = now == pausedSound && mc.getSoundManager().isActive(pausedSound)
                            && com.quietplease.music.MusicControl.isPaused();
                    String r = com.quietplease.music.MusicControl.togglePause();
                    LOGGER.info("GUITEST devam: {} (bekledi {}, {})", held && r.equals("key.pause.resumed")
                            && !com.quietplease.music.MusicControl.isPaused() ? "BASARILI" : "HATA", held, r);
                } else if (t == 120) {
                    // Calan sarkiyi kapat: hemen durmali, siradaki baslamali, sarki listeden cikmamali
                    var playing = com.quietplease.music.Playlist.playing();
                    disabledTrack = playing == null ? null : playing.trackId;
                    disabledSound = playing;
                    if (disabledTrack != null) {
                        MusicSettings.setEnabled(disabledTrack, false);
                        MusicSettings.applyToPlayingSounds();
                    }
                } else if (t == 123) {
                    var playing = com.quietplease.music.Playlist.playing();
                    boolean ok = disabledTrack != null && disabledSound != null && !mc.getSoundManager().isActive(disabledSound)
                            && playing != null && !playing.trackId.equals(disabledTrack)
                            && com.quietplease.music.Playlist.contains(disabledTrack);
                    LOGGER.info("GUITEST kapatilan sarki durdu: {} (kapatilan {}, simdi {})", ok ? "BASARILI" : "HATA",
                            disabledTrack, playing == null ? "yok" : playing.trackId);
                    if (disabledTrack != null) MusicSettings.reset(disabledTrack);
                    shot(mc, "quietplease-popup-left.png");
                } else if (t == 125) {
                    com.quietplease.music.ModOptions.popupPosition = popupPositionBackup;
                    mc.pauseGame(false);
                } else if (t == 145) shot(mc, "quietplease-pause.png");
                else if (t == 147) mc.gui.setScreen(new QuietPleaseScreen(mc.gui.screen()));
                else if (t == 165) {
                    LOGGER.info("GUITEST oyun ici panel: oyun duraklatildi mi: {}", mc.isPaused());
                    shot(mc, "quietplease-ingame.png");
                } else if (t == 168) {
                    mc.gui.setScreen(new com.quietplease.gui.SongPopupSettingsScreen(null));
                } else if (t == 176) {
                    shot(mc, "quietplease-popup-settings.png");
                } else if (t == 178) {
                    com.quietplease.music.ModOptions.popupPosition = com.quietplease.music.ModOptions.PopupPosition.LEFT_TOP;
                    com.quietplease.music.ModOptions.popupScale = 150;
                    com.quietplease.music.ModOptions.popupOffsetX = 20;
                    com.quietplease.music.ModOptions.popupOffsetY = 30;
                    com.quietplease.music.ModOptions.popupBackground = com.quietplease.music.ModOptions.PopupBackground.FRAMED;
                    com.quietplease.music.ModOptions.popupTitleColor = com.quietplease.music.ModOptions.PopupColor.AQUA.rgb;
                    com.quietplease.music.ModOptions.popupModColor = com.quietplease.music.ModOptions.PopupColor.WHITE.rgb;
                    com.quietplease.music.ModOptions.popupTextStyle = com.quietplease.music.ModOptions.TextStyle.BOLD;
                    mc.gui.setScreen(new com.quietplease.gui.SongPopupSettingsScreen(null));
                } else if (t == 186) {
                    shot(mc, "quietplease-popup-settings-custom.png");
                } else if (t == 188) {
                    com.quietplease.music.ModOptions.resetPopup();
                    mc.gui.setScreen(new com.quietplease.gui.SongPopupSettingsScreen(null));
                } else if (t == 190) {
                    var screen = mc.gui.screen();
                    int w = screen.width;
                    int h = screen.height;
                    int[] b = com.quietplease.gui.SongPopup.previewBounds(w, h);
                    double grabX = b[0] + b[2] / 2.0;
                    double grabY = b[1] + b[3] / 2.0;
                    var info = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
                    screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(grabX, grabY, info), false);
                    double toX = 20 + b[2] / 2.0;
                    double toY = 20 + b[3] / 2.0;
                    screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(toX, toY, info), toX - grabX, toY - grabY);
                    screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(toX, toY, info));
                    int[] after = com.quietplease.gui.SongPopup.previewBounds(w, h);
                    boolean ok = com.quietplease.music.ModOptions.popupPosition == com.quietplease.music.ModOptions.PopupPosition.LEFT_TOP
                            && Math.abs(after[0] - 20) <= 1 && Math.abs(after[1] - 20) <= 1;
                    LOGGER.info("GUITEST bildirimi surukleme: {} (yer {}, kenar {}, dikey {}, kart {},{})", ok ? "BASARILI" : "HATA",
                            com.quietplease.music.ModOptions.popupPosition, com.quietplease.music.ModOptions.popupOffsetX,
                            com.quietplease.music.ModOptions.popupOffsetY, after[0], after[1]);
                } else if (t == 196) {
                    shot(mc, "quietplease-popup-drag.png");
                } else if (t == 198) {
                    com.quietplease.music.ModOptions.resetPopup();
                    mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(null, com.quietplease.gui.QuietPleaseSettingsScreen.Tab.BEHAVIOR));
                } else if (t == 204) {
                    shot(mc, "quietplease-behavior.png");
                    var current = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    var file = com.quietplease.music.MusicLibrary.soundOf(current) == null ? null : com.quietplease.music.MusicLibrary.soundOf(current).getLocation();
                    float target = com.quietplease.music.Loudness.target();
                    Float level = file == null ? null : com.quietplease.music.Loudness.level(file);
                    float factor = file == null ? 1 : com.quietplease.music.Loudness.factor(file);
                    boolean ok = !Float.isNaN(target) && (level == null || level.isNaN() || Math.abs(factor - 1) > 0.0001F
                            || Math.abs(level - target) < 0.01F);
                    LOGGER.info("GUITEST ses esitleme: {} (hedef {} LUFS, bekleyen {}, calan {} = {} LUFS, carpan {})",
                            ok ? "BASARILI" : "HATA", target, com.quietplease.music.Loudness.pending(), file, level, factor);
                    LOGGER.info("GUITEST karistirici: kisma {}, plak yakinda {}, savasta {}", com.quietplease.music.MusicMixer.duck(),
                            com.quietplease.music.MusicMixer.jukeboxNear(), com.quietplease.music.MusicMixer.inCombat());
                } else if (t == 206) {
                    mc.gui.setScreen(null);
                    // Kendi muzigin: klasordeki dosya gercekten calmali (kaynak yoneticisi uzerinden akis)
                    try {
                        customTrack = DevSelfTest.installTestSong(com.quietplease.music.MusicLibrary.scan().get("minecraft").stream()
                                .filter(tr -> tr.id().getPath().startsWith("music/menu/")).findFirst().orElseThrow().id());
                        com.quietplease.music.MusicControl.playFromHistory(customTrack, false);
                    } catch (Exception e) {
                        LOGGER.error("GUITEST kendi muzigin kurulamadi", e);
                    }
                } else if (t == 216) {
                    var current = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    var channels = ((com.quietplease.mixin.SoundEngineAccessor) ((com.quietplease.mixin.SoundManagerAccessor)
                            mc.getSoundManager()).quietplease$getSoundEngine()).quietplease$getInstanceToChannel();
                    var channel = current == null ? null : channels.get(current);
                    boolean ok = current instanceof com.quietplease.music.Playlist.PlaylistSound ps && ps.trackId.equals(customTrack)
                            && channel != null && !channel.isStopped()
                            && com.quietplease.music.ListenStats.historyIds().indexOf(customTrack) == 0;
                    LOGGER.info("GUITEST kendi muzigin caliyor: {} (calan {})", ok ? "BASARILI" : "HATA",
                            com.quietplease.music.MusicLibrary.soundOf(current) == null ? "yok" : com.quietplease.music.MusicLibrary.soundOf(current).getLocation());
                    // Onceki: gecmisteki bir onceki sarki tekrar calmali
                    var history = com.quietplease.music.ListenStats.historyIds();
                    previousExpected = history.size() > 1 ? history.get(1) : null;
                    LOGGER.info("GUITEST onceki tusu mesaji: {}", QuietPleaseKeys.previous().getString());
                } else if (t == 226) {
                    var current = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    var history = com.quietplease.music.ListenStats.historyIds();
                    boolean ok = previousExpected != null && current instanceof com.quietplease.music.Playlist.PlaylistSound ps
                            && ps.replay && ps.trackId.equals(previousExpected) && customTrack.equals(history.get(0));
                    LOGGER.info("GUITEST onceki sarki: {} (beklenen {}, calan {}, gecmis basi {})", ok ? "BASARILI" : "HATA",
                            previousExpected, current instanceof com.quietplease.music.Playlist.PlaylistSound ps2 ? ps2.trackId : "yok",
                            history.isEmpty() ? "bos" : history.get(0));
                    // Bir daha calma: calan sarki kapanmali ve durmali
                    previousSound = current;
                    LOGGER.info("GUITEST bir daha calma mesaji: {}", QuietPleaseKeys.disablePlaying(mc).getString());
                } else if (t == 230) {
                    // Oyun, durdurulan bir sesi baslangicindan sonraki 20 tick boyunca "aktif" sayar; kanalin durduguna bak
                    var oldChannel = previousSound == null ? null : ((com.quietplease.mixin.SoundEngineAccessor)
                            ((com.quietplease.mixin.SoundManagerAccessor) mc.getSoundManager()).quietplease$getSoundEngine())
                            .quietplease$getInstanceToChannel().get(previousSound);
                    boolean ok = previousExpected != null && MusicSettings.isDisabled(previousExpected)
                            && previousSound != null && (oldChannel == null || oldChannel.isStopped());
                    var nowMusic = ((com.quietplease.mixin.MusicManagerAccessor) mc.getMusicManager()).quietplease$getCurrentMusic();
                    LOGGER.info("GUITEST bir daha calma: {} (kapali {}, eski ses hala caliyor {}, ayni nesne {}, simdi {})", ok ? "BASARILI" : "HATA",
                            previousExpected != null && MusicSettings.isDisabled(previousExpected),
                            oldChannel != null && !oldChannel.isStopped(), nowMusic == previousSound,
                            com.quietplease.music.MusicLibrary.soundOf(nowMusic) == null ? "yok" : com.quietplease.music.MusicLibrary.soundOf(nowMusic).getLocation());
                    if (previousExpected != null) MusicSettings.reset(previousExpected);
                    MusicSettings.save();
                    mc.gui.setScreen(new com.quietplease.gui.ListenHistoryScreen(null, com.quietplease.gui.ListenHistoryScreen.Tab.RECENT));
                } else if (t == 236) {
                    shot(mc, "quietplease-history.png");
                    mc.gui.setScreen(new com.quietplease.gui.ListenHistoryScreen(null, com.quietplease.gui.ListenHistoryScreen.Tab.TOP));
                } else if (t == 240) {
                    shot(mc, "quietplease-stats.png");
                    mc.gui.setScreen(new com.quietplease.gui.ListenHistoryScreen(null, com.quietplease.gui.ListenHistoryScreen.Tab.NEVER));
                } else if (t == 244) {
                    shot(mc, "quietplease-never.png");
                    mc.gui.setScreen(new QuietPleaseScreen(null));
                } else if (t == 250) {
                    shot(mc, "quietplease-custom-group.png");
                    mc.gui.setScreen(new com.quietplease.gui.QuietPleaseSettingsScreen(null, com.quietplease.gui.QuietPleaseSettingsScreen.Tab.DISPLAY));
                } else if (t == 254) {
                    shot(mc, "quietplease-settings-ingame.png");
                    mc.gui.setScreen(null);
                    DevSelfTest.removeTestSong();
                    if (customTrack != null) com.quietplease.music.ListenStats.forget(customTrack);
                } else if (t == 256) {
                    // Sohbet onerileri: istemci komutunun onerileri dunyada gorunmeli
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("/quietplease list ", false));
                } else if (t == 260) {
                    if (mc.gui.screen() != null) mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_TAB, 0, 0, false));
                } else if (t == 266) {
                    shot(mc, "quietplease-chat-suggest.png");
                } else if (t >= 268 && t < 290) {
                    // Dunyada gorsel secici: esya aranip secilir, panelde gorunur (2.3.1)
                    DevCustomizeTest.inWorldIconStep(mc, t - 268);
                } else if (t == 290) {
                    // Ornek calma listesini geri al
                    if (playlistBackup != null) com.quietplease.music.Playlist.restore(playlistBackup);
                    com.quietplease.music.ModOptions.playlistMode = playlistModeBackup;
                    com.quietplease.music.ModOptions.normalize = normalizeBackup;
                    MusicSettings.save();
                    LOGGER.info("GUITEST bitti");
                    if ("1".equals(System.getenv("QUIETPLEASE_AUTOSTOP"))) mc.stop(); // tools\customize-test.ps1 -Mode gui
                    guiTestTicks = -1;
                }
            }
        }
    }

    private static int worldJoinTick = -1;
    private static net.minecraft.resources.Identifier customTrack;
    private static net.minecraft.resources.Identifier previousExpected;
    private static net.minecraft.client.resources.sounds.SoundInstance previousSound;
    private static com.quietplease.music.ModOptions.PopupPosition popupPositionBackup = com.quietplease.music.ModOptions.PopupPosition.RIGHT_MIDDLE;
    private static net.minecraft.client.resources.sounds.SoundInstance fadingSound;
    private static net.minecraft.client.resources.sounds.SoundInstance pausedSound;
    private static net.minecraft.client.resources.sounds.SoundInstance disabledSound;
    private static net.minecraft.resources.Identifier disabledTrack;
    private static net.minecraft.resources.Identifier expectedTrack;
    private static net.minecraft.resources.Identifier skippedTrack;

    private static net.minecraft.resources.Identifier nextUpcoming() {
        var order = com.quietplease.music.Playlist.upcoming();
        return order.isEmpty() ? null : com.quietplease.music.Playlist.tracks().get(order.get(0));
    }
    private static com.quietplease.music.Playlist.SavedList savedList;
    private static com.google.gson.JsonObject playlistBackup;
    private static boolean playlistModeBackup;
    private static boolean normalizeBackup;

    /**
     * Gelistirme testi: imleci bir GUI noktasina tasir ve istenirse oyunun kendi fare kodundan (MouseHandler.onButton)
     * basip birakir; boylece yukleyicilerin (Fabric/NeoForge/Forge) fare olaylari da araya girer.
     *
     * @param button InputConstants.MOUSE_BUTTON_LEFT / RIGHT; -1 = sadece imleci tasi
     */
    private static void realMouse(Minecraft mc, double guiX, double guiY, int button) {
        try {
            var window = mc.getWindow();
            Class<?> type = net.minecraft.client.MouseHandler.class;
            var xpos = type.getDeclaredField("xpos");
            var ypos = type.getDeclaredField("ypos");
            xpos.setAccessible(true);
            ypos.setAccessible(true);
            xpos.setDouble(mc.mouseHandler, guiX * window.getScreenWidth() / window.getGuiScaledWidth());
            ypos.setDouble(mc.mouseHandler, guiY * window.getScreenHeight() / window.getGuiScaledHeight());
            if (button < 0) return;
            var onButton = type.getDeclaredMethod("onButton", long.class, net.minecraft.client.input.MouseButtonInfo.class, int.class);
            onButton.setAccessible(true);
            var info = new net.minecraft.client.input.MouseButtonInfo(button, 0);
            onButton.invoke(mc.mouseHandler, window.handle(), info, 1);
            onButton.invoke(mc.mouseHandler, window.handle(), info, 0);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("GUITEST fare olayi gonderilemedi", e);
        }
    }

    /** Ekrandaki mod filtresi dugmesinin degeri (yoksa "-"). */
    private static String modFilterValue(Minecraft mc) {
        for (var child : mc.gui.screen().children()) {
            if (child instanceof net.minecraft.client.gui.components.CycleButton<?> cycle && cycle.getValue() instanceof String s) {
                return s.isEmpty() ? "(Tumu)" : s;
            }
        }
        return "-";
    }

    private static void shot(Minecraft mc, String name) {
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1,
                msg -> LOGGER.info("GUITEST ekran goruntusu: {}", msg.getString()));
    }

    /**
     * Gelistirme/test kolayligi: QUIETPLEASE_AUTODUMP ortam degiskeni ayarliysa, ana menu ilk acildiginda
     * (tum sesler yuklenmis olur) oz-testi calistirir ve muzik listesini quietplease-tracks.txt dosyasina yazar.
     * QUIETPLEASE_AUTODUMP=gui ise Ayarlar ekranlarinin ekran goruntulerini de alir.
     */
    public static void onScreenInit(Screen screen) {
        if (!com.quietplease.platform.Services.PLATFORM.isDevelopment()) return;
        String mode = System.getenv("QUIETPLEASE_AUTODUMP");
        if (autoDumpDone || !(screen instanceof TitleScreen) || mode == null || Minecraft.getInstance().gui.overlay() != null) return;
        autoDumpDone = true;
        try {
            DevSelfTest.run();
            LOGGER.info("QUIETPLEASE_AUTODUMP: liste yazildi -> {}", QuietPleaseCommands.writeDump().toAbsolutePath());
        } catch (Exception e) {
            LOGGER.error("QUIETPLEASE_AUTODUMP basarisiz", e);
        }
        if (mode.equals("gui")) guiTestTicks = 0;
        if (mode.equals("audio")) DevAudioTest.start();
        if (mode.equals("custom")) DevCustomizeTest.start();
    }
}
