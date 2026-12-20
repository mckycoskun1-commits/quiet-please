package com.quietplease.music;

import com.google.gson.JsonObject;
import com.quietplease.Lang;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.util.Mth;

/**
 * Modun genel ayarlari (Ayarlar ekrani). config/quietplease.json icindeki "options" bolumunde saklanir:
 * <pre>
 * "options": { "nowPlayingText": true, "pauseMenuButton": true, "optionsButton": true, "showAmbient": false,
 *              "playlistMode": false, "gap": "vanilla", "gapMinSeconds": 30, "gapMaxSeconds": 60 }
 * </pre>
 * Eski dosyalarda bu bolum yoktur; o zaman varsayilanlar kullanilir.
 */
public final class ModOptions {

    /** Iki arka plan sarkisi arasindaki sessizlik. */
    public enum Gap {
        /** Oyunun kendi suresi (degismez). */
        VANILLA("vanilla"),
        /** 30-60 sn. */
        SHORT("short"),
        /** Neredeyse hic (1 sn). */
        NONE("none"),
        /** Kaydiricilardaki en kisa / en uzun sure. */
        CUSTOM("custom");

        public final String id;

        Gap(String id) {
            this.id = id;
        }

        public Component displayName() {
            return Lang.tr("settings.gap." + id);
        }

        static Gap byId(String id) {
            for (Gap g : values()) if (g.id.equals(id)) return g;
            return VANILLA;
        }
    }

    /** Alt+Tab ile oyundan cikinca ne olur. */
    public enum Unfocused {
        OFF("off"),
        /** Sadece muzik unfocusedVolume yuzdesine iner. */
        LOWER("lower"),
        /** Butun oyun sesleri duyulmayacak kadar kisilir. */
        MUTE("mute");

        public final String id;

        Unfocused(String id) {
            this.id = id;
        }

        public Component displayName() {
            return Lang.tr("behavior.alt_tab." + id);
        }

        static Unfocused byId(String id) {
            for (Unfocused u : values()) if (u.id.equals(id)) return u;
            return OFF;
        }
    }

    public static final int GAP_SLIDER_MAX_SECONDS = 1200;

    public static boolean nowPlayingText = true;
    /** Menu dugmesinin altindaki "calan sarki" yazisinin rengi (0xRRGGBB) ve yazida mod adi. */
    public static int nowPlayingColor = 0x7EE08A;
    public static boolean nowPlayingShowMod = true;
    /** ESC menusu ve Ayarlar ekranlarindaki Quiet Please dugmesinin kosesi. */
    public static MenuCorner menuCorner = MenuCorner.RIGHT_TOP;
    public static boolean pauseMenuButton = true;
    public static boolean optionsButton = true;
    public static boolean showAmbient = false;
    public static boolean playlistMode = false;
    public static Gap gap = Gap.VANILLA;
    public static int gapMinSeconds = 30;
    public static int gapMaxSeconds = 60;
    public static boolean songPopup = true;
    public static PopupPosition popupPosition = PopupPosition.RIGHT_MIDDLE;
    public static boolean fadeOnSkip = true;

    public static int popupScale = 100;
    public static int popupDuration = 4;
    public static int popupOffsetX = 0;
    public static int popupOffsetY = 0;
    /** Sarki adi ve mod adi rengi, 0xRRGGBB. Config'de "#RRGGBB"; eski surumlerin renk adlari ("gold") da okunur. */
    public static int popupTitleColor = PopupColor.GOLD.rgb;
    public static int popupModColor = PopupColor.BEIGE.rgb;
    public static TextStyle popupTextStyle = TextStyle.NORMAL;
    public static boolean popupShadow = true;
    public static PopupBackground popupBackground = PopupBackground.NONE;
    public static boolean popupShowIcon = true;
    public static boolean popupShowMod = true;
    public static boolean popupEqualizer = true;
    /** Bildirimde butun sarkilar icin tek gorsel (popupIcon) mi, yoksa her sarkinin kendi gorseli mi. */
    public static boolean popupIconSingle = false;
    public static String popupIcon = "item:minecraft:jukebox";

    /** Panel gorunumu: renk temasi, arka plan koyulugu (%) ve kompakt satirlar. */
    public static com.quietplease.gui.PanelTheme panelTheme = com.quietplease.gui.PanelTheme.AMBER;
    public static int panelOpacity = 69;
    public static boolean panelCompact = false;
    /** Ozel temanin dort rengi: cerceve, arka plan, yazi, baslik. Diger renkler bunlardan turetilir. */
    public static int customAccent = 0xE89A3C;
    public static int customBase = 0x100C08;
    public static int customText = 0xF2E6C9;
    public static int customHighlight = 0xFFC966;
    public static final int PANEL_OPACITY_MIN = 30;

    /** Oyun ekraninda surekli duran "calan sarki" gostergesi. */
    public static boolean hudIndicator = false;
    public static PopupPosition hudPosition = PopupPosition.LEFT_TOP;
    public static int hudOffsetX = 0;
    public static int hudOffsetY = 0;
    public static int hudScale = 100;
    public static int hudColor = 0x7EE08A;
    public static PopupBackground hudBackground = PopupBackground.SOFT;
    public static boolean hudShowMod = true;
    public static boolean hudShowIdle = false;

    public static final int POPUP_SCALE_MIN = 50;
    public static final int POPUP_SCALE_MAX = 200;
    public static final int POPUP_DURATION_MIN = 2;
    public static final int POPUP_DURATION_MAX = 15;
    public static final int POPUP_OFFSET_X_MAX = 400;
    public static final int POPUP_OFFSET_Y_MAX = 300;

    /** Plak, Alt+Tab ve savas kismasi: 0-100 (%), 5'er adim. 100 = kisma yok. */
    public static final int VOLUME_STEP = 5;
    /** Yumusak gecis: 0-10 sn. */
    public static final int FADE_MAX_SECONDS = 10;
    public static final int[] NO_REPEAT_VALUES = {0, 5, 10};
    public static final int[] FAVORITE_VALUES = {1, 2, 3, 5};

    public static int jukeboxVolume = 0;
    public static Unfocused unfocused = Unfocused.OFF;
    /** "Muzigi kis" seciliyken muzigin indigi yuzde. */
    public static int unfocusedVolume = 30;
    public static int combatVolume = 100;
    public static int fadeSeconds = 2;
    public static int noRepeat = 5;
    public static int favoriteWeight = 2;
    /** Ses seviyesi esitleme: her sarkinin yuksekligi bir kez olculur, hepsi Minecraft muziklerinin seviyesine cekilir. */
    public static boolean normalize = false;
    /** Kendi muzik klasorundeki sarkilar oyunun arka plan muzigine karissin mi. */
    public static boolean customInBackground = true;

    public enum MenuCorner {
        RIGHT_TOP("right_top", true, true),
        LEFT_TOP("left_top", false, true),
        RIGHT_BOTTOM("right_bottom", true, false),
        LEFT_BOTTOM("left_bottom", false, false);

        public final String id;
        public final boolean right;
        public final boolean top;

        MenuCorner(String id, boolean right, boolean top) {
            this.id = id;
            this.right = right;
            this.top = top;
        }

        public Component displayName() {
            return Lang.tr("settings.popup_position." + id);
        }

        static MenuCorner byId(String id) {
            for (MenuCorner c : values()) if (c.id.equals(id)) return c;
            return RIGHT_TOP;
        }
    }

    public enum PopupPosition {
        RIGHT_MIDDLE("right_middle", true, 1),
        RIGHT_TOP("right_top", true, 0),
        RIGHT_BOTTOM("right_bottom", true, 2),
        LEFT_TOP("left_top", false, 0),
        LEFT_MIDDLE("left_middle", false, 1),
        LEFT_BOTTOM("left_bottom", false, 2);

        public final String id;
        public final boolean right;
        public final int row;

        PopupPosition(String id, boolean right, int row) {
            this.id = id;
            this.right = right;
            this.row = row;
        }

        public Component displayName() {
            return Lang.tr("settings.popup_position." + id);
        }

        static PopupPosition byId(String id) {
            for (PopupPosition p : values()) if (p.id.equals(id)) return p;
            return RIGHT_MIDDLE;
        }
    }

    public enum PopupColor {
        GOLD("gold", 0xFFC966),
        BEIGE("beige", 0xD8CCB4),
        WHITE("white", 0xFFFFFF),
        GRAY("gray", 0xAAAAAA),
        YELLOW("yellow", 0xFFFF66),
        ORANGE("orange", 0xFFA040),
        RED("red", 0xFF6666),
        PINK("pink", 0xFF8FD0),
        PURPLE("purple", 0xC79BFF),
        BLUE("blue", 0x7FB2FF),
        AQUA("aqua", 0x66FFFF),
        GREEN("green", 0x7EE08A);

        public final String id;
        public final int rgb;

        PopupColor(String id, int rgb) {
            this.id = id;
            this.rgb = rgb;
        }

        public int argb() {
            return 0xFF000000 | rgb;
        }

        public Component displayName() {
            return Lang.tr("popup.color." + id).withStyle(s -> s.withColor(rgb));
        }

        static PopupColor byId(String id, PopupColor fallback) {
            for (PopupColor c : values()) if (c.id.equals(id)) return c;
            return fallback;
        }
    }

    public enum TextStyle {
        NORMAL("normal", false, false),
        BOLD("bold", true, false),
        ITALIC("italic", false, true),
        BOLD_ITALIC("bold_italic", true, true);

        public final String id;
        public final boolean bold;
        public final boolean italic;

        TextStyle(String id, boolean bold, boolean italic) {
            this.id = id;
            this.bold = bold;
            this.italic = italic;
        }

        public Component displayName() {
            return Lang.tr("popup.style." + id).withStyle(s -> s.withBold(bold).withItalic(italic));
        }

        static TextStyle byId(String id) {
            for (TextStyle t : values()) if (t.id.equals(id)) return t;
            return NORMAL;
        }
    }

    public enum PopupBackground {
        NONE("none"),
        SOFT("soft"),
        DARK("dark"),
        FRAMED("framed");

        public final String id;

        PopupBackground(String id) {
            this.id = id;
        }

        public Component displayName() {
            return Lang.tr("popup.background." + id);
        }

        static PopupBackground byId(String id) {
            for (PopupBackground b : values()) if (b.id.equals(id)) return b;
            return NONE;
        }
    }

    private ModOptions() {}

    // ---------------------------------------------------------------- sarki arasi

    /**
     * Oyunun "durum muzigi" bir arka plan muzigi mi? Sadece bunlarin bekleme suresi degistirilir ve
     * bunlarin yerine calma listesi calar. Ejderha, jenerik ve modlarin "mevcut muzigi kes" isaretli muzikleri
     * (cogu zaman boss muzikleri) haric. Menu ve End vanilla'da da "kes" isaretli ama sadece arka plan muzigi.
     */
    public static boolean isBackground(Music music) {
        if (music instanceof AdjustedMusic) return true; // zaten arka plan diye kopyalanmisti
        if (music == Musics.END_BOSS || music == Musics.CREDITS) return false;
        return !music.replaceCurrentMusic() || music == Musics.MENU || music == Musics.END;
    }

    /** Ayara gore bekleme suresi degistirilmis kopya. Kopyalayinca da {@link #isBackground} dogru kalir. */
    public static final class AdjustedMusic extends Music {
        final Music original;

        AdjustedMusic(Music original, int minTicks, int maxTicks) {
            super(original.getEvent(), minTicks, maxTicks, original.replaceCurrentMusic());
            this.original = original;
        }
    }

    private static Music lastOriginal;
    private static Music lastAdjusted;

    /** MusicManager.tick() her tick'te cagirir. Arka plan muzigi degilse ya da ayar Vanilla ise ayni nesne doner. */
    public static Music adjustGap(Music music) {
        if (music == null || gap == Gap.VANILLA || music instanceof AdjustedMusic || !isBackground(music)) return music;
        int min = gapMinTicks();
        int max = gapMaxTicks();
        // Her tick yeni nesne olusturmamak icin son sonucu sakla
        if (lastOriginal == music && lastAdjusted.getMinDelay() == min && lastAdjusted.getMaxDelay() == max) return lastAdjusted;
        lastOriginal = music;
        lastAdjusted = new AdjustedMusic(music, min, max);
        return lastAdjusted;
    }

    public static int gapMinTicks() {
        return switch (gap) {
            case VANILLA -> -1;
            case SHORT -> 30 * 20;
            case NONE -> 20;
            case CUSTOM -> Math.max(20, Math.min(gapMinSeconds, gapMaxSeconds) * 20);
        };
    }

    public static int gapMaxTicks() {
        return switch (gap) {
            case VANILLA -> -1;
            case SHORT -> 60 * 20;
            case NONE -> 20;
            case CUSTOM -> Math.max(20, Math.max(gapMinSeconds, gapMaxSeconds) * 20);
        };
    }

    // ---------------------------------------------------------------- dosya (MusicSettings okur/yazar)

    static void reset() {
        resetMenu();
        pauseMenuButton = true;
        optionsButton = true;
        showAmbient = false;
        playlistMode = false;
        gap = Gap.VANILLA;
        gapMinSeconds = 30;
        gapMaxSeconds = 60;
        songPopup = true;
        fadeOnSkip = true;
        jukeboxVolume = 0;
        unfocused = Unfocused.OFF;
        unfocusedVolume = 30;
        combatVolume = 100;
        fadeSeconds = 2;
        noRepeat = 5;
        favoriteWeight = 2;
        normalize = false;
        customInBackground = true;
        resetPopup();
        hudIndicator = false;
        resetHud();
        resetPanel();
    }

    /** Menu dugmesi ekranindaki ayarlar: kose, yanindaki sarki yazisi ve rengi. */
    public static void resetMenu() {
        nowPlayingText = true;
        nowPlayingColor = 0x7EE08A;
        nowPlayingShowMod = true;
        menuCorner = MenuCorner.RIGHT_TOP;
    }

    public static void resetPopup() {
        popupPosition = PopupPosition.RIGHT_MIDDLE;
        popupScale = 100;
        popupDuration = 4;
        popupOffsetX = 0;
        popupOffsetY = 0;
        popupTitleColor = PopupColor.GOLD.rgb;
        popupModColor = PopupColor.BEIGE.rgb;
        popupTextStyle = TextStyle.NORMAL;
        popupShadow = true;
        popupBackground = PopupBackground.NONE;
        popupShowIcon = true;
        popupShowMod = true;
        popupEqualizer = true;
        popupIconSingle = false;
        popupIcon = "item:minecraft:jukebox";
    }

    public static void resetPanel() {
        panelTheme = com.quietplease.gui.PanelTheme.AMBER;
        panelOpacity = 69;
        panelCompact = false;
        customAccent = 0xE89A3C;
        customBase = 0x100C08;
        customText = 0xF2E6C9;
        customHighlight = 0xFFC966;
    }

    public static void resetHud() {
        hudPosition = PopupPosition.LEFT_TOP;
        hudOffsetX = 0;
        hudOffsetY = 0;
        hudScale = 100;
        hudColor = 0x7EE08A;
        hudBackground = PopupBackground.SOFT;
        hudShowMod = true;
        hudShowIdle = false;
    }

    public static void read(JsonObject o) {
        reset();
        if (o == null) return;
        nowPlayingText = bool(o, "nowPlayingText", nowPlayingText);
        nowPlayingColor = color(o, "nowPlayingColor", nowPlayingColor);
        nowPlayingShowMod = bool(o, "nowPlayingShowMod", nowPlayingShowMod);
        if (o.has("menuCorner")) menuCorner = MenuCorner.byId(string(o, "menuCorner"));
        pauseMenuButton = bool(o, "pauseMenuButton", pauseMenuButton);
        optionsButton = bool(o, "optionsButton", optionsButton);
        showAmbient = bool(o, "showAmbient", showAmbient);
        playlistMode = bool(o, "playlistMode", playlistMode);
        if (o.has("gap")) gap = Gap.byId(o.get("gap").getAsString().toLowerCase(Locale.ROOT));
        if (o.has("gapMinSeconds")) gapMinSeconds = Mth.clamp(o.get("gapMinSeconds").getAsInt(), 0, GAP_SLIDER_MAX_SECONDS);
        if (o.has("gapMaxSeconds")) gapMaxSeconds = Mth.clamp(o.get("gapMaxSeconds").getAsInt(), 0, GAP_SLIDER_MAX_SECONDS);
        songPopup = bool(o, "songPopup", songPopup);
        if (o.has("popupPosition")) popupPosition = PopupPosition.byId(o.get("popupPosition").getAsString().toLowerCase(Locale.ROOT));
        fadeOnSkip = bool(o, "fadeOnSkip", fadeOnSkip);
        popupScale = integer(o, "popupScale", popupScale, POPUP_SCALE_MIN, POPUP_SCALE_MAX);
        popupDuration = integer(o, "popupDuration", popupDuration, POPUP_DURATION_MIN, POPUP_DURATION_MAX);
        popupOffsetX = integer(o, "popupOffsetX", popupOffsetX, 0, POPUP_OFFSET_X_MAX);
        popupOffsetY = integer(o, "popupOffsetY", popupOffsetY, -POPUP_OFFSET_Y_MAX, POPUP_OFFSET_Y_MAX);
        popupTitleColor = color(o, "popupTitleColor", popupTitleColor);
        popupModColor = color(o, "popupModColor", popupModColor);
        if (o.has("popupTextStyle")) popupTextStyle = TextStyle.byId(string(o, "popupTextStyle"));
        popupShadow = bool(o, "popupShadow", popupShadow);
        if (o.has("popupBackground")) popupBackground = PopupBackground.byId(string(o, "popupBackground"));
        popupShowIcon = bool(o, "popupShowIcon", popupShowIcon);
        popupShowMod = bool(o, "popupShowMod", popupShowMod);
        popupEqualizer = bool(o, "popupEqualizer", popupEqualizer);
        if (o.has("popupIconMode")) popupIconSingle = "single".equals(string(o, "popupIconMode"));
        if (o.has("popupIcon") && TrackIcons.isValidSpec(string(o, "popupIcon"))) popupIcon = string(o, "popupIcon");
        if (o.has("panelTheme")) panelTheme = com.quietplease.gui.PanelTheme.byId(string(o, "panelTheme"));
        panelOpacity = integer(o, "panelOpacity", panelOpacity, PANEL_OPACITY_MIN, 100);
        panelCompact = bool(o, "panelCompact", panelCompact);
        customAccent = color(o, "customAccent", customAccent);
        customBase = color(o, "customBase", customBase);
        customText = color(o, "customText", customText);
        customHighlight = color(o, "customHighlight", customHighlight);
        hudIndicator = bool(o, "hudIndicator", hudIndicator);
        if (o.has("hudPosition")) hudPosition = PopupPosition.byId(string(o, "hudPosition"));
        hudOffsetX = integer(o, "hudOffsetX", hudOffsetX, 0, POPUP_OFFSET_X_MAX);
        hudOffsetY = integer(o, "hudOffsetY", hudOffsetY, -POPUP_OFFSET_Y_MAX, POPUP_OFFSET_Y_MAX);
        hudScale = integer(o, "hudScale", hudScale, POPUP_SCALE_MIN, POPUP_SCALE_MAX);
        hudColor = color(o, "hudColor", hudColor);
        if (o.has("hudBackground")) hudBackground = PopupBackground.byId(string(o, "hudBackground"));
        hudShowMod = bool(o, "hudShowMod", hudShowMod);
        hudShowIdle = bool(o, "hudShowIdle", hudShowIdle);
        jukeboxVolume = integer(o, "jukeboxVolume", jukeboxVolume, 0, 100);
        unfocusedVolume = integer(o, "unfocusedVolume", unfocusedVolume, 0, 100);
        combatVolume = integer(o, "combatVolume", combatVolume, 0, 100);
        fadeSeconds = integer(o, "fadeSeconds", fadeSeconds, 0, FADE_MAX_SECONDS);
        noRepeat = choice(o, "noRepeat", noRepeat, NO_REPEAT_VALUES);
        favoriteWeight = choice(o, "favoriteWeight", favoriteWeight, FAVORITE_VALUES);
        normalize = bool(o, "normalize", normalize);
        customInBackground = bool(o, "customInBackground", customInBackground);
        if (o.has("unfocused")) unfocused = Unfocused.byId(string(o, "unfocused"));
        else if (bool(o, "muteAllUnfocused", false)) unfocused = Unfocused.MUTE;
        else if (o.has("unfocusedVolume") && unfocusedVolume < 100) unfocused = Unfocused.LOWER;
        else unfocused = Unfocused.OFF;
        if (unfocusedVolume >= 100) unfocusedVolume = 30;
        MusicMixer.optionsChanged();
    }

    private static int choice(JsonObject o, String key, int fallback, int[] allowed) {
        if (!o.has(key)) return fallback;
        int v = o.get(key).getAsInt();
        int best = allowed[0];
        for (int a : allowed) if (Math.abs(a - v) < Math.abs(best - v)) best = a;
        return best;
    }

    static JsonObject write() {
        JsonObject o = new JsonObject();
        o.addProperty("nowPlayingText", nowPlayingText);
        o.addProperty("nowPlayingColor", hex(nowPlayingColor));
        o.addProperty("nowPlayingShowMod", nowPlayingShowMod);
        o.addProperty("menuCorner", menuCorner.id);
        o.addProperty("pauseMenuButton", pauseMenuButton);
        o.addProperty("optionsButton", optionsButton);
        o.addProperty("showAmbient", showAmbient);
        o.addProperty("playlistMode", playlistMode);
        o.addProperty("gap", gap.id);
        o.addProperty("gapMinSeconds", gapMinSeconds);
        o.addProperty("gapMaxSeconds", gapMaxSeconds);
        o.addProperty("songPopup", songPopup);
        o.addProperty("popupPosition", popupPosition.id);
        o.addProperty("fadeOnSkip", fadeOnSkip);
        o.addProperty("popupScale", popupScale);
        o.addProperty("popupDuration", popupDuration);
        o.addProperty("popupOffsetX", popupOffsetX);
        o.addProperty("popupOffsetY", popupOffsetY);
        o.addProperty("popupTitleColor", hex(popupTitleColor));
        o.addProperty("popupModColor", hex(popupModColor));
        o.addProperty("popupTextStyle", popupTextStyle.id);
        o.addProperty("popupShadow", popupShadow);
        o.addProperty("popupBackground", popupBackground.id);
        o.addProperty("popupShowIcon", popupShowIcon);
        o.addProperty("popupShowMod", popupShowMod);
        o.addProperty("popupEqualizer", popupEqualizer);
        o.addProperty("popupIconMode", popupIconSingle ? "single" : "song");
        o.addProperty("popupIcon", popupIcon);
        o.addProperty("panelTheme", panelTheme.id);
        o.addProperty("panelOpacity", panelOpacity);
        o.addProperty("panelCompact", panelCompact);
        o.addProperty("customAccent", hex(customAccent));
        o.addProperty("customBase", hex(customBase));
        o.addProperty("customText", hex(customText));
        o.addProperty("customHighlight", hex(customHighlight));
        o.addProperty("hudIndicator", hudIndicator);
        o.addProperty("hudPosition", hudPosition.id);
        o.addProperty("hudOffsetX", hudOffsetX);
        o.addProperty("hudOffsetY", hudOffsetY);
        o.addProperty("hudScale", hudScale);
        o.addProperty("hudColor", hex(hudColor));
        o.addProperty("hudBackground", hudBackground.id);
        o.addProperty("hudShowMod", hudShowMod);
        o.addProperty("hudShowIdle", hudShowIdle);
        o.addProperty("jukeboxVolume", jukeboxVolume);
        o.addProperty("unfocusedVolume", unfocusedVolume);
        o.addProperty("unfocused", unfocused.id);
        o.addProperty("combatVolume", combatVolume);
        o.addProperty("fadeSeconds", fadeSeconds);
        o.addProperty("noRepeat", noRepeat);
        o.addProperty("favoriteWeight", favoriteWeight);
        o.addProperty("normalize", normalize);
        o.addProperty("customInBackground", customInBackground);
        return o;
    }

    private static int integer(JsonObject o, String key, int fallback, int min, int max) {
        return o.has(key) ? Mth.clamp(o.get(key).getAsInt(), min, max) : fallback;
    }

    private static String string(JsonObject o, String key) {
        return o.get(key).getAsString().toLowerCase(Locale.ROOT);
    }

    private static boolean bool(JsonObject o, String key, boolean fallback) {
        return o.has(key) ? o.get(key).getAsBoolean() : fallback;
    }

    /** "#RRGGBB" ya da 2.3.0 ve oncesinin renk adi ("gold", "aqua" ...). Okunamazsa eski deger kalir. */
    static int color(JsonObject o, String key, int fallback) {
        if (!o.has(key)) return fallback;
        String s = o.get(key).getAsString().trim();
        if (s.startsWith("#") && s.length() == 7) {
            try {
                return Integer.parseInt(s.substring(1), 16);
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
        PopupColor named = PopupColor.byId(s.toLowerCase(Locale.ROOT), null);
        return named == null ? fallback : named.rgb;
    }

    static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }
}
