package com.mygame.space;

import android.content.Context;
import android.content.SharedPreferences;

public class SaveData {
    private static final String PREFS_MAIN = "chicken_pro"; // Keep existing progress after rebranding.
    private static final String PREFS_CI4 = "ci4"; // Legacy progress migration.

    public int coins = 0;
    public int highScore = 0;
    public int totalKills = 0;
    public int selPlane = 0;
    public int unlockedPlanes = 1; // bitmask for 10 planes
    public int nukes = 2;
    public int satellites = 0; // max 4
    public int keys = 0;
    public int food = 0;
    public int activeWeapon = 0;
    public int[] planeUpgrades = new int[10];
    public int[] weaponLevels = new int[10];
    public int unlockedWeapons = 1; // bitmask, Ion always unlocked
    public int[] starsEarned = new int[101]; // 1..100
    public boolean muteMusic = false;
    public boolean muteSfx = false;
    public boolean vibrate = true;

    private final SharedPreferences prefs;

    public SaveData(Context ctx) {
        prefs = ctx.getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE);
        SharedPreferences legacy = ctx.getSharedPreferences(PREFS_CI4, Context.MODE_PRIVATE);

        coins = prefs.getInt("coins", 100);
        highScore = prefs.getInt("highScore", 0);
        totalKills = prefs.getInt("totalKills", 0);
        selPlane = clamp(prefs.getInt("sel", 0), 0, 9);
        unlockedPlanes = prefs.getInt("unl", 1) | 1;
        nukes = prefs.getInt("nukes", 2);
        satellites = clamp(prefs.getInt("sats", legacy.getInt("s", 0)), 0, 4);
        keys = prefs.getInt("keys", legacy.getInt("k", 0));
        food = prefs.getInt("food", legacy.getInt("f", 0));
        activeWeapon = clamp(prefs.getInt("wepIdx", legacy.getInt("w", 0)), 0, 9);
        unlockedWeapons = prefs.getInt("unlWep", 1) | 1 | (1 << activeWeapon);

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
        for (int i = 1; i <= 100; i++) {
            starsEarned[i] = clamp(prefs.getInt("st_" + i, 0), 0, 3);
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
        e.putBoolean("mute", muteMusic && muteSfx);
        e.putBoolean("muteMusic", muteMusic);
        e.putBoolean("muteSfx", muteSfx);
        e.putBoolean("vibrate", vibrate);
        for (int i = 0; i < 10; i++) {
            e.putInt("upg_" + i, planeUpgrades[i]);
            e.putInt("wl_" + i, weaponLevels[i]);
        }
        for (int i = 1; i <= 100; i++) {
            e.putInt("st_" + i, starsEarned[i]);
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

    public boolean isLevelOpen(int lvl) {
        if (lvl <= 1) return true;
        if (lvl > 100) return false;
        return starsEarned[lvl - 1] > 0;
    }

    public int getHighestUnlockedLevel() {
        int hi = 1;
        for (int i = 1; i <= 100; i++) {
            if (isLevelOpen(i)) hi = i;
        }
        return hi;
    }

    public int getTotalStars() {
        int total = 0;
        for (int i = 1; i <= 100; i++) total += starsEarned[i];
        return total;
    }

    public String getRankTitle() {
        if (totalKills >= 1200) return "أسطورة المجرة GeoAMR";
        if (totalKills >= 600) return "مارشال الفضاء";
        if (totalKills >= 300) return "قائد الأسطول";
        if (totalKills >= 140) return "نقيب مجري";
        if (totalKills >= 50) return "ملازم طيار";
        return "مجند فضائي";
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
