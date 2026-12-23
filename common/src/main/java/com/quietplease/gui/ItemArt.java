package com.quietplease.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.quietplease.QuietPlease;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Esya resmi cizer. Dunyadayken oyunun kendi esya cizimi kullanilir. Ana menude (Minecraft 26.4'te esya bilesenleri
 * dunyaya girilene kadar bagli degil, esya cizilemez) esyanin dokusundan bir yedek resim yapilir: duz esyalar
 * (plaklar, can, yanki parcasi) dokunun kendisi, bloklar (muzik kutusu, nota blogu) oyundaki gibi egik bir kup.
 * Dokular oyunun ve kaynak paketlerinin kendi dosyalarindan okunur.
 */
public final class ItemArt {

    private static final double SQ = Math.sqrt(0.5);
    private static final double SIN = 0.5;
    private static final double COS = Math.sqrt(3) / 2;

    private record Key(Item item, int px) {}

    private static final Map<Key, Optional<GuiTexture>> FALLBACK = new HashMap<>();

    private ItemArt() {}

    /** Esyayi (x, y)'ye 16x16 cizer. */
    public static void draw(GuiGraphicsExtractor g, Item item, int x, int y) {
        if (item.builtInRegistryHolder().areComponentsBound()) {
            g.item(new ItemStack(item), x, y);
            return;
        }
        int px = Icons.screenPixels(16);
        GuiTexture tex = FALLBACK.computeIfAbsent(new Key(item, item instanceof BlockItem ? px : 0), k -> build(k.item(), px)).orElse(null);
        if (tex != null) tex.draw(g, x, y, x + 16, y + 16);
    }

    /** Test icin: esyanin yedek resmi yapilabiliyor mu. */
    public static boolean fallbackReady(Item item) {
        int px = Icons.screenPixels(16);
        return FALLBACK.computeIfAbsent(new Key(item, item instanceof BlockItem ? px : 0), k -> build(k.item(), px)).isPresent();
    }

    /** Kaynak paketi degisince yedek resimler yeniden yapilsin. */
    public static void reload() {
        FALLBACK.values().forEach(o -> o.ifPresent(GuiTexture::close));
        FALLBACK.clear();
    }

    private static Optional<GuiTexture> build(Item item, int px) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        try {
            NativeImage img = null;
            if (item == Items.JUKEBOX) {
                img = cube(block(id.withPath("jukebox_top")), block(id.withPath("jukebox_side")), px);
            } else if (item instanceof BlockItem) {
                NativeImage all = block(id);
                if (all != null) img = cube(all, null, px);
            }
            if (img == null) img = read(id.withPath("textures/item/" + id.getPath() + ".png"));
            if (img == null) return Optional.empty();
            try (NativeImage owned = img) {
                return Optional.of(GuiTexture.of("quietplease item " + id, owned));
            }
        } catch (RuntimeException e) {
            QuietPlease.LOGGER.warn("Esya resmi yapilamadi: {} ({})", id, e.toString());
            return Optional.empty();
        }
    }

    @Nullable
    private static NativeImage block(Identifier name) {
        return read(name.withPath("textures/block/" + name.getPath() + ".png"));
    }

    /** Dokuyu okur; animasyonlu dokularda (uzun seritler) sadece ilk kare kalir. */
    @Nullable
    private static NativeImage read(Identifier file) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return null;
        try (InputStream in = resource.get().open(); NativeImage src = NativeImage.read(in)) {
            int side = Math.min(src.getWidth(), src.getHeight());
            if (side <= 0) return null;
            NativeImage out = GuiTexture.newImage(side, side);
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) GuiTexture.setArgb(out, x, y, GuiTexture.getArgb(src, x, y));
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Oyunun envanterdeki blok gorunumu gibi bir kup: ustten 30 derece, 45 derece donmus; ust yuz parlak, sol yuz
     * biraz, sag yuz daha koyu. sideTex null ise her yuzde ayni doku. Verilen dokular kapatilir.
     */
    @Nullable
    private static NativeImage cube(@Nullable NativeImage topTex, @Nullable NativeImage sideTex, int size) {
        try (NativeImage top = topTex; NativeImage sideOwned = sideTex) {
            if (top == null) return null;
            NativeImage side = sideOwned != null ? sideOwned : top;
            NativeImage out = GuiTexture.newImage(size, size);
            double k = size * 10 / 16.0; // oyundaki 0.625 olcek: kup 16 piksellik kutuda 10 birim
            double c = size / 2.0;
            // yuz: baslangic noktasi, u ve v kenarlari (kup 0..1), doku, parlaklik
            double[][][] faces = {
                {{0, 1, 0}, {1, 0, 0}, {0, 0, 1}},
                {{0, 1, 1}, {1, 0, 0}, {0, -1, 0}},
                {{1, 1, 1}, {0, 0, -1}, {0, -1, 0}},
            };
            NativeImage[] tex = {top, side, side};
            double[] light = {1.0, 0.8, 0.6};
            for (int py = 0; py < size; py++) {
                for (int px = 0; px < size; px++) {
                    double sx = (px + 0.5 - c) / k;
                    double sy = (py + 0.5 - c) / k;
                    int pixel = 0;
                    for (int f = 0; f < 3 && pixel == 0; f++) {
                        double[] o = project(faces[f][0][0] - 0.5, faces[f][0][1] - 0.5, faces[f][0][2] - 0.5);
                        double[] u = project(faces[f][1][0], faces[f][1][1], faces[f][1][2]);
                        double[] v = project(faces[f][2][0], faces[f][2][1], faces[f][2][2]);
                        double det = u[0] * v[1] - u[1] * v[0];
                        double rx = sx - o[0];
                        double ry = sy - o[1];
                        double a = (rx * v[1] - ry * v[0]) / det;
                        double b = (u[0] * ry - u[1] * rx) / det;
                        if (a < 0 || a >= 1 || b < 0 || b >= 1) continue;
                        NativeImage t = tex[f];
                        int s = t.getWidth();
                        int p = GuiTexture.getArgb(t, Math.min(s - 1, (int) (a * s)), Math.min(s - 1, (int) (b * s)));
                        if (p >>> 24 == 0) continue;
                        double l = light[f];
                        pixel = 0xFF000000 | (int) ((p >> 16 & 0xFF) * l) << 16 | (int) ((p >> 8 & 0xFF) * l) << 8 | (int) ((p & 0xFF) * l);
                    }
                    GuiTexture.setArgb(out, px, py, pixel);
                }
            }
            return out;
        }
    }

    /** Kup birimindeki bir yonun ekrandaki karsiligi (asagi pozitif). Kupun merkezi ekranda 0. */
    private static double[] project(double dx, double dy, double dz) {
        double x = SQ * (dx - dz);
        double up = -SIN * SQ * (dx + dz) + COS * dy;
        return new double[] {x, -up};
    }
}
