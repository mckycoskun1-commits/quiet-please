package com.quietplease.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/**
 * Panel gorunumu: renk temasi, arka plan koyulugu ve satir boyu. Tema dugmesi butun temalari renkleriyle gosteren
 * kucuk bir liste acar (uzerine gelinen tema onizlemede gorunur); listenin sonundaki "Ozel" secilince cerceve, arka
 * plan, yazi ve baslik renkleri renk carkiyla ayarlanir. Altta panelin canli onizlemesi cizilir.
 */
public class PanelSettingsScreen extends Screen {

    private static final int BUTTON_W = 150;
    private static final int ENTRY_H = 14;

    /** Ozel temanin dort rengi: dil anahtari, okuma ve yazma. */
    private record CustomColor(String key, IntSupplier get, IntConsumer set) {}

    private static final List<CustomColor> CUSTOM_COLORS = List.of(
            new CustomColor("accent", () -> ModOptions.customAccent, v -> ModOptions.customAccent = v),
            new CustomColor("base", () -> ModOptions.customBase, v -> ModOptions.customBase = v),
            new CustomColor("text", () -> ModOptions.customText, v -> ModOptions.customText = v),
            new CustomColor("highlight", () -> ModOptions.customHighlight, v -> ModOptions.customHighlight = v));

    @Nullable
    private final Screen parent;
    @Nullable
    private ColorPicker picker;
    @Nullable
    private Btn themeButton;
    private final List<Btn> colorButtons = new ArrayList<>();
    private final List<AbstractWidget> hiddenByList = new ArrayList<>();
    private boolean listOpen;
    private int openColor = -1;
    private int top;
    private int row;

    public PanelSettingsScreen(@Nullable Screen parent) {
        super(Lang.tr("panel.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        PanelTheme.apply();
        if (picker == null) picker = new ColorPicker(font);
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        top = height < 250 ? 30 : 34;
        row = height < 250 ? 22 : 24;
        int y = top;

        themeButton = addRenderableWidget(Btn.builder(themeLabel(), b -> toggleList())
                .bounds(left, y, BUTTON_W, 20)
                .tooltip(Tooltip.create(Lang.tr("panel.theme.tooltip")))
                .build());
        addRenderableWidget(new IntSlider(right, y, BUTTON_W, ModOptions.PANEL_OPACITY_MIN, 100, 5, ModOptions.panelOpacity,
                v -> Lang.tr("panel.opacity", v + "%"), v -> {
                    ModOptions.panelOpacity = v;
                    PanelTheme.apply();
                })).setTooltip(Tooltip.create(Lang.tr("panel.opacity.tooltip")));
        y += row;
        addRenderableWidget(CycleButton.<Boolean>builder((Boolean v) -> Lang.tr(v ? "panel.rows.compact" : "panel.rows.normal")).withInitialValue(ModOptions.panelCompact)
                .withValues(false, true)
                .withTooltip(v -> Tooltip.lines(Lang.tr("panel.rows.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("panel.rows"), (b, v) -> ModOptions.panelCompact = v));
        addRenderableWidget(CycleButton.onOffBuilder(ModOptions.showAmbient)
                .withTooltip(v -> Tooltip.lines(Lang.tr("settings.show_ambient.tooltip")))
                .create(right, y, BUTTON_W, 20, Lang.tr("settings.show_ambient"), (b, v) -> ModOptions.showAmbient = v));

        colorButtons.clear();
        if (ModOptions.panelTheme == PanelTheme.CUSTOM) {
            y += row;
            int total = BUTTON_W * 2 + 8;
            int w = (total - 3 * 4) / 4;
            for (int i = 0; i < CUSTOM_COLORS.size(); i++) {
                int index = i;
                String key = "panel.custom." + CUSTOM_COLORS.get(i).key();
                int x = left + i * (w + 4);
                if (i == CUSTOM_COLORS.size() - 1) w = left + total - x;
                colorButtons.add(addRenderableWidget(Btn.builder(Lang.tr(key), b -> toggleColor(index))
                        .bounds(x, y, w, 20)
                        .tooltip(Tooltip.create(Lang.tr(key + ".tooltip")))
                        .build()));
            }
        } else {
            openColor = -1;
            picker.close();
        }

        addRenderableWidget(Btn.builder(Lang.tr("popup.reset"), b -> {
                    ModOptions.resetPanel();
                    PanelTheme.apply();
                    listOpen = false;
                    picker.close();
                    openColor = -1;
                    init(minecraft, width, height);
                })
                .bounds(left, height - 28, BUTTON_W, 20).build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(right, height - 28, BUTTON_W, 20).build());

        addWidget(picker.hexBox());
        layoutPicker();
    }

    private Component themeLabel() {
        return CommonComponents.optionNameValue(Lang.tr("panel.theme"), ModOptions.panelTheme.displayName());
    }

    // ---------------------------------------------------------------- tema listesi

    private void toggleList() {
        picker.close();
        openColor = -1;
        listOpen = !listOpen;
    }

    /** Liste tema dugmesinin hemen altinda; alta sigmazsa ustunde. x0, y0, genislik, yukseklik. */
    private int[] listRect() {
        int h = PanelTheme.values().length * ENTRY_H + 4;
        int x = themeButton.getX();
        int y = themeButton.getY() + themeButton.getHeight() + 2;
        if (y + h > height - 2) y = Math.max(2, themeButton.getY() - h - 2);
        return new int[] {x, y, themeButton.getWidth(), h};
    }

    /** Fare hangi temanin uzerinde; yoksa null. */
    @Nullable
    private PanelTheme themeAt(double mx, double my) {
        if (!listOpen || themeButton == null) return null;
        int[] r = listRect();
        if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] + 2 || my >= r[1] + r[3] - 2) return null;
        int i = (int) ((my - r[1] - 2) / ENTRY_H);
        PanelTheme[] all = PanelTheme.values();
        return i >= 0 && i < all.length ? all[i] : null;
    }

    private void choose(PanelTheme theme) {
        ModOptions.panelTheme = theme;
        listOpen = false;
        PanelTheme.apply();
        init(minecraft, width, height);
        if (theme == PanelTheme.CUSTOM && openColor < 0) toggleColor(0);
    }

    /** Liste acikken altinda kalan dugmeler gizlenir, kapaninca geri gelir. */
    private void hideUnderList() {
        for (AbstractWidget w : hiddenByList) w.visible = true;
        hiddenByList.clear();
        if (!listOpen || themeButton == null) return;
        int[] r = listRect();
        for (var child : children()) {
            if (!(child instanceof AbstractWidget w) || w == themeButton || !w.visible) continue;
            if (w.x < r[0] + r[2] && r[0] < w.x + w.getWidth() && w.y < r[1] + r[3] && r[1] < w.y + w.getHeight()) {
                w.visible = false;
                hiddenByList.add(w);
            }
        }
    }

    private void renderList(GuiGraphics g, @Nullable PanelTheme hovered) {
        int[] r = listRect();
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xFF101010);
        g.renderOutline(r[0], r[1], r[2], r[3], 0xFFA0A0A0);
        int y = r[1] + 2;
        for (PanelTheme t : PanelTheme.values()) {
            PanelTheme.Palette p = t.palette();
            if (t == hovered) g.fill(r[0] + 1, y, r[0] + r[2] - 1, y + ENTRY_H, 0x40FFFFFF);
            else if (t == ModOptions.panelTheme) g.fill(r[0] + 1, y, r[0] + r[2] - 1, y + ENTRY_H, 0x20FFFFFF);
            int sx = r[0] + 4;
            int sy = y + 3;
            int[] colors = {p.accent(), p.highlight(), p.text()};
            int stripW = colors.length * 7 + 3;
            g.fill(sx - 1, sy - 1, sx + stripW + 1, sy + 9, 0xFF000000 | p.accent());
            g.fill(sx, sy, sx + stripW, sy + 8, 0xFF000000 | p.base());
            for (int i = 0; i < colors.length; i++) g.fill(sx + 2 + i * 7, sy + 2, sx + 7 + i * 7, sy + 6, 0xFF000000 | colors[i]);
            g.drawString(font, t.displayName(), sx + stripW + 6, y + 3, 0xFFFFFFFF, true);
            if (t == ModOptions.panelTheme) g.drawString(font, "✔", r[0] + r[2] - 12, y + 3, 0xFFFFFFFF, true);
            y += ENTRY_H;
        }
    }

    // ---------------------------------------------------------------- ozel renkler

    private void toggleColor(int index) {
        listOpen = false;
        if (openColor == index && picker.isOpen()) {
            picker.close();
            openColor = -1;
            return;
        }
        openColor = index;
        layoutPicker();
        CustomColor c = CUSTOM_COLORS.get(index);
        picker.open(c.get().getAsInt(), rgb -> {
            c.set().accept(rgb);
            PanelTheme.apply();
            if (themeButton != null) themeButton.setMessage(themeLabel());
        });
    }

    /** Renk paneli acilan renk dugmesinin altinda, ekranin icinde. */
    private void layoutPicker() {
        if (picker == null || openColor < 0 || openColor >= colorButtons.size()) return;
        Btn b = colorButtons.get(openColor);
        int px = net.minecraft.util.Mth.clamp(b.getX() + b.getWidth() / 2 - ColorPicker.WIDTH / 2, 2, Math.max(2, width - ColorPicker.WIDTH - 2));
        int py = b.getY() + b.getHeight() + 4;
        if (py + ColorPicker.HEIGHT > height - 2) py = Math.max(2, b.getY() - ColorPicker.HEIGHT - 4);
        picker.setPosition(px, py);
    }

    // ---------------------------------------------------------------- fare ve klavye

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = mouseX;
        double my = mouseY;
        if (listOpen) {
            PanelTheme t = themeAt(mx, my);
            if (t != null) {
                choose(t);
                return true;
            }
            int[] r = listRect();
            boolean inList = mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
            if (inList) return true;
            if (themeButton == null || !themeButton.isMouseOver(mx, my)) listOpen = false;
        }
        if (picker != null && picker.isOpen()) {
            layoutPicker();
            if (picker.mouseClicked(mx, my)) return true;
            if (picker.contains(mx, my)) return super.mouseClicked(mouseX, mouseY, button);
            boolean onColorButton = colorButtons.stream().anyMatch(b -> b.isMouseOver(mx, my));
            if (!onColorButton) {
                picker.close();
                openColor = -1;
            }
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
        if (keyCode == InputConstants.KEY_ESCAPE) {
            if (listOpen) {
                listOpen = false;
                return true;
            }
            if (picker != null && picker.isOpen()) {
                picker.close();
                openColor = -1;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ---------------------------------------------------------------- cizim

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        PanelTheme hovered = themeAt(mouseX, mouseY);
        hideUnderList();
        if (picker != null) {
            if (picker.isOpen()) layoutPicker();
            picker.hideCovered(children(), null, openColor >= 0 && openColor < colorButtons.size() ? colorButtons.get(openColor) : null);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        for (int i = 0; i < colorButtons.size(); i++) {
            Btn b = colorButtons.get(i);
            if (b.visible) QuietPleaseSettingsScreen.swatch(g, b, CUSTOM_COLORS.get(i).get().getAsInt());
        }
        if (hovered != null) PanelTheme.apply(hovered);
        drawPreview(g);
        if (hovered != null) PanelTheme.apply();
        if (listOpen) {
            // 1.21.1: esyalar ve yazilar onizlemede daha yuksek derinlikte cizilir; liste onlarin ustunde kalsin
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            renderList(g, hovered);
            g.pose().popPose();
        }
        if (picker != null && picker.isOpen()) picker.render(g);
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    /** Panelin kucuk bir kopyasi: cerceve, mod basligi, bir calan ve bir normal satir. */
    private void drawPreview(GuiGraphics g) {
        int rowH = QuietPleaseScreen.rowHeight();
        int rowW = Math.min(width - 40, 300);
        int left = (width - rowW) / 2;
        int rows = ModOptions.panelTheme == PanelTheme.CUSTOM ? 3 : 2;
        int top = this.top + row * rows + 14;
        int bottom = top + rowH * 3 + 4;
        if (bottom > height - 36) return;

        g.drawString(font, Lang.tr("panel.preview").withStyle(ChatFormatting.GRAY), left, top - 11, 0xFFA0A0A0);
        g.fill(left - 6, top - 2, left + rowW + 6, bottom + 2, QuietPleaseScreen.PANEL_BG);
        g.renderOutline(left - 7, top - 3, rowW + 14, bottom - top + 6, QuietPleaseScreen.ACCENT_SOFT);
        g.fillGradient(left - 6, top - 2, left + rowW + 6, top + 4, QuietPleaseScreen.ACCENT_GLOW, QuietPleaseScreen.ACCENT_CLEAR);

        // Mod basligi
        int y = top + 2;
        int h = rowH - 4;
        g.fill(left - 3, y - 1, left + rowW + 3, y + h + 1, QuietPleaseScreen.HEADER_BG);
        g.fill(left - 3, y - 1, left - 1, y + h + 1, QuietPleaseScreen.ACCENT);
        g.fill(left - 1, y + h, left + rowW + 3, y + h + 1, QuietPleaseScreen.ACCENT_SOFT);
        ItemArt.draw(g, Items.JUKEBOX, left + 2, y + (h - 16) / 2);
        g.drawString(font, com.quietplease.Txt.literal("Minecraft").withStyle(ChatFormatting.BOLD), left + 22, y + (h - 8) / 2, QuietPleaseScreen.GOLD);
        g.drawString(font, Lang.count("tracks", 2), left + 26 + font.width(com.quietplease.Txt.literal("Minecraft").withStyle(ChatFormatting.BOLD)),
                y + (h - 8) / 2, QuietPleaseScreen.MUTED);

        // Panelde dinlenen satir (vurgu rengi) ve normal satir (uzerine gelinmis)
        y += rowH;
        g.fill(left - 3, y - 1, left + rowW + 3, y + h + 1, QuietPleaseScreen.ACCENT_GLOW);
        g.fill(left - 3, y - 1, left - 1, y + h + 1, QuietPleaseScreen.ACCENT);
        ItemArt.draw(g, Items.MUSIC_DISC_CAT, left + 2, y + (h - 16) / 2);
        g.drawString(font, "cat", left + 22, y + (h - 8) / 2, QuietPleaseScreen.GOLD);
        QuietPleaseScreen.drawEqualizer(g, left + 22 + font.width("cat") + 5, y + h - 1, QuietPleaseScreen.ACCENT);

        y += rowH;
        g.fill(left - 3, y - 1, left + rowW + 3, y + h + 1, QuietPleaseScreen.ROW_HOVER);
        ItemArt.draw(g, Items.NOTE_BLOCK, left + 2, y + (h - 16) / 2);
        g.drawString(font, "Sweden", left + 22, y + (h - 8) / 2, QuietPleaseScreen.TEXT);
        g.drawString(font, "Minecraft", left + rowW - font.width("Minecraft"), y + (h - 8) / 2, QuietPleaseScreen.MUTED);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        if (picker != null) picker.dispose();
        PanelTheme.apply();
        MusicSettings.save();
    }
}
