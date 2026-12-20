package com.quietplease.gui;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.IntConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Renk secici: renk carki (aci = ton, merkeze uzaklik = doygunluk), yaninda karartma (parlaklik) cubugu ve hex kod
 * alani. Cok hafif bir arka plan uzerinde durur. Cark ile kod iki yonlu bagli: carkta secilen renk koda, yazilan kod
 * carka hemen yansir. Bir widget degildir: ekran cizer ve fare olaylarini buraya iletir; hex alani ekrana
 * {@code addWidget} ile eklenir ki odak ve klavye ekranin kendi yolundan gelsin.
 */
public final class ColorPicker {

    public static final int WHEEL = 72;
    private static final int BAR_W = 8;
    private static final int GAP = 5;
    private static final int PAD = 4;
    private static final int HEX_W = 58;
    private static final int HEX_H = 16;
    public static final int WIDTH = PAD + WHEEL + GAP + BAR_W + GAP + HEX_W + PAD;
    public static final int HEIGHT = PAD + WHEEL + PAD;
    private static final int BACKGROUND = 0x40000000;
    private static final int TEXT = 0xFFE0E0E0;
    private static final int BAD = 0xFFFF6666;
    /** Cark dokusunun piksel boyu; ekranda WHEEL GUI pikseline olceklenir, yuksek GUI olceginde de puruzsuz kalir. */
    private static final int TEX = 144;

    private final EditBox hex;
    private int x;
    private int y;
    private float hue;
    private float sat;
    private float val = 1;
    private IntConsumer onChange = c -> {};
    private boolean open;
    /** 0 = yok, 1 = cark, 2 = cubuk */
    private int dragging;
    private boolean syncing;
    @Nullable
    private GuiTexture wheel;
    private float wheelVal = -1;

    public ColorPicker(Font font) {
        hex = new EditBox(font, 0, 0, HEX_W, HEX_H, Component.literal("#RRGGBB"));
        hex.setMaxLength(7);
        hex.setResponder(this::typed);
        hex.setVisible(false);
    }

    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> hidden = new java.util.ArrayList<>();

    /**
     * Panel acikken altinda kalan dugmeleri gizler (yazilari yari saydam panelin arkasindan okunmasin), kapaninca geri
     * acar. Ekranin her ciziminden once cagrilir. {@code extra}: panelle birlikte ortulen ek alan (x0, y0, x1, y1) ya da
     * null; {@code keep}: ortulse de gorunur kalacak dugme ya da null.
     */
    public void hideCovered(java.util.List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children,
            @Nullable int[] extra, @Nullable Object keep) {
        for (var w : hidden) w.visible = true;
        hidden.clear();
        if (!open) return;
        int x0 = x;
        int y0 = y;
        int x1 = x + WIDTH;
        int y1 = y + HEIGHT;
        if (extra != null) {
            x0 = Math.min(x0, extra[0]);
            y0 = Math.min(y0, extra[1]);
            x1 = Math.max(x1, extra[2]);
            y1 = Math.max(y1, extra[3]);
        }
        for (var child : children) {
            if (!(child instanceof net.minecraft.client.gui.components.AbstractWidget w) || !w.visible || w == hex || w == keep) continue;
            if (w.getX() < x1 && x0 < w.getX() + w.getWidth() && w.getY() < y1 && y0 < w.getY() + w.getHeight()) {
                w.visible = false;
                hidden.add(w);
            }
        }
    }

    public EditBox hexBox() {
        return hex;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public boolean isOpen() {
        return open;
    }

    public void open(int rgb, IntConsumer onChange) {
        this.onChange = onChange;
        setColor(rgb);
        open = true;
        hex.setVisible(true);
    }

    /** Hangi rengin duzenlendigi degisince (ornegin sarki adi yerine mod adi): carki ve kodu o renge getirir. */
    public void setColor(int rgb) {
        float[] hsv = ColorMath.rgbToHsv(rgb);
        hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];
        syncText(rgb);
    }

    public void close() {
        open = false;
        dragging = 0;
        hex.setFocused(false);
        hex.setVisible(false);
    }

    /** Ekran kapaninca: GPU dokusunu birakir. */
    public void dispose() {
        close();
        if (wheel != null) {
            wheel.close();
            wheel = null;
        }
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
        hex.setX(barX() + BAR_W + GAP);
        hex.setY(y + PAD);
    }

    private int wheelX() {
        return x + PAD;
    }

    private int wheelY() {
        return y + PAD;
    }

    private int barX() {
        return wheelX() + WHEEL + GAP;
    }

    public boolean contains(double mx, double my) {
        return open && mx >= x && mx < x + WIDTH && my >= y && my < y + HEIGHT;
    }

    /**
     * @return true: tiklama carkta, cubukta ya da panelin bos yerinde (yutuldu). false: panelin disinda ya da hex
     * alaninda; ekranin kendi tiklama yolu devam etmeli.
     */
    public boolean mouseClicked(double mx, double my) {
        if (!contains(mx, my)) return false;
        if (hex.isMouseOver(mx, my)) return false;
        hex.setFocused(false);
        double cx = wheelX() + WHEEL / 2.0;
        double cy = wheelY() + WHEEL / 2.0;
        if (Math.hypot(mx - cx, my - cy) <= WHEEL / 2.0 + 1) {
            dragging = 1;
            pickWheel(mx, my);
        } else if (mx >= barX() - 2 && mx < barX() + BAR_W + 2 && my >= wheelY() - 2 && my < wheelY() + WHEEL + 2) {
            dragging = 2;
            pickBar(my);
        }
        return true;
    }

    public boolean mouseDragged(double mx, double my) {
        if (dragging == 1) pickWheel(mx, my);
        else if (dragging == 2) pickBar(my);
        return dragging != 0;
    }

    public boolean mouseReleased() {
        boolean was = dragging != 0;
        dragging = 0;
        return was;
    }

    private void pickWheel(double mx, double my) {
        double dx = mx - (wheelX() + WHEEL / 2.0);
        double dy = my - (wheelY() + WHEEL / 2.0);
        double h = Math.toDegrees(Math.atan2(dy, dx));
        hue = (float) (h < 0 ? h + 360 : h);
        sat = (float) Math.min(1, Math.hypot(dx, dy) / (WHEEL / 2.0));
        emit();
    }

    private void pickBar(double my) {
        val = (float) net.minecraft.util.Mth.clamp(1 - (my - wheelY()) / (WHEEL - 1), 0, 1);
        emit();
    }

    private void emit() {
        int rgb = ColorMath.hsvToRgb(hue, sat, val);
        syncText(rgb);
        onChange.accept(rgb);
    }

    private void syncText(int rgb) {
        syncing = true;
        hex.setValue(ColorMath.toHex(rgb));
        hex.setTextColor(TEXT);
        syncing = false;
    }

    private void typed(String text) {
        if (syncing) return;
        int rgb = ColorMath.parseHex(text);
        if (rgb < 0) {
            hex.setTextColor(BAD);
            return;
        }
        hex.setTextColor(TEXT);
        float[] hsv = ColorMath.rgbToHsv(rgb);
        hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];
        onChange.accept(rgb);
    }

    public void render(GuiGraphics g) {
        if (!open) return;
        // 1.21.1: alttaki esya ve yazilar daha yuksek derinlikte; panel onlarin ustunde kalsin
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + WIDTH, y + HEIGHT, BACKGROUND);

        ensureWheel();
        if (wheel != null) {
            wheel.draw(g, wheelX(), wheelY(), wheelX() + WHEEL, wheelY() + WHEEL);
        }
        double a = Math.toRadians(hue);
        int mx = (int) Math.round(wheelX() + WHEEL / 2.0 + Math.cos(a) * sat * (WHEEL / 2.0 - 1));
        int my = (int) Math.round(wheelY() + WHEEL / 2.0 + Math.sin(a) * sat * (WHEEL / 2.0 - 1));
        g.renderOutline(mx - 2, my - 2, 5, 5, val > 0.55F ? 0xFF000000 : 0xFFFFFFFF);

        int bx = barX();
        int by = wheelY();
        g.fillGradient(bx, by, bx + BAR_W, by + WHEEL, 0xFF000000 | ColorMath.hsvToRgb(hue, sat, 1), 0xFF000000);
        g.renderOutline(bx - 1, by - 1, BAR_W + 2, WHEEL + 2, 0xFF000000);
        int knob = by + Math.round((1 - val) * (WHEEL - 1));
        g.fill(bx - 2, knob - 1, bx + BAR_W + 2, knob + 2, 0xFF000000);
        g.fill(bx - 1, knob, bx + BAR_W + 1, knob + 1, 0xFFFFFFFF);

        hex.render(g, -1, -1, 0);
        g.pose().popPose();
    }

    /** Cark dokusu sadece parlaklik degisince yeniden uretilir (ton ve doygunluk dokuda sabit). */
    private void ensureWheel() {
        if (wheel != null && Math.abs(wheelVal - val) < 0.004F) return;
        if (wheel != null) {
            wheel.close();
            wheel = null;
        }
        float half = TEX / 2F;
        try (NativeImage image = GuiTexture.newImage(TEX, TEX)) {
            for (int py = 0; py < TEX; py++) {
                for (int px = 0; px < TEX; px++) {
                    float dx = px + 0.5F - half;
                    float dy = py + 0.5F - half;
                    float d = (float) Math.hypot(dx, dy) / half;
                    // Kenarda bir piksellik yumusak gecis (testere disi olmasin)
                    float alpha = net.minecraft.util.Mth.clamp((1 - d) * half + 0.5F, 0, 1);
                    if (alpha <= 0) {
                        GuiTexture.setArgb(image, px, py, 0);
                        continue;
                    }
                    float h = (float) Math.toDegrees(Math.atan2(dy, dx));
                    int rgb = ColorMath.hsvToRgb(h < 0 ? h + 360 : h, Math.min(1, d), val);
                    GuiTexture.setArgb(image, px, py, Math.round(alpha * 255) << 24 | rgb);
                }
            }
            wheel = GuiTexture.of("quietplease color wheel", image);
            wheelVal = val;
        } catch (RuntimeException e) {
            com.quietplease.QuietPlease.LOGGER.warn("Renk carki dokusu olusturulamadi", e);
            wheel = null;
            wheelVal = val;
        }
    }
}
