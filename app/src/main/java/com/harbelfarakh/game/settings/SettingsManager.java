package com.harbelfarakh.game.settings;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * مسؤولية Java عن الحفظ والتحميل (Persistence) فقط:
 * - تفضيل الصوت (مفعّل/مكتوم)
 * - أفضل نتيجة تاريخية
 *
 * <p>ملاحظة Single Source of Truth: النقاط الحالية وحالة الكيانات
 * مملوكة لمحرك C++ وحده. هنا نحفظ فقط "رقماً قياسياً" يُقرأ من المحرك
 * عند انتهاء اللعبة — أي نسخة مستقلة متعارضة من بيانات اللعب.</p>
 */
public final class SettingsManager {

    private static final String PREFS_NAME = "harbelfarakh_settings";
    private static final String KEY_SOUND_ENABLED = "sound_enabled";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final String KEY_GAMES_PLAYED = "games_played";

    private final SharedPreferences prefs;

    public SettingsManager(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isSoundEnabled() {
        return prefs.getBoolean(KEY_SOUND_ENABLED, true);
    }

    public void setSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply();
    }

    public int getBestScore() {
        return prefs.getInt(KEY_BEST_SCORE, 0);
    }

    /**
     * حفظ النتيجة إن كانت رقماً قياسياً جديداً.
     * @return أفضل نتيجة (بعد التحديث إن حصل)
     */
    public int saveBestScoreIfHigher(int score) {
        int best = getBestScore();
        if (score > best) {
            best = score;
            prefs.edit().putInt(KEY_BEST_SCORE, best).apply();
        }
        return best;
    }

    public int getGamesPlayed() {
        return prefs.getInt(KEY_GAMES_PLAYED, 0);
    }

    public void incrementGamesPlayed() {
        prefs.edit().putInt(KEY_GAMES_PLAYED, getGamesPlayed() + 1).apply();
    }
}
