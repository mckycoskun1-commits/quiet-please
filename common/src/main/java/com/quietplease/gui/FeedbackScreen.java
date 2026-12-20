package com.quietplease.gui;

import com.quietplease.Lang;
import com.quietplease.platform.Services;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;

/**
 * Geri bildirim: oyuncu tek bir kutuya hata ya da istegini yazar, Gonder tarayicida modun Google Formunu bu
 * mesajla dolu acar; oyuncu formda gonderir. Mesajin sonuna mod, Minecraft ve loader surumu eklenir, baska bir sey
 * eklenmez. Yazilan metin ekran kapansa da oyun acik oldukca saklanir.
 */
public class FeedbackScreen extends Screen {

    /** Formun onceden doldurulmus baglantisi; mesaj sonuna eklenir. */
    static final String FORM = "https://docs.google.com/forms/d/e/1FAIpQLSfKL5A6nYtyLWd2Tt7rFn9fHkfOE9iJEzz8a-HlFa_qDAtiBg/viewform?usp=pp_url&entry.2115497852=";
    private static final int MAX_CHARS = 1000;
    private static final int BOX_W = 308;

    private static String draft = "";

    @Nullable
    private final Screen parent;
    @Nullable
    private MultiLineEditBox box;
    @Nullable
    private Button send;
    private int hintLines = 1;

    public FeedbackScreen(@Nullable Screen parent) {
        super(Lang.tr("feedback.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(BOX_W, width - 20);
        int left = (width - w) / 2;
        hintLines = font.split(Lang.tr("feedback.hint"), Math.min(BOX_W, width - 20)).size();
        int top = 26 + hintLines * (font.lineHeight + 1) + 6;
        int boxH = Math.max(40, height - top - 62);
        box = new MultiLineEditBox(font, left, top, w, boxH, Lang.tr("feedback.placeholder"), Lang.tr("feedback.title"));
        box.setCharacterLimit(MAX_CHARS);
        box.setValue(draft);
        box.setValueListener(v -> {
            draft = v;
            updateSend();
        });
        addRenderableWidget(box);
        setInitialFocus(box);

        int bw = (w - 8) / 2;
        addRenderableWidget(Btn.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(left, height - 28, bw, 20).build());
        send = addRenderableWidget(Btn.builder(Lang.tr("feedback.send"), b -> sendFeedback())
                .bounds(left + w - bw, height - 28, bw, 20).build());
        updateSend();
    }

    private void updateSend() {
        if (send != null) send.active = !draft.isBlank();
    }

    /** Mesaj + surum satiri, formun baglantisina eklenir ve onay ekraniyla tarayicida acilir. */
    private void sendFeedback() {
        String text = draft.strip();
        if (text.isEmpty()) return;
        URI uri = formUri(text);
        minecraft.setScreen(new ConfirmLinkScreen(yes -> {
            if (yes) {
                net.minecraft.Util.getPlatform().openUri(uri);
                draft = "";
                minecraft.setScreen(parent);
            } else {
                minecraft.setScreen(this);
            }
        }, uri.toString(), true));
    }

    /** Formun mesaj ve surum satiriyla dolu baglantisi. */
    public static URI formUri(String text) {
        return URI.create(FORM + encode(text + "\n\n---\n" + versionLine()));
    }

    /** Ornek: "Quiet Please 2.4.0, Minecraft 26.4.1, NeoForge" */
    static String versionLine() {
        String mod = Services.PLATFORM.modVersion("quietplease").orElse("?");
        return "Quiet Please " + mod + ", Minecraft " + SharedConstants.getCurrentVersion().getName() + ", " + Services.PLATFORM.loaderName();
    }

    static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFC966);
        var lines = font.split(Lang.tr("feedback.hint"), Math.min(BOX_W, width - 20));
        int y = 26;
        for (var line : lines) {
            g.drawCenteredString(font, line, width / 2, y, 0xFFA0A0A0);
            y += font.lineHeight + 1;
        }
        g.drawCenteredString(font, Lang.tr("feedback.info"), width / 2, height - 42, 0xFF808080);
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
