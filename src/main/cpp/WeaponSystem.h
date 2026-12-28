#ifndef WEAPON_SYSTEM_H
#define WEAPON_SYSTEM_H

#include <vector>
#include <string>
#include "EntityManager.h"

// Weapon definitions
struct WeaponDef {
    std::string name;
    std::string badge;
    int color;
    float fireInterval;    // base fire interval (seconds)
    float heatPerShot;     // heat per volley
    float damageMult;      // damage multiplier
    float speed;           // bullet speed (px/s)
    int unlockCost;        // cost to unlock
    int maxLevel;          // max upgrade level
    int baseBulletCount;   // base bullets per shot
    bool isPiercing;       // pierces enemies
    bool isSplash;         // explodes in area
    bool isChainLightning; // arcs to nearby chickens
    bool isBeam;           // visual glow beam
};

// Math utilities
inline float mathMax(float a, float b) { return a > b ? a : b; }
inline float mathMin(float a, float b) { return a < b ? a : b; }
inline float mathAbs(float v) { return v < 0 ? -v : v; }
inline float mathRandom() { return (float)rand() / RAND_MAX; }

// Weapon definitions (matching Java WeaponSystem)
const std::vector<WeaponDef> WEAPONS = {
    {"الأيون", "I", 0xFFFF3B5C, 0.145f, 1.75f, 1.00f, 1150f, 0, 12, 1, true, false, false, false},
    {"النيوترون", "N", 0xFF2BFF6B, 0.125f, 1.85f, 1.05f, 1380f, 350, 12, 1, false, false, false, false},
    {"الليزر", "L", 0xFFFF0055, 0.175f, 2.55f, 1.25f, 1650f, 650, 12, 1, true, false, false, true},
    {"قلاية البرق", "⚡", 0xFF33D6FF, 0.155f, 2.60f, 1.35f, 1500f, 1100, 12, 1, false, true, true, false},
    {"البورون", "B", 0xFF00FFB3, 0.21f, 3.05f, 1.65f, 1500f, 1600, 12, 1, false, false, true, false},
    {"الفوتونات", "P", 0xFFFFAE00, 0.16f, 2.15f, 1.15f, 1060f, 2200, 12, 2, false, false, false, false},
    {"البوزيترون", "S", 0xFF66F7FF, 0.115f, 1.95f, 1.08f, 1450f, 2900, 12, 1, false, false, false, false},
    {"فولكان", "V", 0xFFFFE135, 0.095f, 1.50f, 0.90f, 1420f, 3700, 12, 2, false, false, false, false},
    {"البلازما", "Ø", 0xFFEA4CFF, 0.22f, 3.15f, 1.85f, 920f, 4800, 12, 1, false, true, false, false},
    {"شوكة الأواني", "Ψ", 0xFFFFD700, 0.165f, 2.10f, 1.40f, 1180f, 6200, 100, 1, false, false, false, false}
};

// Weapon system class
class WeaponSystem {
public:
    // Get weapon definition by index (with bounds checking)
    static const WeaponDef& getWeaponDef(int wepIdx);

    // Get weapon name
    static std::string getWeaponName(int wepIdx);

    // Get weapon badge
    static std::string getWeaponBadge(int wepIdx);

    // Get weapon color
    static int getWeaponColor(int wepIdx);

    // Get fire interval for given weapon and level
    // Java: speedUp = 1f - (planeIdx * 0.025f) - (wepLvl - 1) * 0.02f
    // Java: return Math.max(0.068f, FIRE_INTERVAL[wepIdx] * Math.max(0.62f, speedUp));
    static float getFireInterval(int wepIdx, int wepLvl, int planeIdx);

    // Get damage for given weapon and level
    // Java: return planePwr * DMG_MULT[wepIdx] * lvlScale;
    // where lvlScale = 1f + (wepLvl - 1) * 0.16f
    static float getDamage(int wepIdx, int wepLvl, int planePwr);

    // Get heat gain for given weapon and level
    // Java: factor = max(0.58f, 1f - (planeUpg - 1) * 0.035f);
    // return HEAT_PER_SHOT[wepIdx] * factor;
    static float getHeatGain(int wepIdx, int wepLvl, int planeUpg);

    // Get bullet count for given weapon and level
    static int getBulletCount(int wepIdx, int wepLvl, int planeBonusShots);

    // Check if weapon is piercing
    static bool isPiercing(int wepIdx);

    // Check if weapon is splash
    static bool isSplash(int wepIdx);

    // Check if weapon is chain lightning
    static bool isChainLightning(int wepIdx);

    // Check if weapon is beam
    static bool isBeam(int wepIdx);

    // Get weapon speed
    static float getWeaponSpeed(int wepIdx);

    // Get weapon unlock cost
    static int getWeaponUnlockCost(int wepIdx);

    // Get max weapon level
    static int getMaxWeaponLevel(int wepIdx);

    // Add a bullet from weapon firing (called from C++ game loop when player fires)
    // Java parameters: wep (weapon index), wepLvl (weapon level), px, py (player position)
    // planeBonusPower used for damage calculation
    static void addWeaponBullet(int wep, int wepLvl, float px, float py, float planeBonusPower);
};

// Forward declaration for the global instance
extern WeaponSystem weaponSystem;

// Single global instance - accessible from C++ game loop
#define WEAPON_SYSTEM weaponSystem

#endif // WEAPON_SYSTEM_H