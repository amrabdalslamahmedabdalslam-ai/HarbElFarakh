package com.mygame.space;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;
import android.os.Vibrator;

import java.util.Random;

/**
 * Low-latency SoundPool SFX + looping MediaPlayer soundtrack loaded from assets/.
 */
public class SoundManager {
    private final Context ctx;
    private final SaveData save;
    private final Random rng = new Random();
    private SoundPool pool;
    private MediaPlayer bgm;
    private Vibrator vibrator;

    private int sfxLaser, sfxBoom, sfxCluck, sfxEgg, sfxPowerup, sfxNuke;
    private String currentTrack = "";
    private long lastLaserMs = 0;
    private long lastCluckMs = 0;
    private long lastBoomMs = 0;
    private long lastEggMs = 0;
    private boolean paused = false;

    public SoundManager(Context ctx, SaveData save) {
        this.ctx = ctx.getApplicationContext();
        this.save = save;
        try {
            vibrator = (Vibrator) this.ctx.getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Exception ignored) {}
        initPool();
    }

    @SuppressWarnings("deprecation")
    private void initPool() {
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                pool = new SoundPool.Builder()
                        .setMaxStreams(10)
                        .setAudioAttributes(attrs)
                        .build();
            } else {
                pool = new SoundPool(10, AudioManager.STREAM_MUSIC, 0);
            }
            sfxLaser = loadSfx("laser.wav");
            sfxBoom = loadSfx("boom.wav");
            sfxCluck = loadSfx("cluck.wav");
            sfxEgg = loadSfx("egg.wav");
            sfxPowerup = loadSfx("powerup.wav");
            sfxNuke = loadSfx("nuke_epic.wav");
        } catch (Exception ignored) {}
    }

    private int loadSfx(String assetName) {
        if (pool == null) return 0;
        try (AssetFileDescriptor afd = ctx.getAssets().openFd(assetName)) {
            return pool.load(afd, 1);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private void playSfx(int id, float vol, float rateMin, float rateMax) {
        if (save.muteSfx || pool == null || id == 0 || paused) return;
        float rate = rateMin + rng.nextFloat() * (rateMax - rateMin);
        try {
            pool.play(id, vol, vol, 1, 0, rate);
        } catch (Exception ignored) {}
    }

    public void playLaser(int weaponIdx) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastLaserMs < 75) return;
        lastLaserMs = now;
        float baseRate = 0.85f + (weaponIdx % 5) * 0.08f;
        playSfx(sfxLaser, 0.24f, baseRate - 0.06f, baseRate + 0.06f);
    }

    public void playBoom(float scale) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastBoomMs < 55) return;
        lastBoomMs = now;
        float vol = Math.min(0.75f, 0.35f + scale * 0.2f);
        float pitch = Math.max(0.65f, 1.1f - scale * 0.12f);
        playSfx(sfxBoom, vol, pitch - 0.08f, pitch + 0.08f);
    }

    public void playCluck() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastCluckMs < 110) return;
        lastCluckMs = now;
        playSfx(sfxCluck, 0.40f, 0.88f, 1.18f);
    }

    public void playEgg() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastEggMs < 140) return;
        lastEggMs = now;
        playSfx(sfxEgg, 0.28f, 0.90f, 1.12f);
    }

    public void playPowerup() {
        playSfx(sfxPowerup, 0.65f, 0.98f, 1.05f);
    }

    public void playClick() {
        playSfx(sfxPowerup, 0.22f, 1.35f, 1.45f);
    }

    public void playNuke() {
        playSfx(sfxNuke, 0.95f, 0.98f, 1.02f);
        vibrate(140);
    }

    public void playHit() {
        playBoom(1.4f);
        vibrate(95);
    }

    public void playWin() {
        playSfx(sfxPowerup, 0.78f, 1.10f, 1.15f);
        vibrate(60);
    }

    @SuppressWarnings("deprecation")
    public void vibrate(long ms) {
        if (!save.vibrate || vibrator == null || paused) return;
        try {
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(ms);
            }
        } catch (Exception ignored) {}
    }

    public void playMenuMusic() {
        playTrack("bgm_2.ogg", 0.50f);
    }

    public void playLevelMusic(int level, boolean isBoss) {
        if (isBoss) {
            playTrack("bgm_8.ogg", 0.58f);
            return;
        }
        // Rotate across full epic soundtrack (avoid tiny short loops bgm_1/bgm_10 when possible)
        int[] stageTracks = {3, 4, 5, 6, 7, 9, 2};
        int idx = ((level - 1) / 3) % stageTracks.length;
        playTrack("bgm_" + stageTracks[idx] + ".ogg", 0.45f);
    }

    public void playTrack(String assetName, float volume) {
        if (save.muteMusic) {
            currentTrack = assetName;
            stopMusicPlayer();
            return;
        }
        if (assetName.equals(currentTrack) && bgm != null) {
            try {
                bgm.setVolume(volume, volume);
                if (!paused && !bgm.isPlaying()) bgm.start();
            } catch (Exception ignored) {}
            return;
        }
        currentTrack = assetName;
        stopMusicPlayer();
        try (AssetFileDescriptor afd = ctx.getAssets().openFd(assetName)) {
            bgm = new MediaPlayer();
            bgm.setAudioStreamType(AudioManager.STREAM_MUSIC);
            bgm.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            bgm.setLooping(true);
            bgm.setVolume(volume, volume);
            bgm.prepare();
            if (!paused) bgm.start();
        } catch (Exception ignored) {
            stopMusicPlayer();
        }
    }

    public void applyMuteState() {
        if (save.muteMusic) {
            stopMusicPlayer();
        } else if (!currentTrack.isEmpty()) {
            String t = currentTrack;
            currentTrack = "";
            playTrack(t, 0.48f);
        }
    }

    private void stopMusicPlayer() {
        if (bgm != null) {
            try {
                if (bgm.isPlaying()) bgm.stop();
                bgm.release();
            } catch (Exception ignored) {}
            bgm = null;
        }
    }

    public void onPause() {
        paused = true;
        if (bgm != null) {
            try {
                if (bgm.isPlaying()) bgm.pause();
            } catch (Exception ignored) {}
        }
        if (pool != null) {
            try {
                pool.autoPause();
            } catch (Exception ignored) {}
        }
    }

    public void onResume() {
        paused = false;
        if (!save.muteMusic && bgm != null) {
            try {
                bgm.start();
            } catch (Exception ignored) {}
        } else if (!save.muteMusic && !currentTrack.isEmpty()) {
            String t = currentTrack;
            currentTrack = "";
            playTrack(t, 0.48f);
        }
        if (pool != null) {
            try {
                pool.autoResume();
            } catch (Exception ignored) {}
        }
    }

    public void release() {
        stopMusicPlayer();
        if (pool != null) {
            try {
                pool.release();
            } catch (Exception ignored) {}
            pool = null;
        }
    }
}
