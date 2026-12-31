package com.newyear.countdown;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;

final class Sounds {
    private final Context context;
    private final SoundPool pool;
    private final AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private final int tick, beep, boom, crackle;
    private MediaPlayer player;

    Sounds(Context c) {
        context = c;
        pool = new SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build();
        tick = pool.load(c, R.raw.tick, 1);
        beep = pool.load(c, R.raw.beep, 1);
        boom = pool.load(c, R.raw.boom, 1);
        crackle = pool.load(c, R.raw.crackle, 1);
    }

    void tick() { pool.play(tick, .7f, .7f, 1, 0, 1f); }
    void beep(float rate) { pool.play(beep, 1f, 1f, 2, 0, rate); }
    void boom(float volume, float rate) { pool.play(boom, volume, volume, 1, 0, rate); }
    void crackle(float volume) { pool.play(crackle, volume, volume, 0, 0, 1f); }
    void intro() { music(R.raw.intro); }
    void midnight() { music(R.raw.midnight); }

    private void music(int res) {
        stopMusic();
        player = MediaPlayer.create(context, res, attrs, 0);
        if (player != null) player.start();
    }

    void stopMusic() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    void pause() {
        stopMusic();
        pool.autoPause();
    }

    void release() {
        stopMusic();
        pool.release();
    }
}
