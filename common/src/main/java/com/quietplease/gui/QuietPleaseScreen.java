package com.quietplease.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.quietplease.Lang;
import com.quietplease.music.TrackIcons;
import com.quietplease.mixin.MusicManagerAccessor;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicControl;
import com.quietplease.music.MusicLibrary;
import com.quietplease.music.MusicPreview;
import com.quietplease.music.MusicSettings;
import com.quietplease.music.MusicTrack;
import com.quietplease.music.NowPlaying;
import com.quietplease.music.Playlist;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Quiet Please paneli: tum muzikler modlara gore gruplanmis halde, her parca icin
 * dinleme (onizleme), ses kaydiricisi ve acik/kapali dugmesi.
 */
public class QuietPleaseScreen extends Screen {

    // ------------------------------------------------------------------ gorunum ayarlari

    /** Tema renkleri: PanelTheme.apply() ekran acilirken secili temadan doldurur (varsayilan amber). */
    static int ACCENT = 0xFFE89A3C;
    static int ACCENT_SOFT = 0x80E89A3C;
    static int ACCENT_GLOW = 0x30E89A3C;
    static int ACCENT_CLEAR = 0x00E89A3C;
    static int PANEL_BG = 0xB0100C08;
    static int HEADER_BG = 0x803A2210;
    static final int ROW_ALT = 0x10FFFFFF;
    static int ROW_HOVER = 0x24FFD9A0;
    static int GOLD = 0xFFFFC966;
    static int TEXT = 0xFFF2E6C9;
    static int MUTED = 0xFF9A8C78;
    static int DISABLED = 0xFF6A6058;
    static int ICON_DIM = 0xA0100C08;

    static final int PLAYING = 0xFF7EE08A;      // oyunda su an calan parca (yesil)
    static final int PLAYING_BG = 0x2470D080;

    /** Satir yuksekligi ve satirdaki dugmelerin yuksekligi; kompakt satirda 20 / 16. */
    static int rowHeight() {
        return PanelTheme.compact() ? 20 : 24;
    }

    static int rowButton() {
        return PanelTheme.compact() ? 16 : 20;
    }

    private static final int NOW_PLAYING_Y = 56;
    private static final int NOW_PLAYING_H = 26;
    /** Su an calan cubugunda ust satir (ad) yuksekligi; alt satir ilerleme cubugu. */
    private static final int NOW_PLAYING_LINE = 14;
    private static final int TOP = 88;
    private static final int BOTTOM_MARGIN = 36;
    private static final int MAX_ROW_WIDTH = 420;
    /** Mod filtresindeki "★ Calma listesi" secenegi (bir mod kimligi olamaz). */
    private static final String PLAYLIST_FILTER = "#playlist";

    @Nullable
    private final Screen parent;

    private Map<String, List<MusicTrack>> library = Map.of();
    private List<MusicTrack> allTracks = List.of();
    private Map<ResourceLocation, MusicTrack> tracksById = Map.of();
    /** Oyunda su an calan parcalar (her tick'te guncellenir). */
    private List<MusicTrack> nowPlaying = List.of();
    private int nowPlayingIndex = 0;
    private TrackList list;
    @Nullable
    private CycleButton<String> modButton;
    private List<String> modValues = List.of();
    @Nullable
    private Btn skip;

    /** Arama icin her parcanin kucuk harfli metni (kimlik, ad, mod adi); panel acilinca bir kez. */
    private Map<MusicTrack, String> searchText = Map.of();
    /**
     * Satirlar bir kez kurulur, aramada yeniden kullanilir: her tusta yuzlerce dugme, kaydirici ve ikon
     * yeniden yaratilmasin. Favoriler grubundaki satir ayri tutulur (ayni parca iki yerde gorunebilir).
     */
    private final Map<ResourceLocation, TrackEntry> entries = new java.util.HashMap<>();
    private final Map<ResourceLocation, TrackEntry> favoriteEntries = new java.util.HashMap<>();
    /** Arama kutusuna son yazilan an; buyuk listelerde liste yazmayi birakinca kurulur. */
    private long searchChangedAt = -1;
    /** Bu kadar parcadan fazlasinda arama kisa bir beklemeyle uygulanir. */
    private static final int SEARCH_DEBOUNCE_TRACKS = 300;
    private static final long SEARCH_DEBOUNCE_MS = 120;
    /** Baslik ozeti: her karede degil, birkac tick'te bir hesaplanir. */
    private long offCount;
    private long adjustedCount;
    private int summaryTicks;

    // Filtreler (ekran yeniden boyutlaninca korunsun diye alanlarda tutuluyor)
    private String query = "";
    private String modFilter = ""; // "" = tum modlar
    private boolean showOther = ModOptions.showAmbient;

    public QuietPleaseScreen(@Nullable Screen parent) {
        super(com.quietplease.Txt.literal("Quiet Please"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ kurulum

    @Override
    protected void init() {
        PanelTheme.apply();
        library = MusicLibrary.scan();
        allTracks = library.values().stream().flatMap(List::stream).toList();
        tracksById = allTracks.stream().collect(Collectors.toMap(MusicTrack::id, t -> t, (a, b) -> a));
        nowPlaying = NowPlaying.find(tracksById);
        Map<MusicTrack, String> haystack = new java.util.IdentityHashMap<>();
        for (MusicTrack t : allTracks) {
            haystack.put(t, (t.id() + "\n" + t.title() + "\n" + MusicLibrary.modName(t.namespace())).toLowerCase(Locale.ROOT));
        }
        searchText = haystack;
        entries.clear();
        favoriteEntries.clear();
        updateSummary();

        // Ust satir: arama | mod filtresi | ortam sesleri
        int rowW = Math.min(width - 20, MAX_ROW_WIDTH);
        int x = (width - rowW) / 2;
        int modW = 150;
        int otherW = 96;
        int searchW = rowW - modW - otherW - 8;
        int y = 32;

        // Baslikta: solda Ayarlar (ortadaki logoya carpmasin diye satirin kenarlarinda)
        Component settingsLabel = Lang.tr("settings.button");
        addRenderableWidget(Btn.builder(settingsLabel, b -> minecraft.setScreen(new QuietPleaseSettingsScreen(this)))
                .bounds(x, 6, Math.max(60, font.width(settingsLabel) + 12), 20)
                .tooltip(Tooltip.create(Lang.tr("settings.button.tooltip")))
                .build());
        // ... sagda Calma listesi
        Component playlistLabel = Lang.tr("playlist.button");
        int playlistW = Math.max(60, font.width(playlistLabel) + 12);
        addRenderableWidget(Btn.builder(playlistLabel, b -> minecraft.setScreen(new QuietPlaylistScreen(this)))
                .bounds(x + rowW - playlistW, 6, playlistW, 20)
                .tooltip(Tooltip.create(Lang.tr("playlist.open.tooltip")))
                .build());

        HintBox search = new HintBox(font, x + 1, y + 1, searchW - 2, 18, Lang.tr("screen.search"));
        search.setHint(Lang.tr("screen.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            if (allTracks.size() > SEARCH_DEBOUNCE_TRACKS) searchChangedAt = System.currentTimeMillis();
            else rebuildList();
        });
        addRenderableWidget(search);

        List<String> mods = new ArrayList<>();
        mods.add("");
        mods.add(PLAYLIST_FILTER);
        mods.addAll(library.keySet());
        if (!mods.contains(modFilter)) modFilter = "";
        modValues = mods;
        modButton = addRenderableWidget(CycleButton.<String>builder(m -> m.isEmpty() ? Lang.tr("screen.mod.all")
                        : m.equals(PLAYLIST_FILTER) ? Lang.tr("screen.mod.playlist").withStyle(s -> s.withColor(GOLD & 0xFFFFFF))
                        : com.quietplease.Txt.literal(MusicLibrary.modName(m)))
                .withValues(mods)
                .withInitialValue(modFilter)
                .withTooltip(v -> Tooltip.lines(Lang.tr("screen.mod.tooltip")))
                .create(x + searchW + 4, y, modW, 20, Lang.tr("screen.mod"), (b, value) -> {
                    modFilter = value;
                    rebuildList();
                }));

        addRenderableWidget(CycleButton.booleanBuilder(
                        Lang.tr("screen.ambient.show").withStyle(ChatFormatting.GREEN),
                        Lang.tr("screen.ambient.hide").withStyle(ChatFormatting.GRAY))
                .withInitialValue(showOther)
                .withTooltip(v -> Tooltip.lines(Lang.tr("screen.ambient.tooltip")))
                .create(x + searchW + 4 + modW + 4, y, otherW, 20, Lang.tr("screen.ambient"), (b, value) -> {
                    showOther = value;
                    rebuildList();
                }));

        // Liste
        list = new TrackList(minecraft, width, height - TOP - BOTTOM_MARGIN, TOP);
        addRenderableWidget(list);
        rebuildList();

        // "Su an calan" cubugunun sagi: Atla
        Component skipLabel = Lang.tr("screen.skip");
        int skipW = Math.max(46, font.width(skipLabel) + 10);
        skip = addRenderableWidget(Btn.builder(skipLabel, b -> MusicControl.skip())
                .bounds(barRight() - skipW, NOW_PLAYING_Y, skipW, NOW_PLAYING_LINE)
                .tooltip(Tooltip.create(Lang.tr("screen.skip.tooltip")))
                .build());

        // Alt satir
        int by = height - 28;
        addRenderableWidget(Btn.builder(Lang.tr("screen.reset_all"), b -> {
                    MusicPreview.stop();
                    MusicSettings.resetAll();
                    MusicSettings.applyToPlayingSounds();
                    init(minecraft, width, height);
                }).bounds(width / 2 - 154, by, 150, 20)
                .tooltip(Tooltip.create(Lang.tr("screen.reset_all.tooltip")))
                .build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 + 4, by, 150, 20).build());
    }

    private void rebuildList() {
        if (list == null) return;
        searchChangedAt = -1;
        String q = query.trim().toLowerCase(Locale.ROOT);
        list.clear();
        boolean favoritesOnly = modFilter.equals(PLAYLIST_FILTER);
        // En ustte Favoriler: yalnizca en az bir favori varsa
        if (modFilter.isEmpty() || favoritesOnly) {
            List<MusicTrack> favorites = Playlist.favorites().stream()
                    .map(tracksById::get)
                    .filter(t -> t != null && matches(t, q))
                    .filter(t -> showOther || favoritesOnly || t.kind() != MusicTrack.Kind.OTHER)
                    .collect(Collectors.toList());
            if (!favorites.isEmpty()) {
                list.add(new HeaderEntry(Lang.tr("screen.favorites").getString(), favorites, true, null));
                for (int i = 0; i < favorites.size(); i++) list.add(entry(favoriteEntries, favorites.get(i), i % 2 == 1));
            }
        }
        if (favoritesOnly) {
            list.setScrollAmount(0);
            return;
        }
        library.forEach((mod, tracks) -> {
            if (!modFilter.isEmpty() && !modFilter.equals(mod)) return;
            List<MusicTrack> visible = tracks.stream()
                    .filter(t -> showOther || t.kind() != MusicTrack.Kind.OTHER)
                    .filter(t -> matches(t, q))
                    .collect(Collectors.toList());
            if (visible.isEmpty()) return;
            list.add(new HeaderEntry(MusicLibrary.modName(mod), visible, false, mod));
            for (int i = 0; i < visible.size(); i++) list.add(entry(entries, visible.get(i), i % 2 == 1));
        });
        list.setScrollAmount(0);
    }

    private TrackEntry entry(Map<ResourceLocation, TrackEntry> cache, MusicTrack track, boolean alternate) {
        TrackEntry e = cache.computeIfAbsent(track.id(), id -> new TrackEntry(track));
        e.alternate = alternate;
        return e;
    }

    private boolean matches(MusicTrack t, String q) {
        if (q.isEmpty()) return true;
        String text = searchText.get(t);
        return text != null && text.contains(q);
    }

    /** Baslik ozetindeki kapali ve ayarlanmis parca sayilari. */
    private void updateSummary() {
        long off = 0;
        long adjusted = 0;
        for (MusicTrack t : allTracks) {
            if (MusicSettings.isDisabled(t.id())) off++;
            else if (MusicSettings.get(t.id()).volume() != MusicSettings.DEFAULT_VOLUME) adjusted++;
        }
        offCount = off;
        adjustedCount = adjusted;
    }

    // ------------------------------------------------------------------ cizim ve yasam dongusu

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        super.render(pose, mouseX, mouseY, partialTick);
        renderHeader(g);
        renderNowPlaying(g, mouseX, mouseY);
        if (list.children().isEmpty()) {
            g.drawCenteredString(font, Lang.tr("screen.no_results"), width / 2, TOP + 24, MUTED);
        }
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    /** Logo + baslik + ozet satiri. */
    private void renderHeader(GuiGraphics g) {
        Component title = com.quietplease.Txt.literal("Quiet Please").withStyle(ChatFormatting.BOLD);
        long off = offCount;
        long custom = adjustedCount;
        MutableComponent summary = Lang.count("sources", library.size()).append(" · ").append(Lang.count("tracks", allTracks.size()));
        if (off > 0) summary.append(" · ").append(Lang.tr("count.off", off));
        if (custom > 0) summary.append(" · ").append(Lang.tr("count.adjusted", custom));

        int logo = 22;
        int textW = Math.max(font.width(title), font.width(summary));
        int x = (width - (logo + 6 + textW)) / 2;
        int y = 5;

        drawLogo(g, x, y, logo);
        g.drawString(font, title, x + logo + 6, y + 2, GOLD);
        g.drawString(font, summary, x + logo + 6, y + 13, MUTED);
    }

    // ------------------------------------------------------------------ "su an calan" cubugu

    private int barLeft() {
        return list.getRowLeft() - 6;
    }

    private int barRight() {
        return list.getScrollbarPosition() + 10;
    }

    /** Cubugun sag kenari: Atla dugmesinin hemen solu. */
    private int barTextRight() {
        return skip != null ? skip.getX() - 2 : barRight();
    }

    private boolean overNowPlaying(double mouseX, double mouseY) {
        return mouseX >= barLeft() && mouseX < barTextRight()
                && mouseY >= NOW_PLAYING_Y && mouseY < NOW_PLAYING_Y + NOW_PLAYING_LINE;
    }

    /** Listenin ustunde: oyunda su an hangi parca caliyor (oyuncu muzigin adini bilmese de bulabilsin diye). */
    private void renderNowPlaying(GuiGraphics g, int mouseX, int mouseY) {
        int left = barLeft();
        int right = barTextRight();
        // Atla sadece oyunun arka plan muzigi calarken (ya da sirada beklerken) ise yarar
        skip.active = ((MusicManagerAccessor) minecraft.getMusicManager()).quietplease$getCurrentMusic() != null;
        int top = NOW_PLAYING_Y;
        boolean hover = !nowPlaying.isEmpty() && overNowPlaying(mouseX, mouseY);
        g.fill(left, top, barRight(), top + NOW_PLAYING_H, PLAYING_BG);
        if (hover) g.fill(left, top, right, top + NOW_PLAYING_LINE, 0x3070D080);
        g.fill(left, top, left + 2, top + NOW_PLAYING_H, nowPlaying.isEmpty() ? MUTED : PLAYING);
        int textY = top + (NOW_PLAYING_LINE - 8) / 2 + 1;

        if (nowPlaying.isEmpty()) {
            seekSound = null;
            g.drawString(font, Lang.tr("screen.now_playing.none"), left + 8, top + (NOW_PLAYING_H - 8) / 2, MUTED);
            return;
        }
        MusicTrack shown = nowPlaying.get(Math.floorMod(nowPlayingIndex, nowPlaying.size()));
        drawEqualizer(g, left + 7, top + NOW_PLAYING_H - 5, PLAYING);
        renderSeekBar(g, shown, mouseX, mouseY);
        MutableComponent line = Lang.tr("screen.now_playing").append(" ")
                .append(com.quietplease.Txt.literal(shown.title()).withStyle(s -> s.withColor(PLAYING & 0xFFFFFF)))
                .append(com.quietplease.Txt.literal("  " + MusicLibrary.modName(shown.namespace())).withStyle(ChatFormatting.GRAY));
        if (nowPlaying.size() > 1) line.append(com.quietplease.Txt.literal("  ")).append(Lang.tr("screen.now_playing.more", nowPlaying.size() - 1).withStyle(ChatFormatting.DARK_GRAY));
        // Uzun adlar cubugun (ve Atla dugmesinin) ustune tasmasin
        int maxW = right - 4 - (left + 20);
        if (font.width(line) > maxW) {
            g.drawString(font, font.plainSubstrByWidth(line.getString(), maxW - font.width("…")) + "…", left + 20, textY, PLAYING);
        } else {
            g.drawString(font, line, left + 20, textY, TEXT);
        }
        if (hover) Tooltip.next(Lang.tr("screen.now_playing.tooltip"));
    }

    // ---------------------------------------------------------------- ilerleme cubugu

    /** Ilerleme cubugunun sardigi ses; arka plan muzigi degilse (plak, ortam sesi) null. */
    @Nullable
    private net.minecraft.client.resources.sounds.SoundInstance seekSound;
    private boolean seekDragging;
    private double seekDragFraction;

    /** Cubugun cizgisi: x0, x1, y (orta). */
    private int[] seekLine() {
        int top = NOW_PLAYING_Y + NOW_PLAYING_LINE;
        int timeW = font.width("00:00");
        int x0 = barLeft() + 20 + timeW + 6;
        int x1 = barRight() - 6 - timeW - 6;
        return new int[] {x0, x1, top + (NOW_PLAYING_H - NOW_PLAYING_LINE) / 2};
    }

    private boolean overSeekBar(double mx, double my) {
        int[] l = seekLine();
        return seekSound != null && mx >= l[0] - 3 && mx <= l[1] + 3 && my >= NOW_PLAYING_Y + NOW_PLAYING_LINE - 1
                && my < NOW_PLAYING_Y + NOW_PLAYING_H;
    }

    private double fractionAt(double mx) {
        int[] l = seekLine();
        return net.minecraft.util.Mth.clamp((mx - l[0]) / Math.max(1, l[1] - l[0]), 0.0, 1.0);
    }

    /** Alt satir: gecen sure, cubuk, toplam sure. Cubuga tiklayip surukleyince sarkida o yere gidilir. */
    private void renderSeekBar(GuiGraphics g, MusicTrack shown, int mouseX, int mouseY) {
        net.minecraft.client.resources.sounds.SoundInstance sound = com.quietplease.music.MusicSeek.instanceOf(shown);
        if (sound != seekSound) seekDragging = false;
        seekSound = sound;
        int[] l = seekLine();
        int y = l[2];
        int pos = sound == null ? -1 : com.quietplease.music.MusicSeek.positionSeconds(sound);
        int len = sound == null ? -1 : com.quietplease.music.MusicSeek.lengthSeconds(sound);
        boolean canSeek = len > 0;
        if (!canSeek) seekDragging = false;
        double fraction = seekDragging ? seekDragFraction : len > 0 && pos >= 0 ? Math.min(1.0, pos / (double) len) : 0;
        int shownPos = seekDragging ? (int) Math.round(seekDragFraction * len) : pos;

        int timeY = y - 4;
        String elapsed = shownPos >= 0 ? formatTime(shownPos) : "--:--";
        String total = len > 0 ? formatTime(len) : "--:--";
        g.drawString(font, elapsed, l[0] - 6 - font.width(elapsed), timeY, seekDragging ? PLAYING : MUTED);
        g.drawString(font, total, l[1] + 6, timeY, MUTED);

        boolean hover = canSeek && (seekDragging || overSeekBar(mouseX, mouseY));
        int h = hover ? 2 : 1;
        g.fill(l[0], y - h, l[1], y + h, 0x40FFFFFF);
        int fill = l[0] + (int) Math.round((l[1] - l[0]) * fraction);
        g.fill(l[0], y - h, fill, y + h, PLAYING);
        if (hover) {
            g.fill(fill - 2, y - 4, fill + 2, y + 4, 0xFFFFFFFF);
            if (!seekDragging) {
                int at = (int) Math.round(fractionAt(mouseX) * len);
                Tooltip.next(com.quietplease.Txt.literal(formatTime(at)));
            }
        }
    }

    /** 75 -> "1:15" */
    private static String formatTime(int seconds) {
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (seekDragging) {
            seekDragFraction = fractionAt(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (seekDragging) {
            seekDragging = false;
            var sound = seekSound;
            int len = sound == null ? -1 : com.quietplease.music.MusicSeek.lengthSeconds(sound);
            if (sound != null && len > 0) com.quietplease.music.MusicSeek.seek(sound, (int) Math.round(fractionAt(mouseX) * len));
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Mod filtresi: sol tik bir sonraki moda gecer (Minecraft'in kendi davranisi), sag tik bir oncekine doner.
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT && modButton != null && modButton.isMouseOver(mouseX, mouseY) && !modValues.isEmpty()) {
            int i = modValues.indexOf(modButton.getValue());
            String previous = modValues.get(Math.floorMod(i - 1, modValues.size()));
            modButton.setValue(previous); // setValue geri cagrimi tetiklemez, filtreyi kendimiz uyguluyoruz
            modFilter = previous;
            rebuildList();
            modButton.playDownSound(minecraft.getSoundManager());
            return true;
        }
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && overSeekBar(mouseX, mouseY)
                && com.quietplease.music.MusicSeek.lengthSeconds(seekSound) > 0) {
            seekDragging = true;
            seekDragFraction = fractionAt(mouseX);
            return true;
        }
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && !nowPlaying.isEmpty() && overNowPlaying(mouseX, mouseY)) {
            // Tiklaninca calan parcayi listede goster; birden fazla parca caliyorsa her tiklamada siradakine gec.
            MusicTrack shown = nowPlaying.get(Math.floorMod(nowPlayingIndex, nowPlaying.size()));
            nowPlayingIndex++;
            query = shown.shortName();
            modFilter = "";
            if (shown.kind() == MusicTrack.Kind.OTHER) showOther = true;
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
            init(minecraft, width, height);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        MusicPreview.isActive(); // biten onizlemeyi temizler, boylece arka plan muzigi geri gelebilir
        nowPlaying = NowPlaying.find(tracksById);
        if (searchChangedAt >= 0 && System.currentTimeMillis() - searchChangedAt >= SEARCH_DEBOUNCE_MS) rebuildList();
        if (++summaryTicks % 5 == 0) updateSummary();
    }

    /**
     * Panel acikken tek oyunculu oyun duraklar. Onizleme yine de calar: Minecraft duraklarken sadece o an
     * calan sesleri bekletir, yeni baslatilan sesler calar (bkz. MusicPreview).
     */
    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        MusicPreview.stop();
        MusicSettings.save();
    }

    // ------------------------------------------------------------------ liste

    private class TrackList extends ContainerObjectSelectionList<Row> {
        /** 1.19.2 listeleri kendi alanina kirpmaz; tasan satirlar alttaki dugmelerin ustune cizilmesin. */
        @Override
        protected void renderList(PoseStack pose, int x, int y, int mouseX, int mouseY, float partialTick) {
            GuiGraphics.enableScissor(x0, y0, x1, y1);
            super.renderList(pose, x, y, mouseX, mouseY, partialTick);
            GuiGraphics.disableScissor();
        }

        TrackList(Minecraft mc, int width, int height, int y) {
            super(mc, width, y + height, y, y + height, rowHeight());
            setRenderBackground(false);
            setRenderTopAndBottom(false);
        }

        void clear() {
            clearEntries();
        }

        void add(Row row) {
            addEntry(row);
        }

        @Override
        public int getRowWidth() {
            return Math.min(width - 40, MAX_ROW_WIDTH);
        }

        @Override
        protected int getScrollbarPosition() {
            return getRowLeft() + getRowWidth() + 8;
        }

        /** Oyunun dokulu liste zemini yerine koyu, turuncu cerceveli bir panel. */
        @Override
        protected void renderBackground(PoseStack pose) {
            GuiGraphics g = new GuiGraphics(pose);
            int left = getRowLeft() - 6;
            int right = getScrollbarPosition() + 6 + 4;
            int top = y0 - 2;
            int bottom = y1 + 2;
            g.fill(left, top, right, bottom, PANEL_BG);
            g.renderOutline(left - 1, top - 1, right - left + 2, bottom - top + 2, ACCENT_SOFT);
            // ust kenarda hafif bir isilti
            g.fillGradient(left, top, right, top + 6, ACCENT_GLOW, ACCENT_CLEAR);
        }
    }

    private static final ItemStack LOGO_ITEM = new ItemStack(Items.JUKEBOX);

    /**
     * Baslik logosu: ince turuncu cerceveli koyu kare icinde oyunun kendi Jukebox esyasi.
     * (Ayri bir resim dosyasi yok; boylece panelde sadece Minecraft'in kendi cizimleri gorunur.)
     */
    static void drawLogo(GuiGraphics g, int x, int y, int size) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, ACCENT_SOFT);
        g.fill(x, y, x + size, y + size, HEADER_BG);
        int inner = size - 4;
        g.pose().pushPose();
        g.pose().translate(x + 2, y + 2, 0);
        g.pose().scale(inner / 16.0F, inner / 16.0F, 1.0F);
        ItemArt.draw(g, Items.JUKEBOX, 0, 0);
        g.pose().popPose();
    }

    /** Calan parcanin yaninda ziplayan uc kucuk cubuk. */
    static void drawEqualizer(GuiGraphics g, int x, int baseY, int color) {
        double t = System.currentTimeMillis() / 140.0;
        for (int i = 0; i < 3; i++) {
            int h = 2 + (int) Math.round((Math.sin(t + i * 1.9) * 0.5 + 0.5) * 7);
            g.fill(x + i * 3, baseY - h, x + i * 3 + 2, baseY, color);
        }
    }

    /** Yazisi kadar genis, kucuk bir dugme (cevirilerde metin uzunlugu degisebilir). */
    private Btn smallButton(Component message, Runnable action) {
        return Btn.builder(message, b -> action.run()).size(Math.max(60, font.width(message) + 12), rowButton() - 2).build();
    }

    private abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {}

    /** Mod basligi: jukebox ikonu, ad, parca sayisi, hepsini ac/kapat. */
    private class HeaderEntry extends Row {
        private static final ItemStack ICON = new ItemStack(Items.JUKEBOX);
        private static final ItemStack STAR_ICON = new ItemStack(Items.NETHER_STAR);

        private final String modName;
        private final List<MusicTrack> tracks;
        private final boolean favorites;
        private final Btn allOn;
        private final Btn allOff;
        @Nullable
        private final ModVolumeSlider modVolume;

        HeaderEntry(String modName, List<MusicTrack> tracks, boolean favorites, @Nullable String namespace) {
            this.modName = modName;
            this.tracks = tracks;
            this.favorites = favorites;
            this.allOn = smallButton(Lang.tr("screen.enable_all"), () -> setAll(true));
            this.allOff = smallButton(Lang.tr("screen.disable_all"), () -> setAll(false));
            this.modVolume = namespace == null ? null : new ModVolumeSlider(namespace);
        }

        private void setAll(boolean enabled) {
            tracks.forEach(t -> MusicSettings.setEnabled(t.id(), enabled));
            MusicSettings.applyToPlayingSounds();
        }

        @Override
        public void render(PoseStack pose, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            GuiGraphics g = new GuiGraphics(pose);
            // zemin + soldaki vurgu cizgisi
            g.fill(left - 3, top - 1, left + width + 3, top + height + 1, HEADER_BG);
            g.fill(left - 3, top - 1, left - 1, top + height + 1, ACCENT);
            g.fillGradient(left - 1, top + height, left + width + 3, top + height + 1, ACCENT_SOFT, ACCENT_SOFT);

            int midY = top + (height - 8) / 2;
            ItemArt.draw(g, favorites ? Items.NETHER_STAR : Items.JUKEBOX, left + 2, top + (height - 16) / 2);

            allOff.setPosition(left + width - allOff.getWidth(), top + (height - allOff.getHeight()) / 2);
            allOn.setPosition(allOff.getX() - 4 - allOn.getWidth(), allOff.getY());
            int textEnd = allOn.getX() - 6;
            if (modVolume != null) {
                modVolume.setPosition(allOn.getX() - 4 - ModVolumeSlider.WIDTH, allOff.getY());
                textEnd = modVolume.getX() - 6;
            }

            long off = tracks.stream().filter(t -> MusicSettings.isDisabled(t.id())).count();
            int nameX = left + 22;
            String plain = favorites ? "★ " + modName : modName;
            Component name = com.quietplease.Txt.literal(plain).withStyle(ChatFormatting.BOLD);
            int nameMax = textEnd - nameX;
            if (font.width(name) > nameMax) {
                String cut = font.plainSubstrByWidth(plain, Math.max(0, nameMax - font.width("…") - 4)) + "…";
                name = com.quietplease.Txt.literal(cut).withStyle(ChatFormatting.BOLD);
            }
            g.drawString(font, name, nameX, midY, GOLD);
            MutableComponent info = Lang.count("tracks", tracks.size());
            if (off > 0) info.append(" · ").append(Lang.tr("count.off", off));
            int infoX = nameX + font.width(name) + 6;
            if (infoX + font.width(info) <= textEnd) g.drawString(font, info, infoX, midY, off > 0 ? 0xFFE07060 : MUTED);

            allOn.active = off > 0;
            allOff.active = off < tracks.size();
            if (modVolume != null) {
                modVolume.render(g.pose(), mouseX, mouseY, partialTick);
                if (modVolume.isMouseOver(mouseX, mouseY)) Tooltip.next(Lang.tr("screen.mod_volume.tooltip"));
            }
            allOn.render(g.pose(), mouseX, mouseY, partialTick);
            allOff.render(g.pose(), mouseX, mouseY, partialTick);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return modVolume == null ? List.of(allOn, allOff) : List.of(modVolume, allOn, allOff);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return modVolume == null ? List.of(allOn, allOff) : List.of(modVolume, allOn, allOff);
        }
    }

    /**
     * Tek parca: [★ favori] [▶ simdi cal] [+ siraya al] [ikon] ad ~~~ .......... [ses kaydiricisi] [Acik/Kapali].
     * Ada ya da ikona tiklamak onizlemeyi baslatir/durdurur.
     */
    private class TrackEntry extends Row {
        private static final int TOGGLE_W = 50;
        private static final int SLIDER_W = 96;

        private final MusicTrack track;
        private boolean alternate;
        @Nullable
        private Icons.Icon icon;
        @Nullable
        private String iconSpec;
        private boolean customIcon;
        private int iconLeft;
        private int iconTop;
        private final Btn star;
        private final Btn playNow;
        private final Btn queue;
        private final VolumeSlider slider;
        private final Btn toggle;
        /** Son cizimdeki tiklanabilir ad/ikon alani (onizleme). */
        private int previewLeft;
        private int previewRight;

        TrackEntry(MusicTrack track) {
            this.track = track;
            refreshIcon();
            this.playNow = Btn.builder(com.quietplease.Txt.literal("▶"), b -> {
                MusicPreview.stop();
                MusicControl.playFromHistory(track.id(), false);
            }).size(20, rowButton()).tooltip(Tooltip.create(Lang.tr("screen.play_now.tooltip"))).build();
            this.queue = Btn.builder(com.quietplease.Txt.literal("+"), b -> {
                if (Playlist.isActive() && Playlist.queuePosition(track.id()) > 0) Playlist.remove(track.id());
                else Playlist.enqueue(track.id());
                MusicSettings.save();
            }).size(20, rowButton()).build();
            boolean song = track.kind() != MusicTrack.Kind.NOTE;
            this.playNow.active = song;
            this.queue.active = song;
            this.star = Btn.builder(com.quietplease.Txt.empty(), b -> {
                Playlist.toggleFavorite(track.id());
                MusicSettings.save();
                // Favoriler grubu en ustte: yildizlanan parca oraya gelsin, yildizi kaldirilan oradan kalksin
                double scroll = QuietPleaseScreen.this.list.getScrollAmount();
                rebuildList();
                QuietPleaseScreen.this.list.setScrollAmount(scroll);
            }).size(20, rowButton()).build();
            this.slider = new VolumeSlider(track);
            this.toggle = Btn.builder(com.quietplease.Txt.empty(), b -> {
                MusicSettings.setEnabled(track.id(), MusicSettings.isDisabled(track.id()));
                MusicSettings.applyToPlayingSounds();
            }).size(TOGGLE_W, rowButton()).build();
        }

        @Override
        public void render(PoseStack pose, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            GuiGraphics g = new GuiGraphics(pose);
            boolean enabled = !MusicSettings.isDisabled(track.id());
            boolean playing = MusicPreview.isPlaying(track.id());       // panelde onizleniyor
            boolean inGame = !playing && nowPlaying.contains(track);    // oyunda su an caliyor

            // satir zemini
            if (playing) {
                g.fill(left - 3, top - 1, left + width + 3, top + height + 1, ACCENT_GLOW);
                g.fill(left - 3, top - 1, left - 1, top + height + 1, ACCENT);
            } else if (inGame) {
                g.fill(left - 3, top - 1, left + width + 3, top + height + 1, PLAYING_BG);
                g.fill(left - 3, top - 1, left - 1, top + height + 1, PLAYING);
            } else if (hovering) {
                g.fill(left - 3, top - 1, left + width + 3, top + height + 1, ROW_HOVER);
            } else if (alternate) {
                g.fill(left - 3, top - 1, left + width + 3, top + height + 1, ROW_ALT);
            }

            // dugmeler
            int by = top + (height - rowButton()) / 2;
            boolean starred = Playlist.isFavorite(track.id());
            star.setPosition(left, by);
            star.setMessage(starred
                    ? com.quietplease.Txt.literal("★").withStyle(s -> s.withColor(GOLD & 0xFFFFFF))
                    : com.quietplease.Txt.literal("☆").withStyle(ChatFormatting.GRAY));
            star.setTooltip(Tooltip.create(Lang.tr(starred ? "screen.star.remove" : "screen.star.add")));
            playNow.setPosition(left + 22, by);
            queue.setPosition(left + 44, by);
            int position = queue.active && Playlist.isActive() ? Playlist.queuePosition(track.id()) : 0;
            boolean current = Playlist.isActive() && track.id().equals(Playlist.currentTrack());
            if (position > 0) {
                queue.setMessage(com.quietplease.Txt.literal(position > 9 ? "9+" : String.valueOf(position))
                        .withStyle(s -> s.withColor(PLAYING & 0xFFFFFF)));
                queue.setTooltip(Tooltip.create(Lang.tr("screen.queued.tooltip", position)));
            } else {
                queue.setMessage(com.quietplease.Txt.literal("+"));
                queue.setTooltip(Tooltip.create(Lang.tr(current ? "screen.queue.playing" : "screen.queue.tooltip")));
            }
            toggle.setPosition(left + width - TOGGLE_W, by);
            toggle.setMessage(enabled
                    ? Lang.tr("screen.on").withStyle(ChatFormatting.GREEN)
                    : Lang.tr("screen.off").withStyle(ChatFormatting.RED));
            slider.setPosition(toggle.getX() - 4 - SLIDER_W, by);
            slider.active = enabled;

            // ikon (kapaliysa karartilir)
            int iconX = left + 68;
            int iconY = top + (height - 16) / 2;
            if (!java.util.Objects.equals(iconSpec, TrackIcons.get(track.id()))) refreshIcon();
            iconLeft = iconX;
            iconTop = iconY;
            icon.draw(g, iconX, iconY);
            boolean overIcon = overIcon(mouseX, mouseY);
            if (overIcon) g.renderOutline(iconX - 1, iconY - 1, 18, 18, 0xFFFFFFFF);
            if (!enabled) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(iconX, iconY, iconX + 16, iconY + 16, ICON_DIM);
                g.pose().popPose();
            }

            // ad
            int nameX = iconX + 20;
            int textY = top + (height - 8) / 2;
            Component playingTag = Lang.tr("screen.playing_tag");
            int extraW = playing ? 12 : inGame ? 14 + font.width(playingTag) : 0;
            int nameMaxW = slider.getX() - 8 - nameX - extraW;
            String name = track.title();
            if (font.width(name) > nameMaxW) name = font.plainSubstrByWidth(name, nameMaxW - font.width("…")) + "…";
            if (enabled) {
                g.drawString(font, name, nameX, textY, playing ? GOLD : inGame ? PLAYING : TEXT);
            } else {
                g.drawString(font, com.quietplease.Txt.literal(name).withStyle(ChatFormatting.STRIKETHROUGH), nameX, textY, DISABLED);
            }
            int afterName = nameX + font.width(name) + 5;
            if (playing) {
                drawEqualizer(g, afterName, top + height - 5, ACCENT);
            } else if (inGame) {
                drawEqualizer(g, afterName, top + height - 5, PLAYING);
                g.drawString(font, playingTag, afterName + 12, textY, PLAYING);
            } else if (customIcon) {
                Component tag = Lang.tr("screen.icon.custom_tag");
                if (afterName - 1 + font.width(tag) <= slider.getX() - 8) g.drawString(font, tag, afterName - 1, textY, MUTED);
            }

            star.render(g.pose(), mouseX, mouseY, partialTick);
            playNow.render(g.pose(), mouseX, mouseY, partialTick);
            queue.render(g.pose(), mouseX, mouseY, partialTick);
            slider.render(g.pose(), mouseX, mouseY, partialTick);
            toggle.render(g.pose(), mouseX, mouseY, partialTick);

            // ikon: tiklayinca gorsel secici; ad: tiklayinca onizleme; uzerine gelince ad ve ipucu
            previewLeft = nameX - 2;
            previewRight = slider.getX() - 4;
            if (hovering && overIcon) {
                Tooltip.next(Lang.tr("screen.icon.tooltip"));
            } else if (hovering && mouseX >= previewLeft && mouseX < previewRight) {
                Tooltip.next(details(playing));
            }
        }

        private void refreshIcon() {
            iconSpec = TrackIcons.get(track.id());
            icon = Icons.of(track);
            customIcon = Icons.isCustom(track);
        }

        private boolean overIcon(double mx, double my) {
            return mx >= iconLeft - 1 && mx < iconLeft + 17 && my >= iconTop - 1 && my < iconTop + 17;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (super.mouseClicked(mouseX, mouseY, button)) return true;
            if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && overIcon(mouseX, mouseY)) {
                MusicPreview.stop();
                Minecraft.getInstance().setScreen(new IconPickerScreen(QuietPleaseScreen.this, track));
                return true;
            }
            if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT
                    || mouseX < previewLeft || mouseX >= previewRight) {
                return false;
            }
            if (MusicPreview.isPlaying(track.id())) MusicPreview.stop();
            else MusicPreview.play(track);
            Minecraft.getInstance().getSoundManager().play(
                    net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }

        private List<FormattedCharSequence> details(boolean previewing) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(com.quietplease.Txt.literal(track.title()).withStyle(s -> s.withColor(GOLD & 0xFFFFFF))
                    .append(com.quietplease.Txt.literal("  ").append(track.kind().displayName()).withStyle(ChatFormatting.GRAY)).getVisualOrderText());
            lines.add(Lang.tr(previewing ? "screen.preview_stop_hint" : "screen.preview_hint")
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
            if (!Screen.hasControlDown()) return lines;
            lines.add(com.quietplease.Txt.literal(track.id().toString()).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
            lines.add(Lang.tr("screen.events").withStyle(ChatFormatting.GRAY).getVisualOrderText());
            track.events().stream().map(Object::toString).sorted().limit(12)
                    .forEach(e -> lines.add(com.quietplease.Txt.literal("  " + e).getVisualOrderText()));
            if (track.events().size() > 12) {
                lines.add(com.quietplease.Txt.literal("  ... +" + (track.events().size() - 12)).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            return lines;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(star, playNow, queue, slider, toggle);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(star, playNow, queue, slider, toggle);
        }
    }

    /** Satir ikonu: plaklar icin oyundaki plak esyasi, muzikler icin nota blogu, ortam sesleri icin yanki parcasi. */
    /** Esyanin yigini (26.4 ile ayni yardimci). */
    static ItemStack stack(net.minecraft.world.item.Item item) {
        return new ItemStack(item);
    }

    static net.minecraft.world.item.Item iconFor(MusicTrack track) {
        return switch (track.kind()) {
            case DISC -> {
                // Plak esyasini bulmaya calis: "minecraft:records/cat" -> "minecraft:music_disc_cat";
                // bircok mod da esyaya ses olayiyla ayni adi verir ("cataclysm:ignis_music_disc").
                List<String> candidates = new ArrayList<>();
                candidates.add("music_disc_" + track.shortName());
                track.events().forEach(e -> candidates.add(e.getPath().replace('.', '_')));
                for (String path : candidates) {
                    ResourceLocation item = net.minecraft.resources.ResourceLocation.isValidResourceLocation(track.namespace() + ":" + path) ? new ResourceLocation(track.namespace(), path) : null;
                    if (item != null && net.minecraft.core.Registry.ITEM.containsKey(item)) yield net.minecraft.core.Registry.ITEM.get(item);
                }
                yield Items.MUSIC_DISC_13;
            }
            case MUSIC -> Items.NOTE_BLOCK;
            case NOTE -> Items.BELL;
            case OTHER -> Items.AMETHYST_SHARD;
        };
    }

    private static class ModVolumeSlider extends Slider {
        static final int WIDTH = 84;
        private final String namespace;

        ModVolumeSlider(String namespace) {
            super(0, 0, WIDTH, rowButton() - 2, com.quietplease.Txt.empty(), MusicSettings.modVolume(namespace) / 100.0);
            this.namespace = namespace;
            updateMessage();
        }

        private int percent() {
            return Mth.clamp((int) Math.round(value * 100), 0, 100);
        }

        @Override
        protected void updateMessage() {
            int p = percent();
            setMessage(Lang.tr("screen.mod_volume", p).withStyle(p == 100 ? ChatFormatting.WHITE : ChatFormatting.YELLOW));
        }

        @Override
        protected void applyValue() {
            MusicSettings.setModVolume(namespace, percent());
            MusicSettings.applyToPlayingSounds();
        }
    }

    /** %0-100 ses kaydiricisi. Degisiklik calan seslere aninda uygulanir. */
    private static class VolumeSlider extends Slider {
        private final MusicTrack track;

        VolumeSlider(MusicTrack track) {
            super(0, 0, TrackEntry.SLIDER_W, rowButton(), com.quietplease.Txt.empty(), MusicSettings.get(track.id()).volume() / 100.0);
            this.track = track;
            updateMessage();
        }

        private int percent() {
            return Mth.clamp((int) Math.round(value * 100), 0, 100);
        }

        @Override
        protected void updateMessage() {
            int p = percent();
            setMessage(Lang.tr("screen.volume", p).withStyle(p == 100 ? ChatFormatting.WHITE : ChatFormatting.YELLOW));
        }

        @Override
        protected void applyValue() {
            MusicSettings.setVolume(track.id(), percent());
            MusicSettings.applyToPlayingSounds();
        }
    }
}
