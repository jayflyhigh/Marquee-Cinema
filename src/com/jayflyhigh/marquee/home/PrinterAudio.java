package com.jayflyhigh.marquee.home;

import android.content.Context;
import android.media.*;
import com.jayflyhigh.marquee.cinema.R;

final class PrinterAudio {
    private final AudioManager manager;
    private SoundPool pool;
    final int engage, feed, latch, tear, confirm;
    private int motor;
    private final float gain;

    PrinterAudio(Context context, boolean enabled, PrinterVolume volume) {
        gain = volume.gain;
        manager = context.getSystemService(AudioManager.class);
        if (enabled) {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setLegacyStreamType(AudioManager.STREAM_SYSTEM).build();
            pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build();
        }
        engage = load(context, R.raw.engage);
        feed = load(context, R.raw.feed);
        latch = load(context, R.raw.latch);
        tear = load(context, R.raw.tear);
        confirm = load(context, R.raw.confirm);
    }

    private int load(Context context, int resource) {
        return pool == null ? 0 : pool.load(context, resource, 1);
    }

    void play(int sound, float rate) {
        if (pool == null || manager == null || manager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
                || manager.isStreamMute(AudioManager.STREAM_SYSTEM)) return;
        int stream = pool.play(sound, gain, gain, 1, 0, rate);
        if (sound == feed) motor = stream;
    }

    void stopFeed() { if (pool != null && motor != 0) pool.stop(motor); }
    void close() { if (pool != null) pool.release(); pool = null; }
}
