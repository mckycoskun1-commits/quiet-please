package com.quietplease.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicSettings;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/**
 * Panel gorunumu: renk temasi, arka plan koyulugu ve satir boyu. Altta panelin bir mod basligi ve iki satirlik
 * canli onizlemesi cizilir (gercek dugmeler degil, sadece gorunum).
 */
public class PanelSettingsScreen extends Screen {

    private static final int BUTTON_W = 150;

    @Nullable
    private final Screen parent;

    public PanelSettingsScreen(@Nullable Screen parent) {
        super(Lang.tr("panel.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        PanelTheme.apply();
        int left = width / 2 - BUTTON_W - 4;
        int right = width / 2 + 4;
        int y = height < 250 ? 30 : 34;
        int row = height < 250 ? 22 : 24;

        addRenderableWidget(CycleButton.<PanelTheme>builder(PanelTheme::displayName).withInitialValue(ModOptions.panelTheme)
                .withValues(PanelTheme.values())
                .withTooltip(v -> Tooltip.lines(Lang.tr("panel.theme.tooltip")))
                .create(left, y, BUTTON_W, 20, Lang.tr("panel.theme"), (b, v) -> {
                    ModOptions.panelTheme = v;
                    PanelTheme.apply();
                }));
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

        addRenderableWidget(Btn.builder(Lang.tr("popup.reset"), b -> {
                    ModOptions.resetPanel();
                    PanelTheme.apply();
                    init(minecraft, width, height);
                })
                .bounds(left, height - 28, BUTTON_W, 20).build());
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(right, height - 28, BUTTON_W, 20).build());
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        drawPreview(g);
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    /** Panelin kucuk bir kopyasi: cerceve, mod basligi, bir calan ve bir normal satir. */
    private void drawPreview(GuiGraphics g) {
        int rowH = QuietPleaseScreen.rowHeight();
        int rowW = Math.min(width - 40, 300);
        int left = (width - rowW) / 2;
        int top = (height < 250 ? 30 : 34) + (height < 250 ? 22 : 24) * 2 + 14;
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
        g.renderItem(QuietPleaseScreen.stack(Items.JUKEBOX), left + 2, y + (h - 16) / 2);
        g.drawString(font, com.quietplease.Txt.literal("Minecraft").withStyle(ChatFormatting.BOLD), left + 22, y + (h - 8) / 2, QuietPleaseScreen.GOLD);
        g.drawString(font, Lang.count("tracks", 2), left + 26 + font.width(com.quietplease.Txt.literal("Minecraft").withStyle(ChatFormatting.BOLD)),
                y + (h - 8) / 2, QuietPleaseScreen.MUTED);

        // Panelde dinlenen satir (vurgu rengi) ve normal satir (uzerine gelinmis)
        y += rowH;
        g.fill(left - 3, y - 1, left + rowW + 3, y + h + 1, QuietPleaseScreen.ACCENT_GLOW);
        g.fill(left - 3, y - 1, left - 1, y + h + 1, QuietPleaseScreen.ACCENT);
        g.renderItem(QuietPleaseScreen.stack(Items.MUSIC_DISC_CAT), left + 2, y + (h - 16) / 2);
        g.drawString(font, "cat", left + 22, y + (h - 8) / 2, QuietPleaseScreen.GOLD);
        QuietPleaseScreen.drawEqualizer(g, left + 22 + font.width("cat") + 5, y + h - 1, QuietPleaseScreen.ACCENT);

        y += rowH;
        g.fill(left - 3, y - 1, left + rowW + 3, y + h + 1, QuietPleaseScreen.ROW_HOVER);
        g.renderItem(QuietPleaseScreen.stack(Items.NOTE_BLOCK), left + 2, y + (h - 16) / 2);
        g.drawString(font, "Sweden", left + 22, y + (h - 8) / 2, QuietPleaseScreen.TEXT);
        g.drawString(font, "Minecraft", left + rowW - font.width("Minecraft"), y + (h - 8) / 2, QuietPleaseScreen.MUTED);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        MusicSettings.save();
    }
}
