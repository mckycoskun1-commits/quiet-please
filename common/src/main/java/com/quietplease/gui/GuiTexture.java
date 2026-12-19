package com.quietplease.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * Renk carki ve kendi resimler icin GUI dokusu. Minecraft surumleri arasinda doku ve piksel API'si degistigi icin
 * surume ozel kisim sadece bu dosyadadir (Minecraft 26.3: DynamicTexture, piksel ARGB).
 */
public final class GuiTexture implements AutoCloseable {
    private final DynamicTexture texture;

    private GuiTexture(DynamicTexture texture) {
        this.texture = texture;
    }

    /** Goruntunun kopyasini dokuya yukler; goruntu cagirana kalir (kapatmak ona dusar). */
    public static GuiTexture of(String name, NativeImage image) {
        NativeImage copy = new NativeImage(image.getWidth(), image.getHeight(), false);
        copy.copyFrom(image);
        return new GuiTexture(new DynamicTexture(() -> name, copy));
    }

    public static NativeImage newImage(int width, int height) {
        return new NativeImage(width, height, false);
    }

    public static int getArgb(NativeImage image, int x, int y) {
        return image.getPixel(x, y);
    }

    public static void setArgb(NativeImage image, int x, int y, int argb) {
        image.setPixel(x, y, argb);
    }

    /** Dokunun tamamini (x0,y0)-(x1,y1) dikdortgenine cizer. */
    public void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.blit(texture.getTextureView(), texture.getSampler(), x0, y0, x1, y1, 0, 1, 0, 1);
    }

    @Override
    public void close() {
        texture.close();
    }
}
