package com.harbelfarakh.game;

/**
 * مستمع أحداث يُستدعى من الخيط الأصلي (Native Render Thread) في C++.
 *
 * <p>عقد التوافق: قيم الثوابت هنا يجب أن تطابق تماماً ترتيب الـ enums
 * في {@code game_engine.h} (GameEventType / GameState). أي تغيير في
 * جهة يجب أن يقابله تغيير في الجهة الأخرى في نفس الـ commit.</p>
 *
 * <p>تنبيه خيوط التشغيل: الاستدعاءات تأتي من خيط الـ Native، وليس خيط الواجهة.
 * أي تحديث واجهة يجب تمريره عبر {@code Activity.runOnUiThread}. أما تشغيل
 * الأصوات عبر SoundPool فآمن من أي خيط.</p>
 */
public interface GameEventListener {

    // ===== أحداث اللعب (تطابق GameEventType في C++) =====
    int EVENT_SHOOT = 0;
    int EVENT_CHICK_HIT = 1;
    int EVENT_CHICK_DIE = 2;
    int EVENT_EXPLOSION = 3;
    int EVENT_PLAYER_HIT = 4;
    int EVENT_PLAYER_DIE = 5;
    int EVENT_POWER_UP = 6;
    int EVENT_MISSILE_LAUNCH = 7;
    int EVENT_WAVE_START = 8;
    int EVENT_BOSS_WARN = 9;
    int EVENT_BOSS_DIE = 10;
    int EVENT_WAVE_CLEAR = 11;
    int EVENT_SHIELD_BLOCK = 12;
    int EVENT_GAME_OVER = 13;
    int EVENT_CLICK = 14;
    int EVENT_EGG_LOB = 15;
    int EVENT_MISSION_COMPLETE = 16;

    // ===== حالات اللعبة (تطابق GameState في C++) =====
    int STATE_MENU = 0;
    int STATE_PLAYING = 1;
    int STATE_PAUSED = 2;
    int STATE_GAME_OVER = 3;
    int STATE_MISSION_COMPLETE = 4;

    /** حدث صوتي/لعبي من المحرك. يُطلق من خيط الـ Native. */
    void onSoundEvent(int eventId);

    /** تغيّرت حالة اللعبة (Menu/Playing/Paused/GameOver). */
    void onGameStateChanged(int state);
}
