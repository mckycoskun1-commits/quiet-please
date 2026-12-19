package com.quietplease.gui;

import com.quietplease.Lang;
import com.quietplease.music.Loudness;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicMixer;
import com.quietplease.music.MusicSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Quiet Please ayarlari, uc sekmede:
 * Muzik (calma listesi, kendi muzigin, gecmis, sarki arasi), Davranis (muzigin ne zaman kisilacagi, gecisler, ses
 * esitleme, Alt+Tab'da sessiz) ve Ekran (dugmeler, yazilar, sarki bildirimi).
 * Her degisiklik hemen uygulanir; ekran kapaninca config/quietplease.json dosyasina kaydedilir.
 */
public class QuietPleaseSettingsScreen extends Screen {

    public enum Tab {
        MUSIC("music"),
        BEHAVIOR("behavior"),
        DISPLAY("display");

        final String id;

        Tab(String id) {
            this.id = id;
        }
    }

    private static final int BUTTON_W = 150;
    private static final int FULL_W = BUTTON_W * 2 + 8;
    private static final int TAB_W = 100;
    /** Bir alt ekrandan ya da paneli yeniden acinca son bakilan sekme. */
    private static Tab lastTab = Tab.MUSIC;

    @Nullable
    private final Screen parent;
    private Tab tab;
    private int row = 24;
    private int contentTop;
    @Nullable
    private GapSlider minSlider;
    @Nullable
    private GapSlider maxSlider;
    private int gapHeaderY = -1;
    private int hintY = -1;
    private int statusY = -1;
    private int customHeaderY = -1;
    /** Renk panelinin ustundeki (ya da altindaki) ornek: menu dugmesi ve yanindaki yazi, secilen renkte. */
    private int sampleX, sampleY, sampleW;
    @Nullable
    private ColorPicker picker;
    @Nullable
    private Button nowPlayingColorButton;

    public QuietPleaseSettingsScreen(@Nullable Screen parent) {
        this(parent, lastTab);
    }

    public QuietPleaseSettingsScreen(@Nullable Screen parent, Tab tab) {
        super(Lang.tr("settings.title"));
        this.parent = parent;
        this.tab = tab;
    }

    @Override
    protected void init() {
        lastTab = tab;
        minSlider = null;
        maxSlider = null;
        gapHeaderY = -1;
        hintY = -1;
        statusY = -1;
        customHeaderY = -1;
        nowPlayingColorButton = null;
        if (picker == null) picker = new ColorPicker(font);
        boolean compact = height < 270;
        row = compact ? 22 : 24;

        // Sekmeler: secili olan basili (pasif) gorunur
        int tabsLeft = width / 2 - (TAB_W * 3 + 8) / 2;
        for (Tab t : Tab.values()) {
            Button b = Button.builder(Lang.tr("settings.tab." + t.id), x -> switchTo(t))
                    .bounds(tabsLeft + t.ordinal() * (TAB_W + 4), compact ? 26 : 30, TAB_W, 20)
                    .tooltip(Tooltip.create(Lang.tr("settings.tab." + t.id + ".tooltip")))
                    .build();
            b.active = t != tab;
            addRenderableWidget(b);
        }
        contentTop = (compact ? 26 : 30) + 20 + (compact ? 18 : 22);

        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        switch (tab) {
            case MUSIC -> initMusic(left, right, compact);
            case BEHAVIOR -> initBehavior(left, right);
            case DISPLAY -> initDisplay(left, right);
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    private void switchTo(Tab t) {
        if (picker != null) picker.close();
        tab = t;
        hiddenUnderPicker.clear();
        rebuildWidgets();
    }

    private void initMusic(int left, int right, boolean compact) {
        int y = contentTop;
        addRenderableWidget(toggle("settings.playlist_mode", ModOptions.playlistMode)
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.playlist_mode"), (b, v) -> ModOptions.playlistMode = v));
        addRenderableWidget(Button.builder(Lang.tr("playlist.button"), b -> minecraft.gui.setScreen(new QuietPlaylistScreen(this)))
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("playlist.open.tooltip")))
                .build());
        y += row;
        addRenderableWidget(toggle("behavior.custom_music", ModOptions.customInBackground)
                .create(left, y, BUTTON_W, 20, Lang.tr("behavior.custom_music"), (b, v) -> ModOptions.customInBackground = v));
        addRenderableWidget(Button.builder(Lang.tr("settings.custom_folder"), b -> {
                    com.quietplease.music.CustomMusic.refresh();
                    com.mojang.blaze3d.Blaze3D.openPath(com.quietplease.music.CustomMusic.folder());
                })
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.custom_folder.tooltip")))
                .build());
        y += row;
        addRenderableWidget(Button.builder(Lang.tr("settings.history"),
                        b -> minecraft.gui.setScreen(new ListenHistoryScreen(this, ListenHistoryScreen.Tab.RECENT)))
                .bounds(left, y, FULL_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.history.tooltip")))
                .build());
        y += row + (compact ? 4 : 8);

        // Sarki arasi: baslik, secim, kaydiricilar, aciklama
        gapHeaderY = y;
        y += 12;
        addRenderableWidget(CycleButton.<ModOptions.Gap>builder(ModOptions.Gap::displayName, ModOptions.gap)
                .withValues(ModOptions.Gap.values())
                .withTooltip(v -> Tooltip.create(Lang.tr("settings.gap." + v.id + ".tooltip").append("\n\n").append(Lang.tr("settings.gap.hint"))))
                .create(left, y, FULL_W, 20, Lang.tr("settings.gap"), (b, v) -> {
                    ModOptions.gap = v;
                    updateSliders();
                }));
        y += row;
        minSlider = addRenderableWidget(new GapSlider(left, y, "settings.gap.min", ModOptions.gapMinSeconds, s -> {
            ModOptions.gapMinSeconds = s;
            if (s > ModOptions.gapMaxSeconds) maxSlider.setSeconds(s);
        }));
        maxSlider = addRenderableWidget(new GapSlider(right, y, "settings.gap.max", ModOptions.gapMaxSeconds, s -> {
            ModOptions.gapMaxSeconds = s;
            if (s < ModOptions.gapMinSeconds) minSlider.setSeconds(s);
        }));
        updateSliders();
        hintY = y + 24;
    }

    private void initBehavior(int left, int right) {
        int y = contentTop;
        addRenderableWidget(volumeSlider(left, y, "behavior.jukebox", ModOptions.jukeboxVolume, v -> ModOptions.jukeboxVolume = v));
        addRenderableWidget(volumeSlider(right, y, "behavior.combat", ModOptions.combatVolume, v -> ModOptions.combatVolume = v));
        y += row;
        addRenderableWidget(volumeSlider(left, y, "behavior.unfocused", ModOptions.unfocusedVolume, v -> ModOptions.unfocusedVolume = v));
        addRenderableWidget(toggle("behavior.mute_all_unfocused", ModOptions.muteAllUnfocused)
                .create(right, y, BUTTON_W, 20, Lang.tr("behavior.mute_all_unfocused"), (b, v) -> ModOptions.muteAllUnfocused = v));
        y += row;
        IntSlider fade = new IntSlider(left, y, BUTTON_W, 0, ModOptions.FADE_MAX_SECONDS, 1, ModOptions.fadeSeconds,
                v -> labeled("behavior.fade", v <= 0 ? Lang.tr("behavior.off") : Lang.tr("behavior.seconds", v)),
                v -> ModOptions.fadeSeconds = v);
        fade.setTooltip(Tooltip.create(Lang.tr("behavior.fade.tooltip")));
        addRenderableWidget(fade);
        addRenderableWidget(toggle("settings.fade_skip", ModOptions.fadeOnSkip)
                .create(right, y, BUTTON_W, 20, Lang.tr("settings.fade_skip"), (b, v) -> ModOptions.fadeOnSkip = v));
        y += row;
        addRenderableWidget(choice(left, y, "behavior.no_repeat", ModOptions.NO_REPEAT_VALUES, ModOptions.noRepeat,
                v -> v <= 0 ? Lang.tr("behavior.off") : Lang.tr("behavior.last", v), v -> {
                    ModOptions.noRepeat = v;
                    MusicMixer.optionsChanged();
                }));
        addRenderableWidget(choice(right, y, "behavior.favorites", ModOptions.FAVORITE_VALUES, ModOptions.favoriteWeight,
                v -> v <= 1 ? Lang.tr("behavior.off") : Lang.tr("behavior.times", v), v -> ModOptions.favoriteWeight = v));
        y += row;
        addRenderableWidget(toggle("behavior.normalize", ModOptions.normalize)
                .create(left, y, FULL_W, 20, Lang.tr("behavior.normalize"), (b, v) -> {
                    ModOptions.normalize = v;
                    MusicSettings.applyToPlayingSounds();
                }));
        statusY = y + 26;
    }

    private void initDisplay(int left, int right) {
        int y = contentTop;
        addRenderableWidget(toggle("settings.pause_button", ModOptions.pauseMenuButton)
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.pause_button"), (b, v) -> ModOptions.pauseMenuButton = v));
        addRenderableWidget(toggle("settings.options_button", ModOptions.optionsButton)
                .create(right, y, BUTTON_W, 20, Lang.tr("settings.options_button"), (b, v) -> ModOptions.optionsButton = v));
        y += row;
        addRenderableWidget(CycleButton.<ModOptions.MenuCorner>builder(ModOptions.MenuCorner::displayName, ModOptions.menuCorner)
                .withValues(ModOptions.MenuCorner.values())
                .withTooltip(v -> Tooltip.create(Lang.tr("settings.menu_corner.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.menu_corner"), (b, v) -> ModOptions.menuCorner = v));
        addRenderableWidget(toggle("settings.show_ambient", ModOptions.showAmbient)
                .create(right, y, BUTTON_W, 20, Lang.tr("settings.show_ambient"), (b, v) -> ModOptions.showAmbient = v));
        y += row;
        addRenderableWidget(toggle("settings.song_popup", ModOptions.songPopup)
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.song_popup"), (b, v) -> {
                    ModOptions.songPopup = v;
                    if (v) SongPopup.preview();
                }));
        addRenderableWidget(toggle("settings.hud_indicator", ModOptions.hudIndicator)
                .create(right, y, BUTTON_W, 20, Lang.tr("settings.hud_indicator"), (b, v) -> ModOptions.hudIndicator = v));
        y += row;

        // Ozellestirme bolumu: ortada firca simgeli baslik, iki yanda cizgi
        customHeaderY = y + (height < 270 ? 1 : 3);
        y += height < 270 ? 14 : 18;
        addRenderableWidget(toggle("settings.now_playing_text", ModOptions.nowPlayingText)
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.now_playing_text"), (b, v) -> ModOptions.nowPlayingText = v));
        nowPlayingColorButton = addRenderableWidget(Button.builder(Lang.tr("settings.now_playing_color"), b -> toggleColorPicker())
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.now_playing_color.tooltip")))
                .build());
        y += row;
        addRenderableWidget(toggle("settings.now_playing_mod", ModOptions.nowPlayingShowMod)
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.now_playing_mod"), (b, v) -> ModOptions.nowPlayingShowMod = v));
        addRenderableWidget(Button.builder(Lang.tr("settings.popup_settings"), b -> {
                    SongPopup.replayPreview();
                    minecraft.gui.setScreen(new SongPopupSettingsScreen(this));
                })
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.popup_settings.tooltip")))
                .build());
        y += row;
        addRenderableWidget(Button.builder(Lang.tr("settings.hud_settings"), b -> minecraft.gui.setScreen(new HudSettingsScreen(this)))
                .bounds(left, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.hud_settings.tooltip")))
                .build());
        addRenderableWidget(Button.builder(Lang.tr("settings.panel_settings"), b -> minecraft.gui.setScreen(new PanelSettingsScreen(this)))
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.panel_settings.tooltip")))
                .build());

        addWidget(picker.hexBox());
        layoutPicker();
    }

    /** Bolum basligi: ortada firca + yazi, iki yanda ince cizgi. */
    private void sectionHeader(GuiGraphicsExtractor g, Component text, int y) {
        int tw = font.width(text);
        int iconW = 11;
        int total = iconW + 4 + tw;
        int x = width / 2 - total / 2;
        int lineY = y + font.lineHeight / 2;
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + BUTTON_W + 4;
        g.fill(left, lineY, x - 6, lineY + 1, 0x66FFC966);
        g.fill(x + total + 6, lineY, right, lineY + 1, 0x66FFC966);
        brush(g, x, y - 1);
        g.text(font, text, x + iconW + 4, y, 0xFFFFC966, true);
    }

    /** 10x10 piksel boya fircasi: kahverengi sap, gri bilezik, renkli killar. */
    static void brush(GuiGraphicsExtractor g, int x, int y) {
        int[] colors = {0xFF6B4226, 0xFF8B5A2B, 0xFF8B5A2B, 0xFFA0703C, 0xFFB8B8B8, 0xFFE0E0E0, 0xFFFFC966, 0xFFFF8A5B, 0xFFE0507A};
        for (int i = 0; i < 9; i++) {
            int px = x + i;
            int py = y + 9 - i;
            g.fill(px, py, px + 2, py + 1, colors[i]);
            if (i >= 6) g.fill(px, py - 1, px + 2, py, colors[i]); // killar daha kalin
        }
        g.fill(x + 9, y, x + 11, y + 2, 0xFFE0507A); // ucunda boya
    }

    // ---------------------------------------------------------------- yazi rengi (renk carki)

    private void toggleColorPicker() {
        if (picker.isOpen()) {
            picker.close();
            return;
        }
        layoutPicker();
        picker.open(ModOptions.nowPlayingColor, rgb -> ModOptions.nowPlayingColor = rgb);
    }

    private static final int SAMPLE_H = 18;

    /**
     * Renk paneli "Menu yazisi rengi" dugmesinin altinda, aralarinda ornek seridi; altta yer yoksa ikisi de dugmenin
     * ustunde (serit yine dugmeye yakin tarafta).
     */
    private void layoutPicker() {
        if (picker == null || nowPlayingColorButton == null) return;
        Button b = nowPlayingColorButton;
        int right = b.getX() + b.getWidth();
        sampleW = Math.min(width - 4, 4 + sampleButtonWidth() + 4 + font.width(MenuButton.sampleText()) + 4);
        sampleX = Math.clamp(right - sampleW, 2, Math.max(2, width - sampleW - 2));
        int px = Math.clamp(right - ColorPicker.WIDTH, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
        int below = b.getY() + b.getHeight() + 2;
        if (below + SAMPLE_H + ColorPicker.HEIGHT <= height - 2) {
            sampleY = below;
            picker.setPosition(px, below + SAMPLE_H);
        } else {
            sampleY = b.getY() - 2 - SAMPLE_H;
            picker.setPosition(px, Math.max(2, sampleY - ColorPicker.HEIGHT));
        }
    }

    private final List<net.minecraft.client.gui.components.AbstractWidget> hiddenUnderPicker = new ArrayList<>();

    /** Renk paneli ve ornek seridi acikken altlarinda kalan dugmeler gizlenir (yazilari panelin arkasindan gorunmesin). */
    private void hideUnderPicker() {
        for (var w : hiddenUnderPicker) w.setVisible(true);
        hiddenUnderPicker.clear();
        if (picker == null || !picker.isOpen()) return;
        layoutPicker();
        int x0 = Math.min(sampleX, picker.x());
        int x1 = Math.max(sampleX + sampleW, picker.x() + ColorPicker.WIDTH);
        int y0 = Math.min(sampleY, picker.y());
        int y1 = Math.max(sampleY + SAMPLE_H, picker.y() + ColorPicker.HEIGHT);
        for (var child : children()) {
            if (!(child instanceof net.minecraft.client.gui.components.AbstractWidget w) || !w.isVisible()) continue;
            if (w == nowPlayingColorButton || w == picker.hexBox()) continue;
            if (w.getX() < x1 && x0 < w.getX() + w.getWidth() && w.getY() < y1 && y0 < w.getY() + w.getHeight()) {
                w.setVisible(false);
                hiddenUnderPicker.add(w);
            }
        }
    }

    private int sampleButtonWidth() {
        return font.width(Lang.tr("options.button")) + 8;
    }

    private boolean overSample(double mx, double my) {
        return mx >= sampleX && mx < sampleX + sampleW && my >= sampleY && my < sampleY + SAMPLE_H;
    }

    /** Menudeki gibi: kucuk "Quiet Please" dugmesi ve yaninda secilen renkte calan sarki yazisi. */
    private void renderSample(GuiGraphicsExtractor g) {
        g.fill(sampleX, sampleY, sampleX + sampleW, sampleY + SAMPLE_H, 0x40000000);
        int bw = sampleButtonWidth();
        int bx = sampleX + 4;
        int by = sampleY + 2;
        g.fill(bx, by, bx + bw, by + 14, 0xFF000000);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 13, 0xFF6F6F6F);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0xFFA8A8A8);
        g.text(font, Lang.tr("options.button"), bx + 4, by + 3, 0xFFFFFFFF, true);
        g.text(font, MenuButton.sampleText(), bx + bw + 4, by + 3, 0xFF000000 | ModOptions.nowPlayingColor, true);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (picker != null && picker.isOpen()) {
            layoutPicker();
            if (picker.mouseClicked(event.x(), event.y())) return true;
            if (picker.contains(event.x(), event.y())) return super.mouseClicked(event, doubleClick); // hex alani
            if (overSample(event.x(), event.y())) return true;
            boolean onToggle = nowPlayingColorButton != null && nowPlayingColorButton.isMouseOver(event.x(), event.y());
            if (!onToggle) picker.close();
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (picker != null && picker.mouseDragged(event.x(), event.y())) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (picker != null && picker.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && picker != null && picker.isOpen()) {
            picker.close();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Acik/Kapali dugmesi, ipucu metni ceviriden ("...tooltip"). */
    private static CycleButton.Builder<Boolean> toggle(String key, boolean value) {
        return CycleButton.onOffBuilder(value).withTooltip(v -> Tooltip.create(Lang.tr(key + ".tooltip")));
    }

    private static Component volumeName(int v) {
        if (v >= 100) return Lang.tr("behavior.off");
        if (v <= 0) return Lang.tr("behavior.mute");
        return Lang.tr("behavior.lower", v);
    }

    /** CycleButton ile ayni gorunum: "Ad: deger". */
    private static Component labeled(String key, Component value) {
        return CommonComponents.optionNameValue(Lang.tr(key), value);
    }

    /** 0-100 % kisma kaydiricisi: 100 = Kapali (kisma yok), 0 = Sustur. */
    private static IntSlider volumeSlider(int x, int y, String key, int current, IntConsumer onChange) {
        IntSlider slider = new IntSlider(x, y, BUTTON_W, 0, 100, ModOptions.VOLUME_STEP, current,
                v -> labeled(key, volumeName(v)), onChange);
        slider.setTooltip(Tooltip.create(Lang.tr(key + ".tooltip")));
        return slider;
    }

    private static CycleButton<Integer> choice(int x, int y, String key, int[] values, int current,
            IntFunction<Component> name, IntConsumer onChange) {
        List<Integer> list = new ArrayList<>(values.length);
        for (int v : values) list.add(v);
        return CycleButton.<Integer>builder(name::apply, current)
                .withValues(list)
                .withTooltip(v -> Tooltip.create(Lang.tr(key + ".tooltip")))
                .create(x, y, BUTTON_W, 20, Lang.tr(key), (b, v) -> onChange.accept(v));
    }

    private void updateSliders() {
        if (minSlider == null || maxSlider == null) return;
        boolean custom = ModOptions.gap == ModOptions.Gap.CUSTOM;
        minSlider.active = custom;
        maxSlider.active = custom;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        float partialTick = g.partialTicks();
        hideUnderPicker();
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, 12, 0xFFFFC966);
        // Secili sekmenin ne ise yaradigi
        int descY = contentTop - (height < 270 ? 14 : 16);
        g.centeredText(font, Lang.tr("settings.tab." + tab.id + ".description"), width / 2, descY, 0xFFB8AC98);
        int left = width / 2 - BUTTON_W - 4;
        if (gapHeaderY >= 0) {
            g.text(font, Lang.tr("settings.gap.header"), left, gapHeaderY, 0xFFFFC966, false);
        }
        if (hintY >= 0) {
            // Aciklama ya tamamen sigar ya hic gosterilmez (yarim cumle kalmasin); ayni metin Sarki arasi ipucunda da var
            var lines = font.split(Lang.tr("settings.gap.hint").withStyle(ChatFormatting.GRAY), FULL_W);
            if (hintY + lines.size() * font.lineHeight <= height - 32) {
                int y = hintY;
                for (var line : lines) {
                    g.text(font, line, left, y, 0xFF9A8C78, false);
                    y += font.lineHeight;
                }
            }
        }
        // Secili sekmenin altinda altin cizgi
        int tabY = (height < 270 ? 26 : 30) + 20;
        int tabX = width / 2 - (TAB_W * 3 + 8) / 2 + tab.ordinal() * (TAB_W + 4);
        g.fill(tabX + 2, tabY, tabX + TAB_W - 2, tabY + 2, 0xFFFFC966);
        if (statusY >= 0 && ModOptions.normalize && Loudness.pending() > 0 && statusY + font.lineHeight <= height - 30) {
            g.centeredText(font, Lang.tr("behavior.normalize.measuring", Loudness.pending()), width / 2, statusY, 0xFFA0A0A0);
        }
        if (customHeaderY >= 0) sectionHeader(g, Lang.tr("settings.customization"), customHeaderY);
        if (nowPlayingColorButton != null) swatch(g, nowPlayingColorButton, ModOptions.nowPlayingColor);
        SongPopup.render(g);
        if (picker != null && picker.isOpen()) {
            layoutPicker();
            picker.render(g);
            renderSample(g);
        }
    }

    /** Renk dugmesinin sag ucunda secili rengi gosteren kucuk kare. */
    static void swatch(GuiGraphicsExtractor g, Button b, int rgb) {
        int s = b.getHeight() - 8;
        int x = b.getX() + b.getWidth() - s - 4;
        int y = b.getY() + 4;
        g.fill(x - 1, y - 1, x + s + 1, y + s + 1, 0xFF000000);
        g.fill(x, y, x + s, y + s, 0xFF000000 | rgb);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        if (picker != null) picker.dispose();
        MusicSettings.save();
    }

    /** 0-1200 sn, 5 sn adimli kaydirici. */
    private static class GapSlider extends AbstractSliderButton {
        private final String key;
        private final IntConsumer onChange;

        GapSlider(int x, int y, String key, int seconds, IntConsumer onChange) {
            super(x, y, BUTTON_W, 20, Component.empty(), seconds / (double) ModOptions.GAP_SLIDER_MAX_SECONDS);
            this.key = key;
            this.onChange = onChange;
            updateMessage();
        }

        int seconds() {
            int s = (int) Math.round(value * ModOptions.GAP_SLIDER_MAX_SECONDS / 5.0) * 5;
            return Math.clamp(s, 0, ModOptions.GAP_SLIDER_MAX_SECONDS);
        }

        void setSeconds(int seconds) {
            value = seconds / (double) ModOptions.GAP_SLIDER_MAX_SECONDS;
            applyValue();
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Lang.tr(key, formatSeconds(seconds())));
        }

        @Override
        protected void applyValue() {
            onChange.accept(seconds());
        }
    }

    /** 75 -> "1:15", 30 -> "30 s". */
    static String formatSeconds(int seconds) {
        if (seconds < 60) return seconds + " s";
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }
}
