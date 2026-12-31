package com.mygame.space;

import android.content.Context;
import android.content.SharedPreferences;

public class SaveData {
    private static final String PREFS_MAIN = "chicken_pro";
    private static final String PREFS_CI4 = "ci4";

    public static final int NUM_MISSIONS = 12;
    public static final int DIFF_ROOKIE = 0;
    public static final int DIFF_VETERAN = 1;
    public static final int DIFF_SUPERSTAR = 2;

    public int coins = 0;
    public int highScore = 0;
    public int totalKills = 0;
    public int selPlane = 0;
    public int unlockedPlanes = 1; // bitmask for 10 planes
    public int nukes = 3;
    public int satellites = 0; // max 4
    public int keys = 0;
    public int food = 0;
    public int activeWeapon = 0;
    public int difficulty = DIFF_ROOKIE;
    public int[] planeUpgrades = new int[10];
    public int[] weaponLevels = new int[10];
    public int unlockedWeapons = 1; // bitmask, Ion always unlocked
    public int[] missionMedals = new int[NUM_MISSIONS + 1]; // 1..12, 0..3 medals
    public int[] missionBestWave = new int[NUM_MISSIONS + 1]; // 1..12, 0..10 waves
    public int[] missionBestScore = new int[NUM_MISSIONS + 1]; // 1..12
    public boolean muteMusic = false;
    public boolean muteSfx = false;
    public boolean vibrate = true;

    private final SharedPreferences prefs;

    public SaveData(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE);
        SharedPreferences legacy = ctx.getSharedPreferences(PREFS_CI4, Context.MODE_PRIVATE);

        coins = prefs.getInt("coins", 150);
        highScore = prefs.getInt("highScore", 0);
        totalKills = prefs.getInt("totalKills", 0);
        selPlane = clamp(prefs.getInt("sel", 0), 0, 9);
        unlockedPlanes = prefs.getInt("unl", 1) | 1;
        nukes = prefs.getInt("nukes", 3);
        satellites = clamp(prefs.getInt("sats", legacy.getInt("s", 0)), 0, 4);
        keys = prefs.getInt("keys", legacy.getInt("k", 0));
        food = prefs.getInt("food", legacy.getInt("f", 0));
        activeWeapon = clamp(prefs.getInt("wepIdx", legacy.getInt("w", 0)), 0, 9);
        unlockedWeapons = prefs.getInt("unlWep", 1) | 1 | (1 << activeWeapon);
        difficulty = clamp(prefs.getInt("difficulty", DIFF_ROOKIE), DIFF_ROOKIE, DIFF_SUPERSTAR);

        boolean oldMute = prefs.getBoolean("mute", false);
        muteMusic = prefs.getBoolean("muteMusic", oldMute);
        muteSfx = prefs.getBoolean("muteSfx", oldMute);
        vibrate = prefs.getBoolean("vibrate", true);

        int legacyWepLvl = clamp(legacy.getInt("l", 1), 1, 12);
        for (int i = 0; i < 10; i++) {
            planeUpgrades[i] = clamp(prefs.getInt("upg_" + i, 1), 1, 10);
            int defWL = (i == activeWeapon) ? legacyWepLvl : 1;
            weaponLevels[i] = clamp(prefs.getInt("wl_" + i, defWL), 1, 12);
        }

        // Load new 12-mission progress; gently migrate legacy st_1..100 if present
        boolean hasMissionKeys = prefs.contains("mm_1");
        for (int m = 1; m <= NUM_MISSIONS; m++) {
            if (hasMissionKeys) {
                missionMedals[m] = clamp(prefs.getInt("mm_" + m, 0), 0, 3);
                missionBestWave[m] = clamp(prefs.getInt("mw_" + m, 0), 0, 10);
                missionBestScore[m] = prefs.getInt("ms_" + m, 0);
            } else {
                // Map old level 1..100 roughly into missions 1..12
                int legacyLvl = Math.min(100, (m - 1) * 8 + 1);
                int oldSt = clamp(prefs.getInt("st_" + legacyLvl, 0), 0, 3);
                missionMedals[m] = oldSt;
                missionBestWave[m] = oldSt > 0 ? 10 : 0;
                missionBestScore[m] = 0;
            }
        }
    }

    public void save() {
        SharedPreferences.Editor e = prefs.edit();
        e.putInt("coins", coins);
        e.putInt("highScore", highScore);
        e.putInt("totalKills", totalKills);
        e.putInt("sel", selPlane);
        e.putInt("unl", unlockedPlanes);
        e.putInt("nukes", nukes);
        e.putInt("sats", satellites);
        e.putInt("keys", keys);
        e.putInt("food", food);
        e.putInt("wepIdx", activeWeapon);
        e.putInt("unlWep", unlockedWeapons);
        e.putInt("difficulty", difficulty);
        e.putBoolean("mute", muteMusic && muteSfx);
        e.putBoolean("muteMusic", muteMusic);
        e.putBoolean("muteSfx", muteSfx);
        e.putBoolean("vibrate", vibrate);
        for (int i = 0; i < 10; i++) {
            e.putInt("upg_" + i, planeUpgrades[i]);
            e.putInt("wl_" + i, weaponLevels[i]);
        }
        for (int m = 1; m <= NUM_MISSIONS; m++) {
            e.putInt("mm_" + m, missionMedals[m]);
            e.putInt("mw_" + m, missionBestWave[m]);
            e.putInt("ms_" + m, missionBestScore[m]);
        }
        e.apply();
    }

    public boolean isPlaneUnlocked(int idx) {
        return (unlockedPlanes & (1 << idx)) != 0;
    }

    public void unlockPlane(int idx) {
        unlockedPlanes |= (1 << idx);
    }

    public boolean isWeaponUnlocked(int idx) {
        return (unlockedWeapons & (1 << idx)) != 0;
    }

    public void unlockWeapon(int idx) {
        unlockedWeapons |= (1 << idx);
    }

    public boolean isMissionOpen(int mission) {
        if (mission <= 1) return true;
        if (mission > NUM_MISSIONS) return false;
        return missionMedals[mission - 1] > 0;
    }

    public int getHighestUnlockedMission() {
        int hi = 1;
        for (int m = 1; m <= NUM_MISSIONS; m++) {
            if (isMissionOpen(m)) hi = m;
        }
        return hi;
    }

    public int getTotalMedals() {
        int total = 0;
        for (int m = 1; m <= NUM_MISSIONS; m++) total += missionMedals[m];
        return total;
    }

    public String getDifficultyName() {
        if (difficulty == DIFF_VETERAN) return "محترف";
        if (difficulty == DIFF_SUPERSTAR) return "أسطوري";
        return "مبتدئ";
    }

    public float getDifficultyHpMult() {
        if (difficulty == DIFF_VETERAN) return 1.45f;
        if (difficulty == DIFF_SUPERSTAR) return 2.0f;
        return 1.0f;
    }

    public float getDifficultyRewardMult() {
        if (difficulty == DIFF_VETERAN) return 1.5f;
        if (difficulty == DIFF_SUPERSTAR) return 2.2f;
        return 1.0f;
    }

    public String getRankTitle() {
        if (totalKills >= 1600) return "أسطورة المجرة GeoAMR";
        if (totalKills >= 850) return "مارشال الفضاء";
        if (totalKills >= 420) return "قائد الأسطول";
        if (totalKills >= 180) return "نقيب مجري";
        if (totalKills >= 60) return "ملازم طيار";
        return "مجند فضائي";
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
