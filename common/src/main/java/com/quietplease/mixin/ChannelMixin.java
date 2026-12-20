package com.quietplease.mixin;

import com.mojang.blaze3d.audio.Channel;
import com.quietplease.QuietPlease;
import com.quietplease.music.SeekableChannel;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Sarkida ileri/geri sarma. Minecraft uzun sesleri 1 saniyelik parcalar halinde kanala akitir ve sarma bilmez:
 * sarmak icin ayni dosyanin istenen saniyeden baslayan yeni bir akisi kanala takilir. Kanal ve ses ayni kalir,
 * boylece oyun sarkinin bittigini sanmaz.
 */
@Mixin(Channel.class)
public abstract class ChannelMixin implements SeekableChannel {

    @Shadow
    @Final
    private int source;

    @Shadow
    @Final
    private AtomicBoolean initialized;

    @Shadow
    private AudioStream stream;

    @Shadow
    private int removeProcessedBuffers() {
        throw new AssertionError();
    }

    @Shadow
    public abstract void attachBufferStream(AudioStream stream);

    @Override
    public boolean quietplease$isStreaming() {
        return stream != null;
    }

    @Override
    public void quietplease$replaceStream(AudioStream next) {
        if (!initialized.get() || stream == null) {
            close(next);
            return;
        }
        int state = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
        if (state == AL10.AL_STOPPED) {
            close(next);
            return;
        }
        AL10.alSourceStop(source);
        removeProcessedBuffers();
        AudioStream old = stream;
        stream = null;
        close(old);
        attachBufferStream(next);
        AL10.alSourcePlay(source);
        if (state == AL10.AL_PAUSED) AL10.alSourcePause(source);
    }

    @Override
    public void quietplease$seekStatic(float seconds) {
        if (initialized.get() && stream == null) AL10.alSourcef(source, AL11.AL_SEC_OFFSET, Math.max(0, seconds));
    }

    private static void close(AudioStream s) {
        try {
            s.close();
        } catch (IOException e) {
            QuietPlease.LOGGER.warn("Ses akisi kapatilamadi: {}", e.toString());
        }
    }
}
