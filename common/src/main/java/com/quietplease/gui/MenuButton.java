package com.quietplease.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicLibrary;
import com.quietplease.music.MusicTrack;
import com.quietplease.music.NowPlaying;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * ESC menusu (Oyun Menusu), Ayarlar ve Muzik ve Sesler ekranlarina paneli acan "♪ Quiet Please" dugmesini ekler;
 * dugmenin yaninda ya da altinda o an calan muzigin adini kucuk yaziyla gosterir.
 * Kose ayardan secilir (ModOptions.menuCorner); secilen kose doluysa (vanilla ya da baska bir modun dugmesi)
 * dugme siradaki bos koseye gecer. Yazinin rengi ve mod adi da ayardan.
 */
public final class MenuButton {

    private static final int MARGIN = 6;

    /** Su an ekranda olan dugme ve ait oldugu ekran (yazi bu dugmeye gore cizilir). */
    @Nullable
    private static Btn button;
    @Nullable
    private static Screen buttonScreen;
    private static ModOptions.MenuCorner placedCorner = ModOptions.MenuCorner.RIGHT_TOP;
    private static Map<ResourceLocation, MusicTrack> tracksById = Map.of();
    /** Bu sinifin ekledigi dugmeler (ekran kapaninca kendiliginden duser). */
    private static final java.util.Set<Btn> OURS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private MenuButton() {}

    /** Dugme bu ekrana eklensin mi? Ayarlar ekranindan ESC menusu ve Ayarlar icin ayri ayri kapatilabilir. */
    private static boolean isTarget(Screen screen) {
        if (screen instanceof PauseScreen pause) {
            return ModOptions.pauseMenuButton && ((com.quietplease.mixin.PauseScreenAccessor) pause).quietplease$showsPauseMenu(); // F3+Esc menusuz duraklamada yok
        }
        return ModOptions.optionsButton && (screen instanceof OptionsScreen || screen instanceof SoundOptionsScreen);
    }

    public static void onInit(Screen screen, java.util.function.Consumer<Btn> addWidget) {
        if (!isTarget(screen)) {
            if (screen == buttonScreen) button = null; // ayar kapatildiysa eski dugmenin yazisi da cizilmesin
            return;
        }
        Component label = Lang.tr("options.button");
        int w = Math.max(90, Minecraft.getInstance().font.width(label) + 16);
        int h = 20;

        // Ekran yeniden yerlestirildiginde (pencere boyutu, ayar degisimi) init tekrar cagrilir ama eski dugme ekranda
        // kalabilir: yenisi eklenmez, eskisi yeni yerine tasinir.
        Btn existing = null;
        for (var child : screen.children()) if (child instanceof Btn b && OURS.contains(b)) existing = b;

        // Secilen kose once, sonra digerleri: ekrandaki bir dugmeyle cakisan kose atlanir. Hepsi doluysa secilen kose.
        List<ModOptions.MenuCorner> order = new ArrayList<>();
        order.add(ModOptions.menuCorner);
        for (ModOptions.MenuCorner c : ModOptions.MenuCorner.values()) if (c != ModOptions.menuCorner) order.add(c);
        ModOptions.MenuCorner corner = ModOptions.menuCorner;
        for (ModOptions.MenuCorner c : order) {
            if (!overlapsWidget(screen, x(screen, c, w), y(screen, c, h), w, h)) {
                corner = c;
                break;
            }
        }
        placedCorner = corner;
        buttonScreen = screen;
        if (existing != null) {
            for (var child : screen.children()) {
                if (child instanceof Btn b && OURS.contains(b)) b.setPosition(x(screen, corner, w), y(screen, corner, h));
            }
            button = existing;
            return;
        }
        button = Btn.builder(label, b -> Minecraft.getInstance().setScreen(new QuietPleaseScreen(screen)))
                .bounds(x(screen, corner, w), y(screen, corner, h), w, h)
                .tooltip(Tooltip.create(Lang.tr("options.button.tooltip")))
                .build();
        OURS.add(button);
        addWidget.accept(button);
        // Parca listesi ekran her acildiginda bir kez taranir (ses kayitlari degismis olabilir, ornegin kaynak paketi)
        tracksById = MusicLibrary.scan().values().stream().flatMap(List::stream)
                .collect(Collectors.toMap(MusicTrack::id, t -> t, (a, b) -> a));
    }

    private static int x(Screen screen, ModOptions.MenuCorner c, int w) {
        return c.right ? screen.width - w - MARGIN : MARGIN;
    }

    private static int y(Screen screen, ModOptions.MenuCorner c, int h) {
        return c.top ? MARGIN : screen.height - h - MARGIN;
    }

    private static boolean overlapsWidget(Screen screen, int x, int y, int w, int h) {
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget wd && wd.visible && !(wd instanceof Btn b && OURS.contains(b))
                    && x < wd.x + wd.getWidth() && wd.x < x + w && y < wd.y + wd.getHeight() && wd.y < y + h) {
                return true;
            }
        }
        return false;
    }

    public static void onRender(Screen screen, PoseStack pose, int mouseX, int mouseY) {
        drawNowPlaying(screen, new GuiGraphics(pose));
        if (screen == buttonScreen) Tooltip.renderPending(screen, pose, mouseX, mouseY, false);
    }

    private static void drawNowPlaying(Screen screen, GuiGraphics g) {
        if (button == null || screen != buttonScreen || !ModOptions.nowPlayingText) return;
        // Sadece muzik ve plaklar; Nether ortam sesi gibi uzun dongu sesleri burada gosterilmez
        List<MusicTrack> playing = NowPlaying.find(tracksById).stream()
                .filter(t -> t.kind().isSong()).toList();
        if (playing.isEmpty()) return;

        MusicTrack track = playing.get(0);
        Font font = Minecraft.getInstance().font;
        String more = playing.size() > 1 ? "  +" + (playing.size() - 1) : "";
        ModOptions.MenuCorner corner = placedCorner;

        // ESC menusunde: dugmenin hemen altinda (ust koselerde) ya da ustunde (alt koselerde); o koseler bos.
        // Ayarlar ekranlarinda dugmenin yaninda, ayni hizada; ekranin ortasina dogru, baska bir dugmeye ya da
        // basliga carpmayacak kadar genislikte.
        boolean stacked = screen instanceof PauseScreen;
        int available;
        if (stacked) {
            available = 200;
        } else {
            available = freeBeside(screen, font, corner);
            if (available < 40) return;
        }
        // Tam boy yazi (kucultulmus piksel yazi bulanik ve zor okunuyordu). Sigmazsa once mod adi, sonra sarki adinin
        // sonu kisalir.
        String text = "♪ " + track.title() + more;
        if (ModOptions.nowPlayingShowMod) {
            String withMod = "♪ " + track.title() + " · " + MusicLibrary.modName(track.namespace()) + more;
            if (font.width(withMod) <= available) text = withMod;
        }
        if (font.width(text) > available) text = font.plainSubstrByWidth(text, available - font.width("…")) + "…";
        int w = font.width(text);
        int x;
        int y;
        if (stacked) {
            x = corner.right ? button.getX() + button.getWidth() - w : button.getX();
            y = corner.top ? button.getY() + button.getHeight() + 3 : button.getY() - 3 - font.lineHeight;
        } else {
            x = corner.right ? button.getX() - MARGIN - w : button.getX() + button.getWidth() + MARGIN;
            y = button.getY() + (button.getHeight() - 8) / 2;
        }
        g.drawString(font, text, x, y, 0xFF000000 | ModOptions.nowPlayingColor);
    }

    /** Renk secerken gosterilen ornek: calan sarki varsa o, yoksa sabit bir ornek; mod adi ayara gore. */
    public static String sampleText() {
        String title = "Pigstep";
        String mod = "Minecraft";
        if (tracksById.isEmpty()) {
            tracksById = MusicLibrary.scan().values().stream().flatMap(List::stream)
                    .collect(Collectors.toMap(MusicTrack::id, t -> t, (a, b) -> a));
        }
        for (MusicTrack t : NowPlaying.find(tracksById)) {
            if (!t.kind().isSong()) continue;
            title = t.title();
            mod = MusicLibrary.modName(t.namespace());
            break;
        }
        return ModOptions.nowPlayingShowMod ? "♪ " + title + " · " + mod : "♪ " + title;
    }

    /** Ayarlar ekranlarinda dugmenin yaninda, ekranin ortasina dogru bos kalan genislik. */
    private static int freeBeside(Screen screen, Font font, ModOptions.MenuCorner corner) {
        int rowTop = button.getY();
        int rowBottom = button.getY() + button.getHeight();
        int limit;
        if (corner.right) {
            limit = 0;
            if (corner.top) limit = (screen.width + font.width(screen.getTitle())) / 2 + 8;
        } else {
            limit = screen.width;
            if (corner.top) limit = (screen.width - font.width(screen.getTitle())) / 2 - 8;
        }
        for (var child : screen.children()) {
            if (!(child instanceof AbstractWidget wd) || wd == button || !wd.visible) continue;
            if (wd.y >= rowBottom || wd.y + wd.getHeight() <= rowTop) continue;
            if (corner.right && wd.x + wd.getWidth() <= button.getX()) limit = Math.max(limit, wd.x + wd.getWidth() + 4);
            if (!corner.right && wd.x >= button.getX() + button.getWidth()) limit = Math.min(limit, wd.x - 4);
        }
        return corner.right ? button.getX() - MARGIN - limit : limit - (button.getX() + button.getWidth() + MARGIN);
    }
}
