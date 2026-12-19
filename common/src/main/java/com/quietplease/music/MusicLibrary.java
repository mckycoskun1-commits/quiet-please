package com.quietplease.music;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import net.minecraft.resources.Identifier;

/**
 * Oyuna yuklenmis tum seslerin icinden muzikleri bulur ve geldikleri moda gore gruplar.
 */
public final class MusicLibrary {

    private MusicLibrary() {}

    /** Eski surumlerdeki bos ses dosyalari (minecraft:empty, minecraft:intentionally_empty). */
    /** Calan sesin dosyasi; ses henuz cozulmediyse null (26.4 getSound() o durumda hata verir). */
    @javax.annotation.Nullable
    public static net.minecraft.client.resources.sounds.Sound soundOf(@javax.annotation.Nullable net.minecraft.client.resources.sounds.SoundInstance instance) {
        if (instance == null) return null;
        try {
            return instance.getSound();
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static boolean isEmptySound(Identifier file) {
        return "minecraft".equals(file.getNamespace())
                && ("empty".equals(file.getPath()) || "intentionally_empty".equals(file.getPath()));
    }

    /**
     * Ses kayitlarini tarar. Sonuc: mod kimligi -> o modun parcalari.
     * Minecraft ilk sirada, diger modlar alfabetik.
     */
    public static Map<String, List<MusicTrack>> scan() {
        SoundManager soundManager = Minecraft.getInstance().getSoundManager();

        // Ayni dosya birden fazla olayda kullanilabilir (ornegin calm1 hem music.game hem music.creative'de).
        Map<Identifier, Set<Identifier>> eventsByFile = new HashMap<>();
        Map<Identifier, Boolean> streamByFile = new HashMap<>();

        for (Identifier eventId : soundManager.getAvailableSounds()) {
            WeighedSoundEvents event = soundManager.getSoundEvent(eventId);
            if (event == null) continue;
            for (Weighted<Sound> entry : ((com.quietplease.mixin.WeighedSoundEventsAccessor) event).quietplease$getList()) {
                // Baska bir olaya yapilan referanslari atla; o olay zaten kendi basina taranacak.
                if (!(entry instanceof Sound sound)) continue;
                if (sound.getType() != Sound.Type.FILE) continue;
                Identifier file = sound.getLocation();
                if (MusicLibrary.isEmptySound(file)) continue;
                eventsByFile.computeIfAbsent(file, k -> new LinkedHashSet<>()).add(eventId);
                streamByFile.merge(file, sound.shouldStream(), Boolean::logicalOr);
            }
        }

        Map<String, List<MusicTrack>> byMod = new TreeMap<>(MusicLibrary::compareNamespaces);
        eventsByFile.forEach((file, events) -> {
            MusicTrack.Kind kind = classify(file, events, streamByFile.getOrDefault(file, false));
            if (kind != null) {
                byMod.computeIfAbsent(file.getNamespace(), k -> new ArrayList<>())
                        .add(new MusicTrack(file, Set.copyOf(events), kind));
            }
        });

        CustomMusic.refresh();
        List<MusicTrack> custom = CustomMusic.tracks();
        if (!custom.isEmpty()) byMod.put(CustomMusic.NAMESPACE, new ArrayList<>(custom));

        Map<String, List<MusicTrack>> sorted = new LinkedHashMap<>();
        byMod.forEach((mod, tracks) -> {
            tracks.sort(Comparator.comparing(MusicTrack::kind).thenComparing(t -> t.id().getPath()));
            sorted.put(mod, List.copyOf(tracks));
        });
        return sorted;
    }

    /** Bu dosya muzik mi? Degilse null doner. */
    private static MusicTrack.Kind classify(Identifier file, Set<Identifier> events, boolean stream) {
        boolean disc = file.getPath().contains("records/");
        boolean music = file.getPath().startsWith("music/");
        boolean note = false;
        for (Identifier e : events) {
            String p = e.getPath().toLowerCase(Locale.ROOT);
            // Nota blogu enstrumanlari: "block.note_block.harp" (vanilla ve ayni adi kullanan modlar)
            if (p.startsWith("block.note_block.")) {
                note = true;
                continue;
            }
            // Plak olaylari: "music_disc.cat" (vanilla), "ignis_music_disc" (Cataclysm), "..._record" vb.
            if (p.startsWith("music_disc") || p.endsWith("_disc") || p.endsWith(".disc") || p.contains("record")) disc = true;
            else if (p.contains("music") || p.contains("soundtrack") || p.contains("song")) music = true;
        }
        if (disc) return MusicTrack.Kind.DISC;
        if (music) return MusicTrack.Kind.MUSIC;
        if (note) return MusicTrack.Kind.NOTE;
        if (stream) return MusicTrack.Kind.OTHER;
        return null;
    }

    /** Mod kimligini okunur ada cevirir: "twilightforest" -> "The Twilight Forest". */
    public static String modName(String namespace) {
        if (namespace.equals("minecraft")) return "Minecraft";
        if (namespace.equals(CustomMusic.NAMESPACE)) return CustomMusic.groupName();
        return com.quietplease.platform.Services.PLATFORM.modName(namespace).orElse(namespace);
    }

    private static int compareNamespaces(String a, String b) {
        if (a.equals(b)) return 0;
        if (a.equals(CustomMusic.NAMESPACE)) return -1;
        if (b.equals(CustomMusic.NAMESPACE)) return 1;
        if (a.equals("minecraft")) return -1;
        if (b.equals("minecraft")) return 1;
        return a.compareTo(b);
    }
}
