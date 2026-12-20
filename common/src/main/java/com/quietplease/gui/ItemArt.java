package com.quietplease.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Esya resimleri. Bu surumde oyun esyalari ana menude de cizebildigi icin yedek resim gerekmez;
 * 26.4 dalindaki ItemArt ile ayni arayuzu sunar.
 */
public final class ItemArt {

    private ItemArt() {
    }

    public static void draw(GuiGraphics g, Item item, int x, int y) {
        g.renderItem(new ItemStack(item), x, y);
    }

    public static boolean fallbackReady(Item item) {
        return true;
    }

    public static void reload() {
    }
}
