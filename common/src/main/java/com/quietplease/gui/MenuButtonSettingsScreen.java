package com.quietplease.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicSettings;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;

/**
 * ESC ve Ayarlar menusundeki ♪ Quiet Please dugmesinin ayarlari: kose, yanindaki calan sarki yazisi, yazida mod adi
 * ve yazi rengi (renk carki). Ustte menudeki gibi canli bir ornek durur.
 */
public class MenuButtonSettingsScreen extends Screen {

    private static final int BUTTON_W = 150;
    private static final int SAMPLE_H = 18;

    @Nullable
    private final Screen parent;
    @Nullable
    private ColorPicker picker;
    @Nullable
    private Btn colorButton;
    private int sampleY;

    public MenuButtonSettingsScreen(@Nullable Screen parent) {
        super(Lang.tr("menu.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (picker == null) picker = new ColorPicker(font);
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        int row = height < 250 ? 22 : 24;
        sampleY = height < 250 ? 28 : 34;
        int y = sampleY + SAMPLE_H + (height < 250 ? 10 : 14);

        addRenderableWidget(CycleButton.<ModOptions.MenuCorner>builder(ModOptions.MenuCorner::displayName).withInitialValue(ModOptions.menuCorner)
                .withValues(ModOptions.MenuCorner.values())
                .withTooltip(v -> Tooltip.lines(Lang.tr("settings.menu_corner.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("settings.menu_corner"), (b, v) -> ModOptions.menuCorner = v));
        addRenderableWidget(toggle(right, y, "settings.now_playing_text", ModOptions.nowPlayingText, v -> ModOptions.nowPlayingText = v));
        y += row;
        addRenderableWidget(toggle(left, y, "settings.now_playing_mod", ModOptions.nowPlayingShowMod, v -> ModOptions.nowPlayingShowMod = v));
        colorButton = addRenderableWidget(Btn.builder(Lang.tr("settings.now_playing_color"), b -> toggleColors())
                .bounds(right, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("settings.now_playing_color.tooltip")))
                .build());

        addRenderableWidget(Btn.builder(Lang.tr("popup.reset"), b -> {
                    ModOptions.resetMenu();
                    if (picker.isOpen()) picker.setColor(ModOptions.nowPlayingColor);
                    init(minecraft, width, height);
                })
                .bounds(left, height - 28, BUTTON_W, 20).build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(right, height - 28, BUTTON_W, 20).build());

        addWidget(picker.hexBox());
        layoutPicker();
    }

    private CycleButton<Boolean> toggle(int x, int y, String key, boolean value, Consumer<Boolean> onChange) {
        return CycleButton.onOffBuilder(value)
                .withTooltip(v -> Tooltip.lines(Lang.tr(key + ".tooltip")))
                .create(x, y, BUTTON_W, 20, Lang.tr(key), (b, v) -> onChange.accept(v));
    }

    private void toggleColors() {
        if (picker.isOpen()) {
            picker.close();
            return;
        }
        layoutPicker();
        picker.open(ModOptions.nowPlayingColor, rgb -> ModOptions.nowPlayingColor = rgb);
    }

    /** Renk paneli "Yazi rengi" dugmesinin altinda, sag kenari dugmeyle hizali. */
    private void layoutPicker() {
        if (picker == null || colorButton == null) return;
        int px = net.minecraft.util.Mth.clamp(colorButton.getX() + colorButton.getWidth() - ColorPicker.WIDTH, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
        int py = colorButton.getY() + colorButton.getHeight() + 4;
        if (py + ColorPicker.HEIGHT > height - 2) py = Math.max(2, colorButton.getY() - ColorPicker.HEIGHT - 4);
        picker.setPosition(px, py);
    }

    // ---------------------------------------------------------------- ornek

    private int sampleButtonWidth() {
        return font.width(Lang.tr("options.button")) + 8;
    }

    /** Menudeki gibi: kucuk "♪ Quiet Please" dugmesi ve yaninda secilen renkte calan sarki yazisi. */
    private void renderSample(GuiGraphics g) {
        int bw = sampleButtonWidth();
        boolean text = ModOptions.nowPlayingText;
        int textW = text ? 4 + font.width(MenuButton.sampleText()) : 0;
        int w = Math.min(width - 4, 4 + bw + textW + 4);
        int x = (width - w) / 2;
        g.fill(x, sampleY, x + w, sampleY + SAMPLE_H, 0x40000000);
        int bx = x + 4;
        int by = sampleY + 2;
        g.fill(bx, by, bx + bw, by + 14, 0xFF000000);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 13, 0xFF6F6F6F);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0xFFA8A8A8);
        g.drawString(font, Lang.tr("options.button"), bx + 4, by + 3, 0xFFFFFFFF, true);
        if (text) g.drawString(font, MenuButton.sampleText(), bx + bw + 4, by + 3, 0xFF000000 | ModOptions.nowPlayingColor, true);
    }

    // ---------------------------------------------------------------- fare ve klavye

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker != null && picker.isOpen()) {
            layoutPicker();
            if (picker.mouseClicked(mouseX, mouseY)) return true;
            if (picker.contains(mouseX, mouseY)) return super.mouseClicked(mouseX, mouseY, button); // hex alani
            boolean onToggle = colorButton != null && colorButton.isMouseOver(mouseX, mouseY);
            if (!onToggle) picker.close();
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (picker != null && picker.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker != null && picker.mouseReleased()) return true;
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
        if (picker != null) {
            if (picker.isOpen()) layoutPicker();
            picker.hideCovered(children(), null, colorButton);
        }
        renderBackground(pose);
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        renderSample(g);
        if (colorButton != null) QuietPleaseSettingsScreen.swatch(g, colorButton, ModOptions.nowPlayingColor);
        if (picker != null && picker.isOpen()) picker.render(g);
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
