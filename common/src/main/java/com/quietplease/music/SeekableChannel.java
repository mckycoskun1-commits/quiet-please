package com.quietplease.music;

import net.minecraft.client.sounds.AudioStream;

/** Minecraft'in ses kanalina (ChannelMixin) eklenen sarma islemleri. Ses is parcaciginda cagrilir. */
public interface SeekableChannel {

    /** Kanal bir akistan mi caliyor (uzun sesler) yoksa bellekteki tek parca sesten mi. */
    boolean quietplease$isStreaming();

    /** Akisi yenisiyle degistirir: kuyruktaki parcalar atilir, yeni akis bastan doldurulur, calma durumu korunur. */
    void quietplease$replaceStream(AudioStream next);

    /** Bellekteki seste konumu degistirir. */
    void quietplease$seekStatic(float seconds);
}
