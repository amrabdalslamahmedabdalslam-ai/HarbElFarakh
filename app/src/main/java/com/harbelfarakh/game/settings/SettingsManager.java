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

    // ---------- تقدّم المهمات (بيانات حفظ — مسؤولية Java) ----------

    private static final String KEY_UNLOCKED_MISSIONS = "unlocked_missions";
    private static final String KEY_MISSION_STARS = "mission_stars";

    /** عدد المهمات المفتوحة حالياً (المهمة i مفتوحة إذا i < هذا العدد). */
    public int getUnlockedMissionCount(int totalMissions) {
        int v = prefs.getInt(KEY_UNLOCKED_MISSIONS, 1);
        return Math.max(1, Math.min(totalMissions, v));
    }

    /** فتح المهمة التالية بعد إكمال completedIndex. */
    public void unlockNextAfter(int completedIndex, int totalMissions) {
        int need = Math.min(totalMissions, completedIndex + 2);
        if (need > getUnlockedMissionCount(totalMissions)) {
            prefs.edit().putInt(KEY_UNLOCKED_MISSIONS, need).apply();
        }
    }

    /** نجوم مهمة مخزّنة (0..3). */
    public int getMissionStars(int missionIndex) {
        if (missionIndex < 0) return 0;
        String raw = prefs.getString(KEY_MISSION_STARS, "");
        if (raw.isEmpty()) return 0;
        String[] parts = raw.split(",");
        if (missionIndex >= parts.length) return 0;
        try {
            return Math.max(0, Math.min(3, Integer.parseInt(parts[missionIndex])));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /** حفظ نجوم مهمة (يبقي الأفضل). القائمة مفصولة بفواصل بطول العدد الكلي. */
    public void saveMissionStars(int missionIndex, int stars, int totalMissions) {
        if (missionIndex < 0 || missionIndex >= totalMissions) return;
        int[] arr = new int[totalMissions];
        String raw = prefs.getString(KEY_MISSION_STARS, "");
        if (!raw.isEmpty()) {
            String[] parts = raw.split(",");
            for (int i = 0; i < Math.min(parts.length, totalMissions); i++) {
                try {
                    arr[i] = Math.max(0, Math.min(3, Integer.parseInt(parts[i])));
                } catch (NumberFormatException ex) {
                    arr[i] = 0;
                }
            }
        }
        arr[missionIndex] = Math.max(arr[missionIndex],
                Math.max(0, Math.min(3, stars)));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < totalMissions; i++) {
            if (i > 0) sb.append(',');
            sb.append(arr[i]);
        }
        prefs.edit().putString(KEY_MISSION_STARS, sb.toString()).apply();
    }

}
