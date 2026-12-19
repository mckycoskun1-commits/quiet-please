package com.quietplease.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Renk carki ve kendi resimler icin GUI dokusu. Minecraft surumleri arasinda doku ve piksel API'si degistigi icin
 * surume ozel kisim sadece bu dosyadadir (Minecraft 1.19.2: kayitli DynamicTexture, piksel ABGR, PoseStack ile cizim).
 */
public final class GuiTexture implements AutoCloseable {
    private static int counter;

    private final ResourceLocation id;
    private final int width;
    private final int height;

    private GuiTexture(ResourceLocation id, int width, int height) {
        this.id = id;
        this.width = width;
        this.height = height;
    }

    /** Goruntunun kopyasini dokuya yukler; goruntu cagirana kalir (kapatmak ona dusar). */
    public static GuiTexture of(String name, NativeImage image) {
        NativeImage copy = new NativeImage(image.getWidth(), image.getHeight(), false);
        copy.copyFrom(image);
        ResourceLocation id = new ResourceLocation("quietplease", "dynamic/texture_" + counter++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(copy));
        return new GuiTexture(id, image.getWidth(), image.getHeight());
    }

    public static NativeImage newImage(int width, int height) {
        return new NativeImage(width, height, false);
    }

    /** NativeImage burada ABGR tutar; disariya ARGB verilir. */
    public static int getArgb(NativeImage image, int x, int y) {
        return swapRedBlue(image.getPixelRGBA(x, y));
    }

    public static void setArgb(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, swapRedBlue(argb));
    }

    private static int swapRedBlue(int c) {
        return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
    }

    /** Dokunun tamamini (x0,y0)-(x1,y1) dikdortgenine cizer. */
    public void draw(GuiGraphics g, int x0, int y0, int x1, int y1) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, id);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GuiComponent.blit(g.pose(), x0, y0, x1 - x0, y1 - y0, 0, 0, width, height, width, height);
        RenderSystem.disableBlend();
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
