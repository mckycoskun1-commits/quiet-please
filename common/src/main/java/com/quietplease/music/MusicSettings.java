package com.quietplease.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.quietplease.QuietPlease;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/**
 * Her parca icin kullanici ayarlari: ses seviyesi (%0-100) ve acik/kapali.
 *
 * config/quietplease.json dosyasinda saklanir. Sadece varsayilandan farkli olan parcalar yazilir:
 * <pre>
 * {
 *   "tracks": {
 *     "minecraft:music/game/calm1": { "volume": 40, "enabled": true },
 *     "minecraft:records/cat":      { "volume": 100, "enabled": false }
 *   }
 * }
 * </pre>
 */
public final class MusicSettings {

    public static final int DEFAULT_VOLUME = 100;
    /**
     * Mod paketi varsayilani: config/quietplease-presets/default.json. config/quietplease.json yoksa (ilk acilis)
     * oyun bununla baslar.
     */
    public static final String DEFAULT_PRESET = "default";

    /** Bir parcanin ayari. Varsayilan: %100, acik. */
    public record TrackSetting(int volume, boolean enabled) {
        static final TrackSetting DEFAULT = new TrackSetting(DEFAULT_VOLUME, true);

        boolean isDefault() {
            return volume == DEFAULT_VOLUME && enabled;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<ResourceLocation, TrackSetting> SETTINGS = new ConcurrentHashMap<>();
    /** Mod kimligi -> o modun tum parcalari icin ses seviyesi; sadece %100'den farkli olanlar. */
    private static final Map<String, Integer> MOD_VOLUME = new ConcurrentHashMap<>();
    /** Kapali parca sayisi; sifirsa parca secimine hic karismayiz (hiz icin). */
    private static volatile int disabledCount = 0;

    private MusicSettings() {}

    private static Path file() {
        return com.quietplease.platform.Services.PLATFORM.configDir().resolve(QuietPlease.MODID + ".json");
    }

    // ---------------------------------------------------------------- okuma (oyun icinden cagrilir)

    public static TrackSetting get(ResourceLocation track) {
        return SETTINGS.getOrDefault(track, TrackSetting.DEFAULT);
    }

    public static boolean hasDisabled() {
        return disabledCount > 0;
    }

    public static boolean isDisabled(ResourceLocation track) {
        TrackSetting s = SETTINGS.get(track);
        return s != null && !s.enabled();
    }

    /** Ses seviyesi carpani: kapaliysa 0, degilse parcanin ve modunun ses seviyesi carpimi. */
    public static float factor(ResourceLocation track) {
        float mod = modFactor(track) * Loudness.factor(track);
        TrackSetting s = SETTINGS.get(track);
        if (s == null) return mod;
        return s.enabled() ? s.volume() / 100.0F * mod : 0.0F;
    }

    /** Bir modun tum parcalari icin ses seviyesi (%0-100, varsayilan 100). */
    public static int modVolume(String namespace) {
        return MOD_VOLUME.getOrDefault(namespace, DEFAULT_VOLUME);
    }

    public static void setModVolume(String namespace, int volume) {
        int v = Math.max(0, Math.min(100, volume));
        if (v == DEFAULT_VOLUME) MOD_VOLUME.remove(namespace);
        else MOD_VOLUME.put(namespace, v);
    }

    private static float modFactor(ResourceLocation track) {
        if (MOD_VOLUME.isEmpty()) return 1.0F;
        Integer v = MOD_VOLUME.get(track.getNamespace());
        return v == null ? 1.0F : v / 100.0F;
    }

    /** Onizleme calarken arka plan muziginin carpani: -80 dB, duyulmaz ama ses kanali acik kalir. */
    public static final float PREVIEW_MUTE = 1.0E-4F;

    /** Calan bir ses icin carpan. Ses henuz bir dosyaya cozulmemisse etkilenmez. */
    public static float factor(SoundInstance instance) {
        // Onizleme: kapali olsa bile dinlenebilsin, ama ayarlanan ses seviyesiyle.
        if (instance instanceof MusicPreview.PreviewSound preview) {
            return get(preview.trackId).volume() / 100.0F * modFactor(preview.trackId) * Loudness.factor(preview.trackId);
        }
        // Onizleme calarken oyunun kendi arka plan muzigi susar. Tam 0 degil: 0 olunca oyun calan sesi durdurur ya da
        // yeni sarkiyi hic baslatmaz; duyulmayacak kadar kisik kalinca onizleme bitince sarki kaldigi yerden duyulur.
        if (MusicPreview.hasPreview() && instance.getSource() == SoundSource.MUSIC) return PREVIEW_MUTE;
        if (SETTINGS.isEmpty() && MOD_VOLUME.isEmpty() && !Loudness.active()) return 1.0F;
        Sound sound;
        try {
            sound = instance.getSound();
        } catch (RuntimeException e) {
            return 1.0F; // bazi modlarin ozel ses siniflari cozulmeden once hata verebilir
        }
        return sound == null ? 1.0F : factor(sound.getLocation());
    }

    // ---------------------------------------------------------------- degistirme

    public static void setVolume(ResourceLocation track, int volume) {
        put(track, new TrackSetting(Math.max(0, Math.min(100, volume)), get(track).enabled()));
    }

    public static void setEnabled(ResourceLocation track, boolean enabled) {
        put(track, new TrackSetting(get(track).volume(), enabled));
    }

    public static void reset(ResourceLocation track) {
        SETTINGS.remove(track);
        recount();
    }

    public static void resetAll() {
        SETTINGS.clear();
        MOD_VOLUME.clear();
        recount();
    }

    private static void put(ResourceLocation track, TrackSetting setting) {
        if (setting.isDefault()) SETTINGS.remove(track);
        else SETTINGS.put(track, setting);
        recount();
    }

    private static void recount() {
        disabledCount = (int) SETTINGS.values().stream().filter(s -> !s.enabled()).count();
    }

    /**
     * Degisiklikleri calmakta olan seslere hemen uygular: ses seviyeleri yeniden hesaplanir,
     * kapatilan parcalar durdurulur (arka plan sarkisiysa siradakine gecilir).
     */
    public static void applyToPlayingSounds() {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().updateSourceVolume(SoundSource.MUSIC, mc.options.getSoundSourceVolume(SoundSource.MUSIC));
        MusicControl.stopDisabled(mc);
    }

    // ---------------------------------------------------------------- dosya

    public static void load() {
        Path path = file();
        JsonObject root = null;
        boolean fromDefault = false;
        if (Files.exists(path)) {
            try {
                String content;
                synchronized (WRITE_LOCK) {
                    flush();
                    content = Files.readString(path, StandardCharsets.UTF_8);
                }
                root = GSON.fromJson(content, JsonObject.class);
            } catch (Exception e) {
                QuietPlease.LOGGER.error("{} okunamadi, varsayilan ayarlar kullaniliyor", path, e);
                backupBroken(path);
            }
        } else if (Files.exists(presetFile(DEFAULT_PRESET))) {
            // Mod paketi varsayilani: oyuncunun kendi ayar dosyasi yoksa (ilk acilis) paketin hazir ayariyla baslar.
            // Oyuncunun sonraki degisiklikleri kendi dosyasina yazilir; paket guncellenince ezilmez.
            try {
                root = GSON.fromJson(Files.readString(presetFile(DEFAULT_PRESET), StandardCharsets.UTF_8), JsonObject.class);
                fromDefault = root != null;
            } catch (Exception e) {
                QuietPlease.LOGGER.error("Varsayilan hazir ayar okunamadi: {}", presetFile(DEFAULT_PRESET), e);
            }
        }
        readRoot(root);
        if (fromDefault) {
            QuietPlease.LOGGER.info("Ilk acilis: mod paketinin varsayilan hazir ayari yuklendi ({})", presetFile(DEFAULT_PRESET));
            save();
        }
        QuietPlease.LOGGER.info("Quiet Please ayarlari yuklendi: {} parca ozel ayarli, {} kapali", SETTINGS.size(), disabledCount);
    }

    /** Dosyanin tamamini okur. Eksik bolumler varsayilan olur; boylece eski dosyalar da aynen yuklenir. */
    static void readRoot(JsonObject root) {
        SETTINGS.clear();
        TrackIcons.clear();
        try {
            JsonObject tracks = root != null && root.has("tracks") ? root.getAsJsonObject("tracks") : new JsonObject();
            for (String key : tracks.keySet()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id == null) continue;
                JsonObject o = tracks.getAsJsonObject(key);
                int volume = o.has("volume") ? o.get("volume").getAsInt() : DEFAULT_VOLUME;
                boolean enabled = !o.has("enabled") || o.get("enabled").getAsBoolean();
                put(id, new TrackSetting(Math.max(0, Math.min(100, volume)), enabled));
                if (o.has("icon") && TrackIcons.isValidSpec(o.get("icon").getAsString())) TrackIcons.set(id, o.get("icon").getAsString());
            }
        } catch (Exception e) {
            QuietPlease.LOGGER.error("Parca ayarlari okunamadi", e);
        }
        MOD_VOLUME.clear();
        try {
            JsonObject mods = root != null && root.has("mods") ? root.getAsJsonObject("mods") : new JsonObject();
            for (String mod : mods.keySet()) {
                JsonObject o = mods.getAsJsonObject(mod);
                if (o.has("volume")) setModVolume(mod, o.get("volume").getAsInt());
            }
        } catch (Exception e) {
            QuietPlease.LOGGER.error("Mod ses seviyeleri okunamadi", e);
        }
        try {
            ModOptions.read(root != null && root.has("options") ? root.getAsJsonObject("options") : null);
        } catch (Exception e) {
            QuietPlease.LOGGER.error("Ayarlar okunamadi, varsayilanlar kullaniliyor", e);
            ModOptions.reset();
        }
        try {
            Playlist.read(root != null && root.has("playlist") ? root.getAsJsonObject("playlist") : null);
        } catch (Exception e) {
            QuietPlease.LOGGER.error("Calma listesi okunamadi, bos liste kullaniliyor", e);
            Playlist.read(null);
        }
        recount();
    }

    /** Gelistirme testleri icin: genel ayarlarin ("options") kopyasi; restoreOptions ile geri yuklenir. */
    public static JsonObject snapshotOptions() {
        return ModOptions.write();
    }

    public static void restoreOptions(JsonObject options) {
        ModOptions.read(options);
    }

    /** Dosyanin tamami: parca ayarlari + genel ayarlar. */
    static JsonObject writeRoot() {
        JsonObject tracks = new JsonObject();
        new TreeMap<>(Map.copyOf(SETTINGS)).forEach((id, s) -> {
            JsonObject o = new JsonObject();
            o.addProperty("volume", s.volume());
            o.addProperty("enabled", s.enabled());
            tracks.add(id.toString(), o);
        });
        // Ozel gorseller: ses ayari varsayilan olan sarkinin kaydi sadece gorsel icin yazilir
        new TreeMap<>(TrackIcons.all()).forEach((id, spec) -> {
            JsonObject o = tracks.has(id.toString()) ? tracks.getAsJsonObject(id.toString()) : new JsonObject();
            o.addProperty("icon", spec);
            tracks.add(id.toString(), o);
        });
        JsonObject root = new JsonObject();
        root.add("tracks", tracks);
        JsonObject mods = new JsonObject();
        new TreeMap<>(Map.copyOf(MOD_VOLUME)).forEach((mod, v) -> {
            JsonObject o = new JsonObject();
            o.addProperty("volume", v);
            mods.add(mod, o);
        });
        root.add("mods", mods);
        root.add("options", ModOptions.write());
        root.add("playlist", Playlist.write());
        return root;
    }

    // ---------------------------------------------------------------- hazir ayarlar (preset)

    /** Hazir ayar adi: sadece harf, rakam, _ ve - (dosya adi olarak guvenli). */
    public static boolean isValidPresetName(String name) {
        return name.matches("[A-Za-z0-9_-]{1,64}");
    }

    private static Path presetDir() {
        return com.quietplease.platform.Services.PLATFORM.configDir().resolve(QuietPlease.MODID + "-presets");
    }

    public static Path presetFile(String name) {
        return presetDir().resolve(name + ".json");
    }

    /** Tum ayarlari (parcalar, ayarlar, calma listesi) config/quietplease-presets/&lt;ad&gt;.json dosyasina yazar. */
    public static Path exportPreset(String name) throws IOException {
        Path path = presetFile(name);
        writeAtomically(path, GSON.toJson(writeRoot()));
        return path;
    }

    /** Hazir ayari yukler ve config/quietplease.json olarak kaydeder. */
    public static void importPreset(String name) throws IOException {
        JsonObject root = GSON.fromJson(Files.readString(presetFile(name), StandardCharsets.UTF_8), JsonObject.class);
        if (root == null) throw new IOException("empty file");
        readRoot(root);
        save();
    }

    /** Kayitli hazir ayarlarin adlari (komut onerileri icin). */
    public static java.util.List<String> presetNames() {
        try (var files = Files.list(presetDir())) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .filter(MusicSettings::isValidPresetName)
                    .sorted().toList();
        } catch (IOException e) {
            return java.util.List.of();
        }
    }

    /** Yazilmayi bekleyen son dosya icerigi; null = bekleyen yok. */
    private static final AtomicReference<String> PENDING = new AtomicReference<>();
    private static final Object WRITE_LOCK = new Object();
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "QuietPlease-Save");
        t.setDaemon(true);
        return t;
    });

    static {
        // Oyun kapanirken yazilmayi bekleyen bir kayit varsa kaybolmasin
        Runtime.getRuntime().addShutdownHook(new Thread(MusicSettings::flush, "QuietPlease-SaveFlush"));
    }

    /**
     * Ayarlari kaydeder. Icerik hemen (oyunun kendi thread'inde) hazirlanir, diske yazma arka planda olur;
     * boylece oyun disk icin beklemez. Ust uste gelen kayitlarda sadece en sonuncusu yazilir.
     */
    public static void save() {
        String content;
        try {
            content = GSON.toJson(writeRoot());
        } catch (RuntimeException e) {
            QuietPlease.LOGGER.error("Ayarlar kaydedilemedi", e);
            return;
        }
        PENDING.set(content);
        WRITER.execute(MusicSettings::flush);
    }

    /** Bekleyen kaydi hemen yazar (arka plan thread'i ve oyun kapanisi). Yazilamazsa kayit sonraki denemeye saklanir. */
    public static void flush() {
        synchronized (WRITE_LOCK) {
            String content = PENDING.getAndSet(null);
            if (content == null) return;
            try {
                writeAtomically(file(), content);
            } catch (IOException e) {
                PENDING.compareAndSet(null, content);
                QuietPlease.LOGGER.error("{} yazilamadi", file(), e);
            }
        }
    }

    /**
     * Once yanindaki gecici dosyaya yazar, sonra tek adimda yerine tasir. Oyun yazarken cokerse ya da
     * bilgisayar kapanirsa eski dosya bozulmadan kalir. Dosyayi baska bir program (antivirus, yedekleme) o an
     * acik tutuyorsa kisa araliklarla, toplam yarim saniye kadar yeniden denenir.
     */
    private static void writeAtomically(Path target, String content) throws IOException {
        Files.createDirectories(target.getParent());
        for (int wait = 20; ; wait *= 2) {
            try {
                writeOnce(target, content);
                return;
            } catch (FileSystemException e) {
                if (wait > 320) throw e;
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    private static void writeOnce(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Okunamayan ayar dosyasini quietplease.json.broken olarak saklar; yoksa bir sonraki kayit onu
     * varsayilanlarla ezer ve oyuncunun ayarlari tamamen kaybolur.
     */
    private static void backupBroken(Path path) {
        Path backup = path.resolveSibling(path.getFileName() + ".broken");
        try {
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            QuietPlease.LOGGER.warn("Bozuk ayar dosyasinin kopyasi: {}", backup);
        } catch (IOException e) {
            QuietPlease.LOGGER.error("Bozuk ayar dosyasi yedeklenemedi", e);
        }
    }
}
