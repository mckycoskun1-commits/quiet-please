package com.quietplease.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.platform.InputConstants;
import com.quietplease.Lang;
import com.quietplease.music.ModOptions;
import com.quietplease.music.MusicSettings;
import com.quietplease.music.MusicTrack;
import com.quietplease.music.TrackIcons;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Gorsel secici: "Esyalar" (oyundaki ve modlardaki butun esyalar, aramali izgara) ve "Kendi resimlerim"
 * (config/quietplease/icons/ icindeki PNG'ler). Altta Varsayilan / Iptal / Bitti.
 * Izgarada sadece gorunen satirlar cizilir; yuzlerce mod esyasi olsa da hizli kalir.
 */
public class IconPickerScreen extends Screen {

    private static final int CELL = 20;
    private static final int GRID_TOP = 78;
    private static final int MAX_GRID_W = 360;

    private enum Tab { ITEMS, FILES }

    private record ItemEntry(ResourceLocation id, ItemStack stack) {}

    /** Bildirim secicisinde ozel secimler: her sarkinin kendi resmi, resim yok. */
    private static final String OWN = "own";
    private static final String NONE = "none";

    private static List<ItemEntry> allItems;

    @Nullable
    private final Screen parent;
    private final Component subject;
    private final Consumer<String> onDone;
    @Nullable
    private String selected;
    private long lastClickTime;
    private int lastClickCell = -1;
    private Tab tab;
    private String query = "";
    private double scroll;
    private List<ItemEntry> items = List.of();
    private List<String> files = List.of();
    @Nullable
    private HintBox search;
    /** Bildirim karti icin acildi: alttaki dugmeler "Sarkinin kendi" ve "Resim yok". */
    private boolean popup;

    private IconPickerScreen(@Nullable Screen parent, Component subject, @Nullable String current, Consumer<String> onDone) {
        super(Lang.tr("icon.title"));
        this.parent = parent;
        this.subject = subject;
        this.selected = current;
        this.onDone = onDone;
        // Ana menude esyalar cizilemedigi icin orada "Kendi resimlerim" ile acilir
        boolean inWorld = net.minecraft.client.Minecraft.getInstance().level != null;
        this.tab = current != null && current.startsWith("file:") || !inWorld ? Tab.FILES : Tab.ITEMS;
    }

    /** Bir sarkinin gorseli: secilen her yerde (panel, calma listesi, gecmis, bildirim) kullanilir. */
    public IconPickerScreen(@Nullable Screen parent, MusicTrack track) {
        this(parent, com.quietplease.Txt.literal(track.title()), TrackIcons.get(track.id()), spec -> {
            TrackIcons.set(track.id(), spec);
            MusicSettings.save();
        });
    }

    /**
     * Bildirim karti icin: her sarkinin kendi resmi, hic resim yok ya da butun sarkilar icin ayni resim.
     * Bu uc secenek ayri ayarlar yerine tek yerde secilir.
     */
    public static IconPickerScreen forPopup(@Nullable Screen parent) {
        String current = !ModOptions.popupShowIcon ? NONE : !ModOptions.popupIconSingle ? OWN : ModOptions.popupIcon;
        IconPickerScreen s = new IconPickerScreen(parent, Lang.tr("icon.popup_subject"), current, spec -> {
            if (spec == null || OWN.equals(spec)) {
                ModOptions.popupShowIcon = true;
                ModOptions.popupIconSingle = false;
            } else if (NONE.equals(spec)) {
                ModOptions.popupShowIcon = false;
            } else {
                ModOptions.popupShowIcon = true;
                ModOptions.popupIconSingle = true;
                ModOptions.popupIcon = spec;
            }
            MusicSettings.save();
        });
        s.popup = true;
        return s;
    }


    @Override
    protected void init() {
        PanelTheme.apply();
        int gw = gridWidth();
        int left = (width - gw) / 2;

        int tabW = (gw - 4) / 2;
        addRenderableWidget(Btn.builder(tabLabel(Tab.ITEMS), b -> switchTab(Tab.ITEMS)).bounds(left, 30, tabW, 20).build()).active = tab != Tab.ITEMS;
        addRenderableWidget(Btn.builder(tabLabel(Tab.FILES), b -> switchTab(Tab.FILES)).bounds(left + tabW + 4, 30, tabW, 20).build()).active = tab != Tab.FILES;

        if (tab == Tab.ITEMS) {
            search = new HintBox(font, left, 54, gw, 18, Lang.tr("icon.search"));
            search.setHint(Lang.tr("icon.search").withStyle(ChatFormatting.DARK_GRAY));
            search.setValue(query);
            search.setResponder(v -> {
                query = v;
                scroll = 0;
                filter();
            });
            addRenderableWidget(search);
            setInitialFocus(search);
        } else {
            search = null;
            int bw = (gw - 4) / 2;
            addRenderableWidget(Btn.builder(Lang.tr("icon.open_folder"), b -> {
                        Icons.listFiles();
                        net.minecraft.Util.getPlatform().openFile(Icons.folder().toFile());
                    })
                    .bounds(left, 54, bw, 18)
                    .tooltip(Tooltip.create(Lang.tr("icon.open_folder.tooltip")))
                    .build());
            addRenderableWidget(Btn.builder(Lang.tr("icon.refresh"), b -> {
                        Icons.reload();
                        filter();
                    })
                    .bounds(left + bw + 4, 54, bw, 18)
                    .tooltip(Tooltip.create(Lang.tr("icon.refresh.tooltip")))
                    .build());
        }

        // Alt sira: sarki icin Varsayilan / Iptal / Bitti; bildirim icin Sarkinin kendi / Resim yok / Iptal / Bitti
        int count = popup ? 4 : 3;
        int bw = Math.min(100, (width - 20 - 4 * (count - 1)) / count);
        int bx = width / 2 - (bw * count + 4 * (count - 1)) / 2;
        int by = height - 28;
        if (popup) {
            addRenderableWidget(choiceButton(bx, by, bw, "icon.song_own", OWN));
            bx += bw + 4;
            addRenderableWidget(choiceButton(bx, by, bw, "icon.none", NONE));
        } else {
            addRenderableWidget(choiceButton(bx, by, bw, "icon.default", null));
        }
        bx += bw + 4;
        addRenderableWidget(Btn.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(bx, by, bw, 20).build());
        bx += bw + 4;
        addRenderableWidget(Btn.builder(CommonComponents.GUI_DONE, b -> {
                    if (selected != null) onDone.accept(selected);
                    onClose();
                })
                .bounds(bx, by, bw, 20).build());
        filter();
    }

    /** Hemen uygulayip kapanan secim dugmesi (Varsayilan, Sarkinin kendi, Resim yok). */
    private Button choiceButton(int x, int y, int w, String key, @Nullable String spec) {
        return Btn.builder(Lang.tr(key), b -> {
                    onDone.accept(spec);
                    onClose();
                })
                .bounds(x, y, w, 20)
                .tooltip(Tooltip.create(Lang.tr(key + ".tooltip")))
                .build();
    }


    private Component tabLabel(Tab t) {
        return Lang.tr(t == Tab.ITEMS ? "icon.tab.items" : "icon.tab.files");
    }

    private void switchTab(Tab t) {
        tab = t;
        scroll = 0;
        init(minecraft, width, height);
    }

    private int gridWidth() {
        int w = Math.min(width - 40, MAX_GRID_W);
        return w - w % CELL;
    }

    private int columns() {
        return Math.max(1, gridWidth() / CELL);
    }

    private int gridBottom() {
        return height - 48;
    }

    private int visibleRows() {
        return Math.max(1, (gridBottom() - GRID_TOP) / CELL);
    }

    private int count() {
        return tab == Tab.ITEMS ? items.size() : files.size();
    }

    private int maxScroll() {
        int rows = (count() + columns() - 1) / columns();
        return Math.max(0, rows - visibleRows());
    }

    private static List<ItemEntry> allItems() {
        // Ana menude yiginlar bos olusur (bilesenler bagli degil); dunyada yeniden kurulsun diye o liste saklanmaz
        if (allItems == null || allItems.isEmpty() || allItems.get(0).stack().isEmpty()) {
            List<ItemEntry> list = new ArrayList<>();
            for (var item : Registry.ITEM) {
                if (item == Items.AIR) continue;
                ResourceLocation id = Registry.ITEM.getKey(item);
                ItemStack stack = QuietPleaseScreen.stack(item);
                list.add(new ItemEntry(id, stack));
            }
            allItems = list;
        }
        return allItems;
    }

    private void filter() {
        if (tab == Tab.ITEMS) {
            String q = query.trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) {
                items = allItems();
            } else {
                List<ItemEntry> out = new ArrayList<>();
                for (ItemEntry e : allItems()) {
                    // Esya adi oyuncunun dilinde; dil degisebilecegi icin her aramada okunur (sadece eslesme icin)
                    if (e.id().toString().contains(q) || itemsDrawable() && itemName(e).getString().toLowerCase(Locale.ROOT).contains(q)) out.add(e);
                }
                items = out;
            }
        } else {
            files = Icons.listFiles();
        }
        scroll = Math.min(scroll, maxScroll());
    }

    // ---------------------------------------------------------------- fare

    private int cellAt(double mx, double my) {
        int left = (width - gridWidth()) / 2;
        if (tab == Tab.ITEMS && !itemsDrawable()) return -1;
        if (mx < left || mx >= left + gridWidth() || my < GRID_TOP || my >= GRID_TOP + visibleRows() * CELL) return -1;
        int col = (int) ((mx - left) / CELL);
        int row = (int) ((my - GRID_TOP) / CELL) + (int) scroll;
        int index = row * columns() + col;
        return index < count() ? index : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        int i = cellAt(mouseX, mouseY);
        if (i < 0) return false;
        String spec = specAt(i);
        if (spec == null) return true; // okunamayan dosya
        selected = spec;
        long now = net.minecraft.Util.getMillis();
        boolean doubleClick = i == lastClickCell && now - lastClickTime < 300;
        lastClickCell = i;
        lastClickTime = now;
        if (doubleClick) {
            onDone.accept(selected);
            onClose();
        }
        return true;
    }

    @Nullable
    private String specAt(int i) {
        if (tab == Tab.ITEMS) return "item:" + items.get(i).id();
        String name = files.get(i);
        return Icons.isReadable(name) ? "file:" + name : null;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sy) {
        if (super.mouseScrolled(mx, my, sy)) return true;
        scroll = net.minecraft.util.Mth.clamp(scroll - sy, 0, maxScroll());
        return true;
    }

    // ---------------------------------------------------------------- cizim

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiGraphics g = new GuiGraphics(pose);
        renderBackground(pose);
        super.render(pose, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 8, QuietPleaseScreen.GOLD);
        g.drawCenteredString(font, font.plainSubstrByWidth(subject.getString(), width - 40), width / 2, 18, QuietPleaseScreen.MUTED);

        int gw = gridWidth();
        int left = (width - gw) / 2;
        int rows = visibleRows();
        int bottom = GRID_TOP + rows * CELL;
        g.fill(left - 4, GRID_TOP - 4, left + gw + 4, bottom + 4, QuietPleaseScreen.PANEL_BG);
        g.renderOutline(left - 5, GRID_TOP - 5, gw + 10, bottom - GRID_TOP + 10, QuietPleaseScreen.ACCENT_SOFT);

        int cols = columns();
        int first = (int) scroll * cols;
        int hovered = cellAt(mouseX, mouseY);
        boolean hideItems = tab == Tab.ITEMS && !itemsDrawable();
        for (int i = first; !hideItems && i < Math.min(count(), first + rows * cols); i++) {
            int x = left + (i % cols) * CELL;
            int y = GRID_TOP + (i / cols - (int) scroll) * CELL;
            String spec = tab == Tab.ITEMS ? "item:" + items.get(i).id() : "file:" + files.get(i);
            boolean readable = tab == Tab.ITEMS || Icons.isReadable(files.get(i));
            if (spec.equals(selected)) {
                g.fill(x, y, x + CELL, y + CELL, QuietPleaseScreen.ACCENT_GLOW);
                g.renderOutline(x, y, CELL, CELL, 0xFFFFFFFF);
            } else if (i == hovered) {
                g.fill(x, y, x + CELL, y + CELL, QuietPleaseScreen.ROW_HOVER);
            }
            if (tab == Tab.ITEMS) g.renderItem(items.get(i).stack(), x + 2, y + 2);
            else if (readable) new Icons.FileIcon(files.get(i)).draw(g, x + 2, y + 2);
            else g.fill(x + 2, y + 2, x + 18, y + 18, 0x40FFFFFF);
        }

        if (count() == 0 || hideItems) {
            Component empty = Lang.tr(hideItems ? "icon.items_need_world" : tab == Tab.ITEMS ? "icon.no_items" : "icon.no_files");
            int ty = GRID_TOP + 10;
            for (var line : font.split(empty, gw - 10)) {
                g.drawCenteredString(font, line, width / 2, ty, QuietPleaseScreen.MUTED);
                ty += font.lineHeight + 2;
            }
        }

        // Kaydirma cubugu
        int max = maxScroll();
        if (max > 0) {
            int trackH = bottom - GRID_TOP;
            int knobH = Math.max(10, trackH * rows / (rows + max));
            int knobY = GRID_TOP + (int) ((trackH - knobH) * (scroll / max));
            g.fill(left + gw + 1, GRID_TOP, left + gw + 3, bottom, 0x40FFFFFF);
            g.fill(left + gw + 1, knobY, left + gw + 3, knobY + knobH, QuietPleaseScreen.ACCENT);
        }

        // Secili gorsel
        Component sel = selected == null ? Lang.tr("icon.selected.auto")
                : OWN.equals(selected) ? Lang.tr("icon.selected.own")
                : NONE.equals(selected) ? Lang.tr("icon.selected.none")
                : Lang.tr("icon.selected", describeSpec(selected));
        g.drawCenteredString(font, sel, width / 2, height - 42, QuietPleaseScreen.TEXT);

        if (hovered >= 0) {
            if (tab == Tab.ITEMS) {
                ItemEntry e = items.get(hovered);
                Tooltip.next(List.of(itemName(e).getVisualOrderText(),
                        com.quietplease.Txt.literal(e.id().toString()).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText()));
            } else {
                String name = files.get(hovered);
                List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
                lines.add(com.quietplease.Txt.literal(name).getVisualOrderText());
                if (!Icons.isReadable(name)) lines.add(Lang.tr("icon.unreadable").withStyle(ChatFormatting.RED).getVisualOrderText());
                Tooltip.next(lines);
            }
        }
        Tooltip.renderPending(this, pose, mouseX, mouseY);
    }

    /**
     * Esyanin oyuncunun dilindeki adi. Ana menude (dunyaya girilmemisken) esya bilesenleri henuz bagli olmadigi
     * icin ad okunamaz; o zaman esya kimligi kullanilir.
     */
    private static Component itemName(ItemEntry e) {
        if (e.stack().isEmpty()) return com.quietplease.Txt.literal(e.id().getPath());
        try {
            return e.stack().getHoverName();
        } catch (RuntimeException ex) {
            return com.quietplease.Txt.literal(e.id().getPath());
        }
    }

    /** Esyalar sadece bir dunyadayken cizilebilir (oyunun kendi kurali). */
    private boolean itemsDrawable() {
        return minecraft != null && minecraft.level != null;
    }

    /** Gorsel taniminin okunur adi: esyanin adi ya da dosya adi. */
    public static Component describeSpec(String spec) {
        if (spec.startsWith("item:")) {
            ResourceLocation id = ResourceLocation.tryParse(spec.substring(5));
            if (id != null && Registry.ITEM.containsKey(id)) return itemName(new ItemEntry(id, QuietPleaseScreen.stack(Registry.ITEM.get(id))));
            return com.quietplease.Txt.literal(spec.substring(5));
        }
        return com.quietplease.Txt.literal(spec.substring(5));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
