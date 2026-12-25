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
 * Low-latency 3D spatial SoundPool SFX (equal-power stereo panning, depth
 * attenuation, pitch variety) + looping MediaPlayer soundtrack from assets/.
 */
public class SoundManager {
    private static final float VW = WaveFactory.VW;
    private static final float VH = WaveFactory.VH;

    private final Context ctx;
    private final SaveData save;
    private final Random rng = new Random();
    private SoundPool pool;
    private MediaPlayer bgm;
    private Vibrator vibrator;

    private int sfxLaser, sfxBoom, sfxCluck, sfxEgg, sfxPowerup, sfxNuke;
    private int sfxChickenHit1, sfxChickenHit2, sfxChickenHitBoss, sfxFeatherPop;

    private String currentTrack = "";
    private long lastLaserMs = 0;
    private long lastCluckMs = 0;
    private long lastHitSquawkMs = 0;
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
                        .setMaxStreams(14)
                        .setAudioAttributes(attrs)
                        .build();
            } else {
                pool = new SoundPool(14, AudioManager.STREAM_MUSIC, 0);
            }
            sfxLaser = loadSfx("laser.wav");
            sfxBoom = loadSfx("boom.wav");
            sfxCluck = loadSfx("cluck.wav");
            sfxChickenHit1 = loadSfx("chicken_hit_1.wav");
            sfxChickenHit2 = loadSfx("chicken_hit_2.wav");
            sfxChickenHitBoss = loadSfx("chicken_hit_boss.wav");
            sfxFeatherPop = loadSfx("feather_pop.wav");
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
        playSfx3D(id, vol, VW * 0.5f, VH * 0.5f, rateMin, rateMax, false);
    }

    /**
     * Equal-power stereo panning (-1..+1 from world X) + optional distance attenuation (world Y).
     */
    private void playSfx3D(int id, float vol, float worldX, float worldY,
                           float rateMin, float rateMax, boolean attenuateDepth) {
        if (save.muteSfx || pool == null || id == 0 || paused) return;
        float pan = Math.max(-1f, Math.min(1f, (worldX - VW * 0.5f) / (VW * 0.48f)));
        // Equal-power pan law so center and sides maintain smooth 3D presence
        double angle = (pan + 1.0) * Math.PI * 0.25;
        float left = (float) Math.cos(angle);
        float right = (float) Math.sin(angle);

        float distGain = 1f;
        if (attenuateDepth) {
            // Closer chickens (larger Y toward player) sound fuller & louder
            float normY = Math.max(0f, Math.min(1f, worldY / VH));
            distGain = 0.68f + normY * 0.42f;
        }

        float lv = Math.min(1f, vol * left * distGain * 1.15f);
        float rv = Math.min(1f, vol * right * distGain * 1.15f);
        float rate = rateMin + rng.nextFloat() * (rateMax - rateMin);
        try {
            pool.play(id, lv, rv, 1, 0, rate);
        } catch (Exception ignored) {}
    }

    public void playLaser(int weaponIdx) {
        playLaser3D(weaponIdx, VW * 0.5f);
    }

    public void playLaser3D(int weaponIdx, float worldX) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastLaserMs < 75) return;
        lastLaserMs = now;
        float baseRate = 0.86f + (weaponIdx % 5) * 0.08f;
        playSfx3D(sfxLaser, 0.22f, worldX, VH - 200f, baseRate - 0.05f, baseRate + 0.05f, false);
    }

    /**
     * Snappy 3D Chicken Invaders-style squawk when a bullet strikes a chicken!
     * kind: 0=white, 1=red commander, 2=blue shield, 3=green diver, 4=armored, 5=gold bonus, 99=boss
     */
    public void playChickenHit3D(float worldX, float worldY, int kind) {
        long now = android.os.SystemClock.uptimeMillis();
        long minGap = (kind == 99) ? 95 : 68;
        if (now - lastHitSquawkMs < minGap) return;
        lastHitSquawkMs = now;

        int id;
        float rMin, rMax, vol;
        if (kind == 99) {
            id = sfxChickenHitBoss;
            rMin = 0.64f;
            rMax = 0.78f;
            vol = 0.68f;
        } else if (kind == 4 || kind == 1) {
            id = rng.nextBoolean() ? sfxChickenHitBoss : sfxChickenHit1;
            rMin = 0.84f;
            rMax = 0.98f;
            vol = 0.56f;
        } else if (kind == 5) {
            id = sfxChickenHit2;
            rMin = 1.18f;
            rMax = 1.36f;
            vol = 0.58f;
        } else if (kind == 2) {
            id = rng.nextBoolean() ? sfxChickenHit1 : sfxChickenHit2;
            rMin = 1.02f;
            rMax = 1.18f;
            vol = 0.50f;
        } else {
            id = rng.nextBoolean() ? sfxChickenHit1 : sfxChickenHit2;
            rMin = 0.92f;
            rMax = 1.18f;
            vol = 0.54f;
        }
        playSfx3D(id, vol, worldX, worldY, rMin, rMax, true);
    }

    public void playCluck() {
        playCluck3D(VW * 0.5f, VH * 0.35f, 1.0f);
    }

    public void playCluck3D(float worldX, float worldY, float scale) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastCluckMs < 95) return;
        lastCluckMs = now;
        float pitchBase = (scale > 1.8f) ? 0.68f : 1.0f;
        playSfx3D(sfxCluck, Math.min(0.85f, 0.52f + scale * 0.12f),
                worldX, worldY, pitchBase - 0.10f, pitchBase + 0.14f, true);
        if (scale <= 1.5f) {
            playSfx3D(sfxFeatherPop, 0.42f, worldX, worldY, 0.90f, 1.25f, true);
        }
    }

    public void playBoom(float scale) {
        playBoom3D(VW * 0.5f, VH * 0.45f, scale);
    }

    public void playBoom3D(float worldX, float worldY, float scale) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastBoomMs < 55) return;
        lastBoomMs = now;
        float vol = Math.min(0.75f, 0.34f + scale * 0.20f);
        float pitch = Math.max(0.62f, 1.10f - scale * 0.12f);
        playSfx3D(sfxBoom, vol, worldX, worldY, pitch - 0.08f, pitch + 0.08f, true);
    }

    public void playEgg() {
        playEgg3D(VW * 0.5f, VH * 0.35f);
    }

    public void playEgg3D(float worldX, float worldY) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastEggMs < 130) return;
        lastEggMs = now;
        playSfx3D(sfxEgg, 0.28f, worldX, worldY, 0.88f, 1.14f, true);
    }

    public void playPowerup() {
        playSfx(sfxPowerup, 0.65f, 0.98f, 1.05f);
    }

    public void playPowerup3D(float worldX, float worldY) {
        playSfx3D(sfxPowerup, 0.68f, worldX, worldY, 0.98f, 1.06f, false);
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
