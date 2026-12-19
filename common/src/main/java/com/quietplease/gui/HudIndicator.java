package com.quietplease.gui;

import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicLibrary;
import com.quietplease.music.MusicTrack;
import com.quietplease.music.NowPlaying;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;

/**
 * Oyun ekraninda surekli duran "♪ Sarki · Mod" gostergesi (ModOptions.hudIndicator, varsayilan kapali).
 * Calan sarki her karede degil 10 tick'te bir bulunur; parca listesi dunyaya girince bir kez taranir.
 * F1 (HUD gizli), F3 ekrani acikken ve sarki bildirimi ayni konumda gorunurken cizilmez.
 */
public final class HudIndicator {

    private static final int MARGIN = 4;
    private static final int TEXT_MAX = 200;
    private static final int REFRESH_TICKS = 10;

    private static Map<ResourceLocation, MusicTrack> tracksById = Map.of();
    @Nullable
    private static ClientLevel scannedFor;
    @Nullable
    private static String text;
    private static int ticks;

    private HudIndicator() {}

    public static void tick(Minecraft mc) {
        if (!ModOptions.hudIndicator || mc.level == null) {
            text = null;
            scannedFor = null;
            return;
        }
        if (++ticks % REFRESH_TICKS != 0 && text != null) return;
        if (scannedFor != mc.level || tracksById.isEmpty()) {
            tracksById = MusicLibrary.scan().values().stream().flatMap(List::stream)
                    .collect(Collectors.toMap(MusicTrack::id, t -> t, (a, b) -> a));
            scannedFor = mc.level;
        }
        List<MusicTrack> playing = NowPlaying.find(tracksById).stream().filter(t -> t.kind().isSong()).toList();
        if (playing.isEmpty()) {
            text = ModOptions.hudShowIdle ? "♪ —" : "";
            return;
        }
        MusicTrack track = playing.get(0);
        String more = playing.size() > 1 ? "  +" + (playing.size() - 1) : "";
        text = line(track.title(), MusicLibrary.modName(track.namespace())) + more;
    }

    /** Gelistirme testi icin: gostergenin su an yazdigi metin (bos ya da null: cizilmiyor). */
    public static String currentText() {
        return text;
    }

    /** Kaynak paketi ya da modlar yeniden yuklendiginde parca listesi yeniden taransin. */
    public static void invalidate() {
        tracksById = Map.of();
        text = null;
    }

    private static String line(String title, String mod) {
        return ModOptions.hudShowMod ? "♪ " + title + " · " + mod : "♪ " + title;
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!ModOptions.hudIndicator || text == null || text.isEmpty()) return;
        if (mc.options.hideGui || mc.options.renderDebug) return;
        Object screen = mc.screen;
        if (screen instanceof QuietPleaseSettingsScreen || screen instanceof SongPopupSettingsScreen || screen instanceof HudSettingsScreen) return;
        if (ModOptions.songPopup && ModOptions.popupPosition == ModOptions.hudPosition && SongPopup.visibleTitle() != null) return;
        draw(g, text);
    }

    // ---------------------------------------------------------------- ayar ekrani icin

    static String exampleText() {
        return line(Lang.tr("settings.song_popup.example").getString(), "Quiet Please");
    }

    public static void renderPreview(GuiGraphics g, boolean highlight) {
        int[] b = draw(g, exampleText());
        if (highlight) g.renderOutline(b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4, 0xFFFFFFFF);
    }

    /** Ornek gostergenin ekrandaki yeri {x, y, w, h}. */
    public static int[] previewBounds(int screenW, int screenH) {
        return layout(Minecraft.getInstance().font, exampleText(), screenW, screenH);
    }

    /** Ornek gostergeyi surukleyince: en yakin konum (sol/sag, ust/orta/alt) ve oradan kaydirma. */
    public static void placeAt(int x, int y, int screenW, int screenH) {
        int[] b = previewBounds(screenW, screenH);
        int w = b[2];
        int h = b[3];
        x = net.minecraft.util.Mth.clamp(x, 0, Math.max(0, screenW - w));
        y = net.minecraft.util.Mth.clamp(y, 0, Math.max(0, screenH - h));
        boolean right = x + w / 2 >= screenW / 2;
        int bestRow = 0;
        int bestDist = Integer.MAX_VALUE;
        for (int row = 0; row < 3; row++) {
            int dist = Math.abs(y - baseY(row, h, screenH));
            if (dist < bestDist) {
                bestDist = dist;
                bestRow = row;
            }
        }
        for (ModOptions.PopupPosition p : ModOptions.PopupPosition.values()) {
            if (p.right == right && p.row == bestRow) ModOptions.hudPosition = p;
        }
        int fromEdge = right ? screenW - w - x - MARGIN : x - MARGIN;
        ModOptions.hudOffsetX = net.minecraft.util.Mth.clamp(fromEdge, 0, ModOptions.POPUP_OFFSET_X_MAX);
        ModOptions.hudOffsetY = net.minecraft.util.Mth.clamp(y - baseY(bestRow, h, screenH), -ModOptions.POPUP_OFFSET_Y_MAX, ModOptions.POPUP_OFFSET_Y_MAX);
    }

    // ---------------------------------------------------------------- cizim

    private static int baseY(int row, int h, int screenH) {
        return switch (row) {
            case 0 -> MARGIN;
            case 1 -> (screenH - h) / 2;
            default -> screenH - h - MARGIN;
        };
    }

    private static int pad() {
        return ModOptions.hudBackground == ModOptions.PopupBackground.NONE ? 0 : 3;
    }

    private static String fit(Font font, String s) {
        if (font.width(s) <= TEXT_MAX) return s;
        return font.plainSubstrByWidth(s, TEXT_MAX - font.width("…")) + "…";
    }

    private static int[] layout(Font font, String s, int screenW, int screenH) {
        int pad = pad();
        float scale = ModOptions.hudScale / 100F;
        int w = (int) Math.ceil((font.width(fit(font, s)) + pad * 2) * scale);
        int h = (int) Math.ceil((8 + pad * 2) * scale);
        ModOptions.PopupPosition pos = ModOptions.hudPosition;
        int edge = MARGIN + ModOptions.hudOffsetX;
        int x = net.minecraft.util.Mth.clamp(pos.right ? screenW - w - edge : edge, 0, Math.max(0, screenW - w));
        int y = net.minecraft.util.Mth.clamp(baseY(pos.row, h, screenH) + ModOptions.hudOffsetY, 0, Math.max(0, screenH - h));
        return new int[] {x, y, w, h};
    }

    private static int[] draw(GuiGraphics g, String s) {
        Font font = Minecraft.getInstance().font;
        int[] b = layout(font, s, g.guiWidth(), g.guiHeight());
        String shown = fit(font, s);
        int pad = pad();
        int w = font.width(shown) + pad * 2;
        int h = 8 + pad * 2;
        g.pose().pushPose();
        g.pose().translate(b[0], b[1], 0);
        g.pose().scale(ModOptions.hudScale / 100F, ModOptions.hudScale / 100F, 1.0F);
        switch (ModOptions.hudBackground) {
            case NONE -> {}
            case SOFT -> g.fill(0, 0, w, h, 0x50000000);
            case DARK -> g.fill(0, 0, w, h, 0xC0101010);
            case FRAMED -> {
                g.fill(0, 0, w, h, 0xC0101010);
                g.renderOutline(0, 0, w, h, 0x80000000 | ModOptions.hudColor);
            }
        }
        g.drawString(font, shown, pad, pad, 0xFF000000 | ModOptions.hudColor, true);
        g.pose().popPose();
        return b;
    }
}
