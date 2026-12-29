package com.harbelfarakh.game.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.harbelfarakh.game.GameEventListener;
import com.harbelfarakh.game.R;

import java.util.HashMap;
import java.util.Map;

/**
 * مسؤولية Java عن الصوت بالكامل: تحميل الأصوات المولّدة برمجياً
 * (في res/raw) وتشغيلها عند وصول الأحداث من محرك C++.
 *
 * <p>لا يحتفظ هذا الكلاس بأي حالة لعب — يترجم رقم الحدث القادم من
 * المحرك إلى صوت فقط، وهو آمن للاستدعاء من خيط الـ Native.</p>
 */
public final class SoundManager {

    private SoundPool soundPool;
    private final Map<Integer, Integer> soundByEvent = new HashMap<>();
    private volatile boolean enabled = true;
    private volatile boolean ready = false;

    /** تُستدعى مرة واحدة من MainActivity.onCreate. */
    public void init(Context context) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(16)
                .setAudioAttributes(attrs)
                .build();

        // ربط كل حدث محرك بصوت مولّد برمجياً (انظر tools/generate_sounds.py)
        load(GameEventListener.EVENT_SHOOT, context, R.raw.shoot);
        load(GameEventListener.EVENT_CHICK_HIT, context, R.raw.hit);
        load(GameEventListener.EVENT_CHICK_DIE, context, R.raw.chick_die);
        load(GameEventListener.EVENT_EXPLOSION, context, R.raw.explosion);
        load(GameEventListener.EVENT_PLAYER_HIT, context, R.raw.player_hit);
        load(GameEventListener.EVENT_PLAYER_DIE, context, R.raw.explosion_big);
        load(GameEventListener.EVENT_POWER_UP, context, R.raw.powerup);
        load(GameEventListener.EVENT_MISSILE_LAUNCH, context, R.raw.missile);
        load(GameEventListener.EVENT_WAVE_START, context, R.raw.wave);
        load(GameEventListener.EVENT_BOSS_WARN, context, R.raw.boss_warn);
        load(GameEventListener.EVENT_BOSS_DIE, context, R.raw.explosion_big);
        load(GameEventListener.EVENT_WAVE_CLEAR, context, R.raw.wave_clear);
        load(GameEventListener.EVENT_SHIELD_BLOCK, context, R.raw.shield);
        load(GameEventListener.EVENT_GAME_OVER, context, R.raw.gameover);
        load(GameEventListener.EVENT_CLICK, context, R.raw.click);
        load(GameEventListener.EVENT_EGG_LOB, context, R.raw.egg_lob);
        load(GameEventListener.EVENT_MISSION_COMPLETE, context, R.raw.wave_clear);

        ready = true;
    }

    private void load(int eventId, Context context, int resId) {
        int id = soundPool.load(context, resId, 1);
        if (id != 0) {
            soundByEvent.put(eventId, id);
        }
    }

    /** تفعيل/إيقاف كل الأصوات (تُحفظ القيمة في SettingsManager). */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * تشغيل صوت حدث قادم من المحرك. آمن من خيط الـ Native:
     * SoundPool يقبل الاستدعاء من أي خيط.
     */
    public void play(int eventId) {
        if (!ready || !enabled || soundPool == null) return;
        Integer soundId = soundByEvent.get(eventId);
        if (soundId == null) return;

        // خفض حجم بعض الأصوات المتكررة حتى لا تطغى على البقية
        float volume = 1.0f;
        if (eventId == GameEventListener.EVENT_SHOOT) volume = 0.35f;
        else if (eventId == GameEventListener.EVENT_EGG_LOB) volume = 0.30f;
        else if (eventId == GameEventListener.EVENT_CHICK_HIT) volume = 0.55f;

        soundPool.play(soundId, volume, volume, 1, 0, 1.0f);
    }

    /** تشغيل صوت نقرة واجهة محلي (من Java مباشرة). */
    public void playClick() {
        play(GameEventListener.EVENT_CLICK);
    }

    public void release() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        ready = false;
        soundByEvent.clear();
    }
}
