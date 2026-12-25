package com.mygame.space;

/**
 * Defines all 10 authentic Chicken Invaders 4 style weapons with unique visuals,
 * heat generation, fire rates, damage scaling (Lv.1..12), and special traits.
 */
public class WeaponSystem {
    public static final int COUNT = 10;

    public static final String[] NAMES = {
            "الأيون",
            "النيوترون",
            "الليزر",
            "قلاية البرق",
            "البورون",
            "الفوتونات",
            "البوزيترون",
            "فولكان",
            "البلازما",
            "شوكة الأواني"
    };

    public static final String[] BADGES = {
            "I", "N", "L", "⚡", "B", "P", "S", "V", "Ø", "Ψ"
    };

    public static final int[] COLORS = {
            0xFFFF3B5C, // Ion
            0xFF2BFF6B, // Neutron
            0xFFFF0055, // Laser
            0xFF33D6FF, // Lightning Fryer
            0xFF00FFB3, // Boron
            0xFFFFAE00, // Photon Swarm
            0xFF66F7FF, // Positron
            0xFFFFE135, // Vulcan Chaingun
            0xFFEA4CFF, // Plasma Rifle
            0xFFE8EEF5  // Utensil Poker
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
        return wepIdx == 2 || wepIdx == 4; // Laser & Boron pierce enemies
    }

    public static boolean isSplash(int wepIdx) {
        return wepIdx == 8; // Plasma explodes in area
    }

    public static boolean isChainLightning(int wepIdx) {
        return wepIdx == 3; // Lightning Fryer arcs to nearby chickens
    }

    public static boolean isBeam(int wepIdx) {
        return wepIdx == 2 || wepIdx == 6; // Visual glow beam accent
    }

    public static int getBulletCount(int wepIdx, int wepLvl, int planeBonusShots) {
        int base;
        if (wepIdx == 7) { // Vulcan wide rapid spray
            base = 2 + (wepLvl + 1) / 2;
        } else if (wepIdx == 5) { // Photon swarm
            base = 2 + wepLvl / 2;
        } else if (wepIdx == 8) { // Plasma fewer heavier orbs
            base = 1 + (wepLvl >= 4 ? 1 : 0) + (wepLvl >= 7 ? 1 : 0) + (wepLvl >= 10 ? 1 : 0);
        } else if (wepIdx == 3) { // Lightning arcs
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
