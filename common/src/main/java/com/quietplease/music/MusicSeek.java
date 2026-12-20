package com.quietplease.music;

import com.quietplease.QuietPlease;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;

/**
 * Calan bir arka plan sarkisinin konumu ve sarilmasi. Konum karistiricinin (MusicMixer) tuttugu baslangic
 * zamanindan gelir. Sarmak icin dosya arka planda bastan acilip istenen saniyeye kadar okunarak atlanir, sonra
 * kanala takilir (ChannelMixin); bu sirada sarki eski yerinden calmaya devam eder.
 */
public final class MusicSeek {

    /** Her sesin son sarma istegi: ust uste tiklanirsa sadece sonuncusu uygulanir. */
    private static final Map<SoundInstance, Integer> LATEST = Collections.synchronizedMap(new IdentityHashMap<>());
    private static int counter;
    /** Test icin: kanala takilan yeni akis sayisi. */
    public static final java.util.concurrent.atomic.AtomicInteger SWAPS = new java.util.concurrent.atomic.AtomicInteger();

    private MusicSeek() {}

    private static Map<SoundInstance, ChannelAccess.ChannelHandle> channels() {
        SoundEngine engine = ((com.quietplease.mixin.SoundManagerAccessor) Minecraft.getInstance().getSoundManager()).quietplease$getSoundEngine();
        return ((com.quietplease.mixin.SoundEngineAccessor) engine).quietplease$getInstanceToChannel();
    }

    /** Panelde gosterilen parcanin calan sesi (sadece arka plan muzigi sarilabilir); yoksa null. */
    @Nullable
    public static SoundInstance instanceOf(MusicTrack track) {
        for (Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> e : channels().entrySet()) {
            SoundInstance s = e.getKey();
            if (s.getSource() != SoundSource.MUSIC || s instanceof MusicPreview.PreviewSound || e.getValue().isStopped()
                    || MusicControl.isFadingOut(s)) continue;
            Sound sound = sound(s);
            if (sound != null && sound.getLocation().equals(track.id())) return s;
        }
        return null;
    }

    @Nullable
    private static Sound sound(SoundInstance s) {
        try {
            return s.getSound();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Calan konum (sn); bilinmiyorsa -1. */
    public static int positionSeconds(SoundInstance s) {
        long ms = MusicMixer.positionMs(s);
        return ms < 0 ? -1 : (int) (ms / 1000);
    }

    /** Sarkinin uzunlugu (sn); okunamadiysa ya da daha okunuyorsa -1. */
    public static int lengthSeconds(SoundInstance s) {
        return Playlist.durationSeconds(sound(s));
    }

    /** Sesi verilen saniyeye sarar. */
    public static void seek(SoundInstance instance, int seconds) {
        ChannelAccess.ChannelHandle handle = channels().get(instance);
        Sound sound = sound(instance);
        if (handle == null || handle.isStopped() || sound == null) return;
        int length = lengthSeconds(instance);
        int target = Math.max(0, length > 0 ? Math.min(seconds, length - 1) : seconds);
        MusicMixer.setPositionMs(instance, target * 1000L);
        Playlist.seeked(instance, target);

        if (!sound.shouldStream()) {
            handle.execute(c -> ((SeekableChannel) c).quietplease$seekStatic(target));
            return;
        }
        int token = ++counter;
        LATEST.put(instance, token);
        SoundEngine engine = ((com.quietplease.mixin.SoundManagerAccessor) Minecraft.getInstance().getSoundManager()).quietplease$getSoundEngine();
        CompletableFuture<AudioStream> opened = ((com.quietplease.mixin.SoundEngineAccessor) engine).quietplease$getSoundBuffers()
                .getStream(sound.getPath(), false);
        opened.thenApplyAsync(stream -> skip(stream, target), Util.backgroundExecutor()).whenComplete((stream, error) -> {
            if (error != null || stream == null) {
                if (error != null) QuietPlease.LOGGER.warn("Sarki sarilamadi: {} ({})", sound.getPath(), error.toString());
                return;
            }
            Integer latest = LATEST.get(instance);
            if (latest == null || latest != token || handle.isStopped()) {
                close(stream);
                return;
            }
            LATEST.remove(instance);
            handle.execute(c -> {
                ((SeekableChannel) c).quietplease$replaceStream(stream);
                SWAPS.incrementAndGet();
            });
        });
    }

    /** Akistan istenen saniyeye kadar okuyup atar. */
    private static AudioStream skip(AudioStream stream, int seconds) {
        try {
            AudioFormat f = stream.getFormat();
            long bytes = (long) (seconds * (double) f.getSampleRate()) * f.getFrameSize();
            while (bytes > 0) {
                ByteBuffer b = stream.read((int) Math.min(bytes, 64 * 1024));
                if (b == null || !b.hasRemaining()) break;
                bytes -= b.remaining();
            }
            return stream;
        } catch (IOException e) {
            close(stream);
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void close(AudioStream s) {
        try {
            s.close();
        } catch (IOException ignored) {
        }
    }
}
