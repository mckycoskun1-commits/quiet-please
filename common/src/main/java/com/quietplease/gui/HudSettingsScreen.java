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

/**
 * Oyun ekranindaki sarki gostergesinin ayarlari. Sarki bildirimi ayarlariyla ayni sekilde calisir: ornek gosterge
 * ekranda; tiklayinca secilir, govdesinden surukleyince tasinir, sol ust kosedeki tutamaktan buyur/kuculur,
 * sag ust kosedeki renk dugmesi renk carkini acar.
 */
public class HudSettingsScreen extends Screen {

    private static final int BUTTON_W = 150;
    private static final int HANDLE = 7;
    private static final int COLOR_BUTTON = 12;

    private enum Drag { NONE, MOVE, RESIZE }

    @Nullable
    private final Screen parent;
    @Nullable
    private ColorPicker picker;
    @Nullable
    private Btn colorButton;
    private boolean pickerFromButton;
    private boolean selected;
    private Drag drag = Drag.NONE;
    private double grabX;
    private double grabY;
    private double resizeStartX;
    private int resizeStartScale;
    private int resizeStartW;
    private int anchorRight;
    private int anchorBottom;

    public HudSettingsScreen(@Nullable Screen parent) {
        super(Lang.tr("hud.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (picker == null) picker = new ColorPicker(font);
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        int row = height < 250 ? 22 : 24;
        int y = height < 250 ? 30 : 36;

        // Yer ve boyut yazinin kendisinden de (surukle, kose tutamagi) degisir; dugmeler hizli secim icin
        addRenderableWidget(CycleButton.<ModOptions.PopupPosition>builder(ModOptions.PopupPosition::displayName).withInitialValue(ModOptions.hudPosition)
                .withValues(ModOptions.PopupPosition.values())
                .withTooltip(v -> Tooltip.lines(Lang.tr("hud.position.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("popup.position"), (b, v) -> {
                    ModOptions.hudPosition = v;
                    ModOptions.hudOffsetX = 0;
                    ModOptions.hudOffsetY = 0;
                }));
        addRenderableWidget(new IntSlider(right, y, BUTTON_W, ModOptions.POPUP_SCALE_MIN, ModOptions.POPUP_SCALE_MAX, 5, ModOptions.hudScale,
                v -> Lang.tr("popup.scale", v + "%"), v -> ModOptions.hudScale = v));
        y += row;
        addRenderableWidget(CycleButton.<ModOptions.PopupBackground>builder(ModOptions.PopupBackground::displayName).withInitialValue(ModOptions.hudBackground)
                .withValues(ModOptions.PopupBackground.values())
                .create(left, y, BUTTON_W, 20, Lang.tr("popup.background"), (b, v) -> ModOptions.hudBackground = v));
        addRenderableWidget(toggle(right, y, "popup.show_mod", ModOptions.hudShowMod, v -> ModOptions.hudShowMod = v));
        y += row;
        addRenderableWidget(CycleButton.onOffBuilder(ModOptions.hudShowIdle)
                .withTooltip(v -> Tooltip.lines(Lang.tr("hud.show_idle.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("hud.show_idle"), (b, v) -> ModOptions.hudShowIdle = v));
        colorButton = addRenderableWidget(Btn.builder(Lang.tr("settings.now_playing_color"), b -> toggleColorsFromButton())
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("hud.color.tooltip")))
                .build());

        addRenderableWidget(Btn.builder(Lang.tr("popup.reset"), b -> {
                    ModOptions.resetHud();
                    if (picker.isOpen()) picker.setColor(ModOptions.hudColor);
                    init(minecraft, width, height);
                })
                .bounds(left, height - 28, BUTTON_W, 20).build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(right, height - 28, BUTTON_W, 20).build());

        addWidget(picker.hexBox());
        layoutPicker();
    }

    private static CycleButton<Boolean> toggle(int x, int y, String key, boolean value, Consumer<Boolean> onChange) {
        return CycleButton.onOffBuilder(value).create(x, y, BUTTON_W, 20, Lang.tr(key), (b, v) -> onChange.accept(v));
    }

    // ---------------------------------------------------------------- yerlesim

    private int[] bounds() {
        return HudIndicator.previewBounds(width, height);
    }

    private void toggleColorsFromButton() {
        if (picker.isOpen() && pickerFromButton) {
            picker.close();
            return;
        }
        pickerFromButton = true;
        layoutPicker();
        picker.open(ModOptions.hudColor, rgb -> ModOptions.hudColor = rgb);
    }

    /** Renk paneli gostergenin altinda; altta yer yoksa ustunde. Ekrandan tasmaz. */
    private void layoutPicker() {
        if (picker == null) return;
        if (pickerFromButton && colorButton != null) {
            int px = net.minecraft.util.Mth.clamp(colorButton.getX() + colorButton.getWidth() - ColorPicker.WIDTH, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
            int py = colorButton.getY() + colorButton.getHeight() + 4;
            if (py + ColorPicker.HEIGHT > height - 2) py = Math.max(2, colorButton.getY() - ColorPicker.HEIGHT - 4);
            picker.setPosition(px, py);
            return;
        }
        int[] b = bounds();
        boolean right = b[0] + b[2] / 2 >= width / 2;
        int px = right ? b[0] + b[2] - ColorPicker.WIDTH : b[0];
        px = net.minecraft.util.Mth.clamp(px, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
        int py = b[1] + b[3] + 8;
        if (py + ColorPicker.HEIGHT > height - 2) py = b[1] - ColorPicker.HEIGHT - 8;
        py = net.minecraft.util.Mth.clamp(py, 2, Math.max(2, height - ColorPicker.HEIGHT - 2));
        picker.setPosition(px, py);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean overPreview(double mx, double my) {
        int[] b = bounds();
        return inside(mx, my, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4);
    }

    private int[] handleRect() {
        int[] b = bounds();
        int x = net.minecraft.util.Mth.clamp(b[0] - 2 - HANDLE / 2, 1, Math.max(1, width - HANDLE - 1));
        int y = net.minecraft.util.Mth.clamp(b[1] - 2 - HANDLE / 2, 1, Math.max(1, height - HANDLE - 1));
        return new int[] {x, y, HANDLE, HANDLE};
    }

    private int[] colorButtonRect() {
        int[] b = bounds();
        int x = net.minecraft.util.Mth.clamp(b[0] + b[2] + 2 - COLOR_BUTTON / 2 - 1, 1, Math.max(1, width - COLOR_BUTTON - 1));
        int y = net.minecraft.util.Mth.clamp(b[1] - 2 - COLOR_BUTTON / 2, 1, Math.max(1, height - COLOR_BUTTON - 1));
        return new int[] {x, y, COLOR_BUTTON, COLOR_BUTTON};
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
            if (picker.contains(mx, my)) return super.mouseClicked(mouseX, mouseY, button);
        }
        if (selected) {
            int[] h = handleRect();
            if (inside(mx, my, h[0] - 1, h[1] - 1, h[2] + 2, h[3] + 2)) {
                int[] b = bounds();
                drag = Drag.RESIZE;
                resizeStartX = mx;
                resizeStartScale = ModOptions.hudScale;
                resizeStartW = Math.max(1, b[2]);
                anchorRight = b[0] + b[2];
                anchorBottom = b[1] + b[3];
                return true;
            }
            int[] c = colorButtonRect();
            if (inside(mx, my, c[0], c[1], c[2], c[3])) {
                if (picker.isOpen()) picker.close();
                else {
                    pickerFromButton = false;
                    layoutPicker();
                    picker.open(ModOptions.hudColor, rgb -> ModOptions.hudColor = rgb);
                }
                return true;
            }
        }
        // Secili degilken ornegin altinda kalan dugmeler (ornegin Bitti) once tiklanir
        if (!selected && getChildAt(mx, my).isPresent() && super.mouseClicked(mouseX, mouseY, button)) return true;
        if (overPreview(mx, my)) {
            int[] b = bounds();
            selected = true;
            drag = Drag.MOVE;
            grabX = mx - b[0];
            grabY = my - b[1];
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        selected = false;
        picker.close();
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (picker.mouseDragged(mouseX, mouseY)) return true;
        switch (drag) {
            case MOVE -> {
                HudIndicator.placeAt((int) Math.round(mouseX - grabX), (int) Math.round(mouseY - grabY), width, height);
                return true;
            }
            case RESIZE -> {
                double grow = resizeStartX - mouseX;
                double scaled = resizeStartScale * (resizeStartW + grow) / resizeStartW;
                int scale = (int) Math.round(scaled / 5) * 5;
                ModOptions.hudScale = net.minecraft.util.Mth.clamp(scale, ModOptions.POPUP_SCALE_MIN, ModOptions.POPUP_SCALE_MAX);
                int[] b = bounds();
                HudIndicator.placeAt(anchorRight - b[2], anchorBottom - b[3], width, height);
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
            init(minecraft, width, height);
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
            picker.hideCovered(children(), null, pickerFromButton ? colorButton : null);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        var lines = font.split(Lang.tr("hud.drag_hint"), width - 20);
        int hintY = height - 42 - (lines.size() - 1) * (font.lineHeight + 1);
        for (var line : lines) {
            g.drawCenteredString(font, line, width / 2, hintY, 0xFF9A8C78);
            hintY += font.lineHeight + 1;
        }

        boolean hover = drag == Drag.NONE && overPreview(mouseX, mouseY);
        if (colorButton != null && colorButton.visible) QuietPleaseSettingsScreen.swatch(g, colorButton, ModOptions.hudColor);
        HudIndicator.renderPreview(g, selected || drag != Drag.NONE || hover);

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
            int[] b = bounds();
            String label = ModOptions.hudScale + "%";
            int ly = b[1] + b[3] + 4 + 9 < height ? b[1] + b[3] + 4 : Math.max(2, b[1] - 14);
            g.fill(b[0] - 1, ly - 1, b[0] + font.width(label) + 2, ly + 9, 0xC0000000);
            g.drawString(font, label, b[0] + 1, ly, 0xFFFFFFFF, false);
        }

        if (picker.isOpen()) {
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
