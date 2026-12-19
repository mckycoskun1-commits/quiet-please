package com.quietplease.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.platform.InputConstants;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicSettings;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Sarki bildirimi ayarlari. Ornek kart ekranda dogrudan duzenlenir:
 * karta tiklayinca secilir (beyaz cerceve); govdesinden surukleyince tasinir, sol ust kosedeki tutamaktan
 * surukleyince buyur/kuculur (sag alt kose sabit), sag ust kosedeki renk dugmesi renk panelini acar.
 * Panel acikken karttaki sarki adina ya da mod adina tiklamak hangi yazinin boyanacagini secer.
 */
public class SongPopupSettingsScreen extends Screen {

    private static final int BUTTON_W = 150;
    private static final int FULL_W = BUTTON_W * 2 + 8;
    private static final int HANDLE = 7;
    private static final int COLOR_BUTTON = 12;

    private enum Drag { NONE, MOVE, RESIZE }

    @Nullable
    private final Screen parent;
    @Nullable
    private ColorPicker picker;
    private boolean selected;
    private final int[] headerY = {-1, -1, -1};
    /** 0 = sarki adi, 1 = mod adi */
    private int target;
    private Drag drag = Drag.NONE;
    private double grabX;
    private double grabY;
    private double resizeStartX;
    private int resizeStartScale;
    private int resizeStartW;
    private int anchorRight;
    private int anchorBottom;

    public SongPopupSettingsScreen(@Nullable Screen parent) {
        super(Lang.tr("popup.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (picker == null) picker = new ColorPicker(font);
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        boolean compact = height < 270;
        int row = compact ? 22 : 24;
        int header = compact ? SectionHeader.HEIGHT_COMPACT : SectionHeader.HEIGHT;
        int y = compact ? 28 : 32;

        // Konum ve boyut
        headerY[0] = y;
        y += header;
        addRenderableWidget(CycleButton.<ModOptions.PopupPosition>builder(ModOptions.PopupPosition::displayName).withInitialValue(ModOptions.popupPosition)
                .withValues(ModOptions.PopupPosition.values())
                .withTooltip(v -> Tooltip.lines(Lang.tr("settings.popup_position.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("popup.position"), (b, v) -> {
                    ModOptions.popupPosition = v;
                    SongPopup.replayPreview();
                }));
        addRenderableWidget(new IntSlider(right, y, BUTTON_W, ModOptions.POPUP_SCALE_MIN, ModOptions.POPUP_SCALE_MAX, 5, ModOptions.popupScale,
                v -> Lang.tr("popup.scale", v + "%"), v -> ModOptions.popupScale = v));
        y += row;
        addRenderableWidget(new IntSlider(left, y, BUTTON_W, 0, ModOptions.POPUP_OFFSET_X_MAX, 2, ModOptions.popupOffsetX,
                v -> Lang.tr("popup.offset_x", v), v -> ModOptions.popupOffsetX = v))
                .setTooltip(Tooltip.create(Lang.tr("popup.offset_x.tooltip")));
        addRenderableWidget(new IntSlider(right, y, BUTTON_W, -ModOptions.POPUP_OFFSET_Y_MAX, ModOptions.POPUP_OFFSET_Y_MAX, 2, ModOptions.popupOffsetY,
                v -> Lang.tr("popup.offset_y", v > 0 ? "+" + v : String.valueOf(v)), v -> ModOptions.popupOffsetY = v))
                .setTooltip(Tooltip.create(Lang.tr("popup.offset_y.tooltip")));
        y += row;

        // Gorunum
        headerY[1] = y + 2;
        y += header + 2;
        addRenderableWidget(cycle(ModOptions.PopupBackground.values(), ModOptions.popupBackground, ModOptions.PopupBackground::displayName,
                left, y, "popup.background", v -> ModOptions.popupBackground = v));
        addRenderableWidget(new IntSlider(right, y, BUTTON_W, ModOptions.POPUP_DURATION_MIN, ModOptions.POPUP_DURATION_MAX, 1, ModOptions.popupDuration,
                v -> Lang.tr("popup.duration", v + " s"), v -> ModOptions.popupDuration = v))
                .setTooltip(Tooltip.create(Lang.tr("popup.duration.tooltip")));
        y += row;
        addRenderableWidget(cycle(ModOptions.TextStyle.values(), ModOptions.popupTextStyle, ModOptions.TextStyle::displayName,
                left, y, "popup.style", v -> ModOptions.popupTextStyle = v));
        addRenderableWidget(toggle(right, y, "popup.shadow", ModOptions.popupShadow, v -> ModOptions.popupShadow = v));
        y += row;
        addRenderableWidget(toggle(left, y, "popup.show_mod", ModOptions.popupShowMod, v -> {
            ModOptions.popupShowMod = v;
            if (!v && target == 1) selectTarget(0);
        }));
        addRenderableWidget(toggle(right, y, "popup.equalizer", ModOptions.popupEqualizer, v -> ModOptions.popupEqualizer = v));
        y += row;

        // Gorsel: Kapali / Sarkinin kendi gorseli / Tek gorsel; secici sadece tek gorselde
        headerY[2] = y + 2;
        y += header + 2;
        Btn chooseIcon = Btn.builder(Lang.tr("popup.icon_choose"), b -> minecraft.setScreen(IconPickerScreen.forPopup(this)))
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("popup.icon_choose.tooltip")))
                .build();
        chooseIcon.active = ModOptions.popupShowIcon && ModOptions.popupIconSingle;
        int iconMode = !ModOptions.popupShowIcon ? 0 : ModOptions.popupIconSingle ? 2 : 1;
        addRenderableWidget(CycleButton.<Integer>builder((Integer v) -> v == 0 ? CommonComponents.OPTION_OFF
                        : Lang.tr(v == 2 ? "popup.icon_mode.single" : "popup.icon_mode.song")).withInitialValue(iconMode)
                .withValues(0, 1, 2)
                .withTooltip(v -> Tooltip.lines(Lang.tr("popup.icon_mode.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("popup.icon_mode"), (b, v) -> {
                    ModOptions.popupShowIcon = v != 0;
                    if (v != 0) ModOptions.popupIconSingle = v == 2;
                    chooseIcon.active = v == 2;
                }));
        addRenderableWidget(chooseIcon);

        // Alt sira: sifirla, animasyonu oynat, bitti
        int third = (FULL_W - 8) / 3;
        addRenderableWidget(Btn.builder(Lang.tr("popup.reset"), b -> {
                    ModOptions.resetPopup();
                    SongPopup.replayPreview();
                    if (picker.isOpen()) picker.setColor(targetColor());
                    init(minecraft, width, height);
                })
                .bounds(left, height - 28, third, 20).build());
        addRenderableWidget(Btn.builder(Lang.tr("popup.replay"), b -> SongPopup.replayPreview())
                .bounds(left + third + 4, height - 28, third, 20)
                .tooltip(Tooltip.create(Lang.tr("popup.replay.tooltip")))
                .build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(left + FULL_W - third, height - 28, third, 20).build());

        // Hex alani: odak ve klavye ekranin kendi yolundan gelsin diye widget olarak eklenir, cizimi renk paneli yapar
        addWidget(picker.hexBox());
        layoutPicker();
    }

    private static <T> CycleButton<T> cycle(T[] values, T value, java.util.function.Function<T, Component> name,
            int x, int y, String key, Consumer<T> onChange) {
        return CycleButton.<T>builder(name)
                .withInitialValue(value)
                .withValues(values)
                .create(x, y, BUTTON_W, 20, Lang.tr(key), (b, v) -> onChange.accept(v));
    }

    private static CycleButton<Boolean> toggle(int x, int y, String key, boolean value, Consumer<Boolean> onChange) {
        return CycleButton.onOffBuilder(value).create(x, y, BUTTON_W, 20, Lang.tr(key), (b, v) -> onChange.accept(v));
    }

    // ---------------------------------------------------------------- renk

    private int targetColor() {
        return target == 1 ? ModOptions.popupModColor : ModOptions.popupTitleColor;
    }

    private void applyColor(int rgb) {
        if (target == 1) ModOptions.popupModColor = rgb;
        else ModOptions.popupTitleColor = rgb;
    }

    private void selectTarget(int which) {
        target = which;
        if (picker != null && picker.isOpen()) picker.setColor(targetColor());
    }

    /** Renk paneli kartin ustunde, sag kenari kartla hizali; ustte yer yoksa kartin altinda. Ekrandan tasmaz. */
    private void layoutPicker() {
        if (picker == null) return;
        int[] b = SongPopup.previewBounds(width, height);
        int px = net.minecraft.util.Mth.clamp(b[0] + b[2] - ColorPicker.WIDTH, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
        int py = b[1] - ColorPicker.HEIGHT - 8;
        if (py < 2) py = b[1] + b[3] + 8;
        py = net.minecraft.util.Mth.clamp(py, 2, Math.max(2, height - ColorPicker.HEIGHT - 2));
        picker.setPosition(px, py);
    }

    // ---------------------------------------------------------------- kart uzerindeki tutamaklar

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean overPreview(double mx, double my) {
        int[] b = SongPopup.previewBounds(width, height);
        return inside(mx, my, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4);
    }

    private int[] handleRect() {
        int[] b = SongPopup.previewBounds(width, height);
        int x = net.minecraft.util.Mth.clamp(b[0] - 2 - HANDLE / 2, 1, Math.max(1, width - HANDLE - 1));
        int y = net.minecraft.util.Mth.clamp(b[1] - 2 - HANDLE / 2, 1, Math.max(1, height - HANDLE - 1));
        return new int[] {x, y, HANDLE, HANDLE};
    }

    /** Kart ekranin kenarindayken de dugme tamamen gorunsun diye ekranin icine kistirilir. */
    private int[] colorButtonRect() {
        int[] b = SongPopup.previewBounds(width, height);
        int x = net.minecraft.util.Mth.clamp(b[0] + b[2] + 2 - COLOR_BUTTON / 2 - 1, 1, Math.max(1, width - COLOR_BUTTON - 1));
        int y = net.minecraft.util.Mth.clamp(b[1] - 2 - COLOR_BUTTON / 2, 1, Math.max(1, height - COLOR_BUTTON - 1));
        return new int[] {x, y, COLOR_BUTTON, COLOR_BUTTON};
    }

    private int textAt(double mx, double my) {
        for (int which = 0; which < 2; which++) {
            int[] t = SongPopup.previewTextBounds(which, width, height);
            if (t != null && inside(mx, my, t[0] - 1, t[1] - 1, t[2] + 2, t[3] + 2)) return which;
        }
        return -1;
    }

    private void toggleColors() {
        if (picker.isOpen()) {
            picker.close();
            return;
        }
        if (target == 1 && !ModOptions.popupShowMod) target = 0;
        layoutPicker();
        picker.open(targetColor(), this::applyColor);
    }

    // ---------------------------------------------------------------- fare ve klavye

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = mouseX;
        double my = mouseY;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(mouseX, mouseY, button);

        if (picker.isOpen()) {
            layoutPicker();
            if (picker.mouseClicked(mx, my)) return true;
            if (picker.contains(mx, my)) return super.mouseClicked(mouseX, mouseY, button); // hex alani
        }
        if (selected) {
            int[] h = handleRect();
            if (inside(mx, my, h[0] - 1, h[1] - 1, h[2] + 2, h[3] + 2)) {
                int[] b = SongPopup.previewBounds(width, height);
                drag = Drag.RESIZE;
                resizeStartX = mx;
                resizeStartScale = ModOptions.popupScale;
                resizeStartW = Math.max(1, b[2]);
                anchorRight = b[0] + b[2];
                anchorBottom = b[1] + b[3];
                SongPopup.finishPreviewAnimation();
                return true;
            }
            int[] c = colorButtonRect();
            if (inside(mx, my, c[0], c[1], c[2], c[3])) {
                toggleColors();
                return true;
            }
        }
        // Secili degilken ornegin altinda kalan dugmeler (ornegin Bitti) once tiklanir
        if (!selected && getChildAt(mx, my).isPresent() && super.mouseClicked(mouseX, mouseY, button)) return true;
        if (overPreview(mx, my)) {
            if (picker.isOpen()) {
                int which = textAt(mx, my);
                if (which >= 0) selectTarget(which);
            }
            int[] b = SongPopup.previewBounds(width, height);
            selected = true;
            drag = Drag.MOVE;
            grabX = mx - b[0];
            grabY = my - b[1];
            SongPopup.finishPreviewAnimation();
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        // Bos bir yere tiklandi: secim ve renk paneli kapanir
        selected = false;
        picker.close();
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (picker.mouseDragged(mouseX, mouseY)) return true;
        switch (drag) {
            case MOVE -> {
                SongPopup.placeAt((int) Math.round(mouseX - grabX), (int) Math.round(mouseY - grabY), width, height);
                return true;
            }
            case RESIZE -> {
                // Sola cekmek buyutur; sag alt kose yerinde kalir
                double grow = resizeStartX - mouseX;
                double scaled = resizeStartScale * (resizeStartW + grow) / resizeStartW;
                int scale = (int) Math.round(scaled / 5) * 5;
                ModOptions.popupScale = net.minecraft.util.Mth.clamp(scale, ModOptions.POPUP_SCALE_MIN, ModOptions.POPUP_SCALE_MAX);
                int[] b = SongPopup.previewBounds(width, height);
                SongPopup.placeAt(anchorRight - b[2], anchorBottom - b[3], width, height);
                return true;
            }
            default -> {
                return super.mouseDragged(mouseX, mouseY, button, dx, dy);
            }
        }
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker.mouseReleased()) return true;
        if (drag != Drag.NONE) {
            drag = Drag.NONE;
            init(minecraft, width, height); // kaydiricilar yeni boyutu / yeri gostersin
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE && picker != null && picker.isOpen()) {
            picker.close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ---------------------------------------------------------------- cizim

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        if (picker != null) {
            if (picker.isOpen()) layoutPicker();
            picker.hideCovered(children(), null, null);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        int hl = width / 2 - BUTTON_W - 4;
        SectionHeader.draw(g, font, Lang.tr("popup.section.place"), hl, hl + FULL_W, headerY[0]);
        SectionHeader.draw(g, font, Lang.tr("popup.section.look"), hl, hl + FULL_W, headerY[1]);
        SectionHeader.draw(g, font, Lang.tr("popup.section.icon"), hl, hl + FULL_W, headerY[2]);
        Component hint = picker.isOpen() ? Lang.tr("popup.color_hint") : Lang.tr("popup.drag_hint");
        var lines = font.split(hint, width - 20);
        int hintY = height - 42 - (lines.size() - 1) * (font.lineHeight + 1);
        for (var line : lines) {
            g.drawCenteredString(font, line, width / 2, hintY, 0xFF9A8C78);
            hintY += font.lineHeight + 1;
        }

        boolean hover = drag == Drag.NONE && overPreview(mouseX, mouseY);
        SongPopup.renderPreview(g, selected || drag != Drag.NONE || hover);

        if (selected) {
            int[] h = handleRect();
            g.fill(h[0], h[1], h[0] + h[2], h[1] + h[3], 0xFF000000);
            g.fill(h[0] + 1, h[1] + 1, h[0] + h[2] - 1, h[1] + h[3] - 1, 0xFFFFFFFF);

            int[] c = colorButtonRect();
            boolean on = picker.isOpen();
            g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], on ? 0xFFFFFFFF : 0xFF000000);
            g.fill(c[0] + 1, c[1] + 1, c[0] + c[2] - 1, c[1] + c[3] - 1, on ? 0xFFA0A0A0 : 0xFF5B5B5B);
            int q = (c[2] - 4) / 2;
            int qx = c[0] + 2;
            int qy = c[1] + 2;
            g.fill(qx, qy, qx + q, qy + q, 0xFFFFC966);
            g.fill(qx + q, qy, qx + 2 * q, qy + q, 0xFFFF6666);
            g.fill(qx, qy + q, qx + q, qy + 2 * q, 0xFF7FB2FF);
            g.fill(qx + q, qy + q, qx + 2 * q, qy + 2 * q, 0xFF7EE08A);
        }

        if (drag == Drag.RESIZE) {
            int[] b = SongPopup.previewBounds(width, height);
            String label = ModOptions.popupScale + "%";
            int ly = Math.max(2, b[1] - 14);
            g.fill(b[0] - 1, ly - 1, b[0] + font.width(label) + 2, ly + 9, 0xC0000000);
            g.drawString(font, label, b[0] + 1, ly, 0xFFFFFFFF, false);
        }

        if (picker.isOpen()) {
            int[] t = SongPopup.previewTextBounds(target, width, height);
            if (t != null) g.fill(t[0], t[1] + t[3], t[0] + t[2], t[1] + t[3] + 1, 0xFFFFFFFF);
            layoutPicker();
            picker.render(g);
        }
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        if (picker != null) picker.dispose();
        MusicSettings.save();
    }
}
