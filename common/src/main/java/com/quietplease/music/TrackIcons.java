package com.quietplease.music;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Oyuncunun sarkilar icin sectigi gorseller. Deger "item:<esya kimligi>" ya da "file:<dosya adi>.png"
 * (config/quietplease/icons/ icinde). Sadece ozel gorsel secilmis sarkilar burada; digerleri otomatik gorseli kullanir.
 * Config'te her sarkinin "tracks" kaydinda "icon" anahtariyla durur.
 */
public final class TrackIcons {

    private static final Map<ResourceLocation, String> ICONS = new ConcurrentHashMap<>();

    private TrackIcons() {}

    @Nullable
    public static String get(ResourceLocation track) {
        return ICONS.get(track);
    }

    /** null ya da bos: otomatik gorsele don. */
    public static void set(ResourceLocation track, @Nullable String spec) {
        if (spec == null || spec.isBlank()) ICONS.remove(track);
        else ICONS.put(track, spec);
    }

    public static Map<ResourceLocation, String> all() {
        return Map.copyOf(ICONS);
    }

    static void clear() {
        ICONS.clear();
    }

    /** Gorsel tanimi gecerli bicimde mi ("item:a:b" ya da "file:x.png", dosya adinda klasor yok)? */
    public static boolean isValidSpec(@Nullable String spec) {
        if (spec == null) return false;
        if (spec.startsWith("item:")) return ResourceLocation.tryParse(spec.substring(5)) != null;
        if (spec.startsWith("file:")) {
            String name = spec.substring(5);
            return !name.isEmpty() && name.toLowerCase(java.util.Locale.ROOT).endsWith(".png")
                    && !name.contains("/") && !name.contains("\\") && !name.contains("..");
        }
        return false;
    }
}
