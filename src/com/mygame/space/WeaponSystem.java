package com.mygame.space;

/**
 * Defines the game's original energy weapons, heat limits, damage scaling, and traits.
 */
public class WeaponSystem {
    public static final int COUNT = 10;

    public static final String[] NAMES = {
            "نبضة شمسية",
            "منشور ارتدادي",
            "رمح اختراق",
            "قوس كهرومغناطيسي",
            "مدفع جاذبية",
            "سرب فوتوني",
            "شعاع أيوني",
            "مدفع شظايا",
            "قذيفة نجمية",
            "رمح الشق"
    };

    public static final String[] BADGES = {
            "I", "N", "L", "⚡", "B", "P", "S", "V", "Ø", "Ψ"
    };

    public static final int[] COLORS = {
            0xFFFF3B5C,
            0xFF2BFF6B,
            0xFFFF0055,
            0xFF33D6FF,
            0xFF00FFB3,
            0xFFFFAE00,
            0xFF66F7FF,
            0xFFFFE135,
            0xFFEA4CFF,
            0xFFE8EEF5
    };

    // Base fire interval (seconds), heat per volley, damage multiplier, bullet speed (px/s in 720x1280 space)
    public static final float[] FIRE_INTERVAL = {
            0.145f, 0.125f, 0.175f, 0.155f, 0.21f,
            0.16f,  0.115f, 0.095f, 0.22f,  0.165f
    };
    public static final float[] HEAT_PER_SHOT = {
            1.75f, 1.85f, 2.55f, 2.60f, 3.05f,
            2.15f, 1.95f, 1.50f, 3.15f, 2.10f
    };
    public static final float[] DMG_MULT = {
            1.00f, 1.05f, 1.25f, 1.35f, 1.65f,
            1.15f, 1.08f, 0.90f, 1.85f, 1.40f
    };
    public static final float[] SPEED = {
            1150f, 1380f, 1650f, 1500f, 1500f,
            1060f, 1450f, 1420f, 920f,  1180f
    };
    public static final int[] UNLOCK_COST = {
            0, 350, 650, 1100, 1600, 2200, 2900, 3700, 4800, 6200
    };

    public static boolean isPiercing(int wepIdx) {
        return wepIdx == 2 || wepIdx == 4;
    }

    public static boolean isSplash(int wepIdx) {
        return wepIdx == 8;
    }

    public static boolean isChainLightning(int wepIdx) {
        return wepIdx == 3; // The electromagnetic arc chains between nearby targets.
    }

    public static boolean isBeam(int wepIdx) {
        return wepIdx == 2 || wepIdx == 6;
    }

    public static int getBulletCount(int wepIdx, int wepLvl, int planeBonusShots) {
        int base;
        if (wepIdx == 7) { // Wide rapid spread.
            base = 2 + (wepLvl + 1) / 2;
        } else if (wepIdx == 5) { // Expanding light swarm.
            base = 2 + wepLvl / 2;
        } else if (wepIdx == 8) { // Fewer, heavier energy shells.
            base = 1 + (wepLvl >= 4 ? 1 : 0) + (wepLvl >= 7 ? 1 : 0) + (wepLvl >= 10 ? 1 : 0);
        } else if (wepIdx == 3) { // Chained electromagnetic arcs.
            base = 1 + (wepLvl >= 3 ? 1 : 0) + (wepLvl >= 6 ? 1 : 0) + (wepLvl >= 9 ? 1 : 0);
        } else {
            base = 1 + wepLvl / 3;
        }
        return Math.max(1, Math.min(9, base + Math.max(0, planeBonusShots - 1)));
    }

    public static float getDamage(int wepIdx, int wepLvl, int planePwr) {
        float lvlScale = 1f + (wepLvl - 1) * 0.16f;
        return planePwr * DMG_MULT[wepIdx] * lvlScale;
    }

    public static float getFireInterval(int wepIdx, int wepLvl, int planeIdx) {
        float speedUp = 1f - (planeIdx * 0.025f) - (wepLvl - 1) * 0.02f;
        return Math.max(0.068f, FIRE_INTERVAL[wepIdx] * Math.max(0.62f, speedUp));
    }

    public static float getHeatGain(int wepIdx, int wepLvl, int planeUpg) {
        // Upgraded planes cool slightly better
        float factor = Math.max(0.58f, 1f - (planeUpg - 1) * 0.035f);
        return HEAT_PER_SHOT[wepIdx] * factor;
    }
}
