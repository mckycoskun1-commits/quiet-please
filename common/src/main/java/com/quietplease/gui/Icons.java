package com.quietplease.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.quietplease.QuietPlease;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicTrack;
import com.quietplease.music.TrackIcons;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Sarki gorselleri: otomatik gorsel (plak / nota blogu / can), oyuncunun sectigi esya ya da
 * config/quietplease/icons/ klasorundeki PNG. PNG'ler kare olacak sekilde ortadan kirpilir, en fazla 256x256'ya
 * kucultulur, ekrana o anki arayuz olcegindeki gercek piksel boyutunda bir kopyasi cizilir; "Yenile" ya da dosya degisince yeniden yuklenir.
 */
public final class Icons {

    public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_SIZE = 256;

    /** Ekrana 16x16 cizilen bir gorsel. */
    public interface Icon {
        void draw(GuiGraphicsExtractor g, int x, int y);
    }

    public record ItemIcon(Item item) implements Icon {
        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            ItemArt.draw(g, item, x, y);
        }
    }

    public record FileIcon(String name) implements Icon {
        @Override
        public void draw(GuiGraphicsExtractor g, int x, int y) {
            Picture pic = texture(name);
            if (pic != null) pic.at(screenPixels(16)).draw(g, x, y, x + 16, y + 16);
        }
    }

    private record Loaded(@Nullable Picture res, long modified, long size, long checkedAt) {}

    /** Kare kirpilmis resim ve ekrandaki piksel boyutuna gore kucultulmus kopyalari. */
    private static final class Picture {
        private final NativeImage src;
        private final String name;
        private final Map<Integer, GuiTexture> sized = new HashMap<>();

        Picture(NativeImage src, String name) {
            this.src = src;
            this.name = name;
        }

        GuiTexture at(int px) {
            int size = Math.min(px, src.getWidth());
            return sized.computeIfAbsent(size, s -> {
                try (NativeImage img = shrink(src, 0, 0, src.getWidth(), s)) {
                    return GuiTexture.of("quietplease icon " + name + " " + s, img);
                }
            });
        }

        void close() {
            sized.values().forEach(GuiTexture::close);
            sized.clear();
            src.close();
        }
    }

    /** Ekranda gui birimi uzunlugunun kac gercek piksel tuttugu (en az 1, en fazla MAX_SIZE). */
    public static int screenPixels(int gui) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        return Math.max(1, Math.min(MAX_SIZE, (int) Math.round(gui * scale)));
    }

    /** Dosya degisti mi diye en fazla bu kadar surede bir bakilir (her karede diske gidilmesin). */
    private static final long CHECK_MS = 2000;

    private static final Map<String, Loaded> FILES = new HashMap<>();

    private Icons() {}

    // ---------------------------------------------------------------- hangi gorsel

    /** Sarkinin gorseli: ozel secilmis ve hala varsa o, yoksa otomatik gorsel. */
    public static Icon of(MusicTrack track) {
        Icon custom = resolve(TrackIcons.get(track.id()));
        return custom != null ? custom : new ItemIcon(QuietPleaseScreen.iconFor(track));
    }

    /** Bildirim kartindaki gorsel: "tek gorsel" seciliyse o, degilse sarkinin kendi gorseli. */
    public static Icon forPopup(MusicTrack track) {
        if (ModOptions.popupIconSingle) {
            Icon single = resolve(ModOptions.popupIcon);
            if (single != null) return single;
        }
        return of(track);
    }

    /** "item:..." ya da "file:..." tanimini gorsele cevirir; esya artik yoksa ya da dosya okunamiyorsa null. */
    @Nullable
    public static Icon resolve(@Nullable String spec) {
        if (!TrackIcons.isValidSpec(spec)) return null;
        if (spec.startsWith("item:")) {
            Identifier id = Identifier.tryParse(spec.substring(5));
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
            return new ItemIcon(BuiltInRegistries.ITEM.getValue(id));
        }
        String name = spec.substring(5);
        return texture(name) != null ? new FileIcon(name) : null;
    }

    public static boolean isCustom(MusicTrack track) {
        return resolve(TrackIcons.get(track.id())) != null;
    }

    // ---------------------------------------------------------------- dosyalar

    public static Path folder() {
        return com.quietplease.platform.Services.PLATFORM.configDir().resolve(QuietPlease.MODID).resolve("icons");
    }

    /** Klasordeki PNG dosyalarinin adlari, alfabetik. Klasor yoksa olusturulur. */
    public static List<String> listFiles() {
        Path dir = folder();
        List<String> names = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(Files::isRegularFile)
                        .map(p -> p.getFileName().toString())
                        .filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".png"))
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .forEach(names::add);
            }
        } catch (IOException e) {
            QuietPlease.LOGGER.warn("Gorsel klasoru okunamadi: {}", dir, e);
        }
        return names;
    }

    /** Butun yuklu resimleri birakir; sonraki cizimde dosyalar yeniden okunur. */
    public static void reload() {
        FILES.values().forEach(l -> {
            if (l.res() != null) l.res().close();
        });
        FILES.clear();
    }

    /** Dosya okunabiliyor ve resim olarak yuklenebiliyor mu (secicide soluk gosterilmesin diye)? */
    public static boolean isReadable(String name) {
        return texture(name) != null;
    }

    @Nullable
    private static Picture texture(String name) {
        if (!TrackIcons.isValidSpec("file:" + name)) return null;
        Loaded cached = FILES.get(name);
        long now = net.minecraft.util.Util.getMillis();
        if (cached != null && now - cached.checkedAt() < CHECK_MS) return cached.res();
        Path file = folder().resolve(name);
        long modified;
        long size;
        try {
            if (!Files.isRegularFile(file)) {
                forget(name);
                FILES.put(name, new Loaded(null, -1, -1, now)); // silinmis dosya da her karede aranmasin
                return null;
            }
            modified = Files.getLastModifiedTime(file).toMillis();
            size = Files.size(file);
        } catch (IOException e) {
            return null;
        }
        if (cached != null && cached.modified() == modified && cached.size() == size) {
            FILES.put(name, new Loaded(cached.res(), modified, size, now));
            return cached.res();
        }
        forget(name);
        NativeImage img = size > MAX_FILE_BYTES ? null : load(file);
        Picture res = img == null ? null : new Picture(img, name);
        FILES.put(name, new Loaded(res, modified, size, now));
        return res;
    }

    private static void forget(String name) {
        Loaded old = FILES.remove(name);
        if (old != null && old.res() != null) old.res().close();
    }

    @Nullable
    private static NativeImage load(Path file) {
        try (InputStream in = Files.newInputStream(file); NativeImage src = NativeImage.read(in)) {
            int side = Math.min(src.getWidth(), src.getHeight());
            if (side <= 0) return null;
            int ox = (src.getWidth() - side) / 2;
            int oy = (src.getHeight() - side) / 2;
            return shrink(src, ox, oy, side, Math.min(side, MAX_SIZE));
        } catch (IOException | RuntimeException e) {
            QuietPlease.LOGGER.warn("Gorsel okunamadi: {} ({})", file, e.toString());
            return null;
        }
    }

    /** Kaynaktaki (ox, oy) koseli side x side kareyi kutu filtresiyle out x out'a kucultur (her hedef piksel karesinin ortalamasi). */
    private static NativeImage shrink(NativeImage src, int ox, int oy, int side, int out) {
        NativeImage img = GuiTexture.newImage(out, out);
        for (int y = 0; y < out; y++) {
            int sy0 = oy + y * side / out;
            int sy1 = Math.max(sy0 + 1, oy + (y + 1) * side / out);
            for (int x = 0; x < out; x++) {
                int sx0 = ox + x * side / out;
                int sx1 = Math.max(sx0 + 1, ox + (x + 1) * side / out);
                long a = 0, r = 0, gr = 0, b = 0;
                int n = 0;
                for (int sy = sy0; sy < sy1; sy++) {
                    for (int sx = sx0; sx < sx1; sx++) {
                        int p = GuiTexture.getArgb(src, sx, sy);
                        int pa = p >>> 24;
                        a += pa;
                        r += (long) (p >> 16 & 0xFF) * pa;
                        gr += (long) (p >> 8 & 0xFF) * pa;
                        b += (long) (p & 0xFF) * pa;
                        n++;
                    }
                }
                int pixel = 0;
                if (a > 0) {
                    pixel = (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (gr / a) << 8 | (int) (b / a);
                }
                GuiTexture.setArgb(img, x, y, pixel);
            }
        }
        return img;
    }
}
