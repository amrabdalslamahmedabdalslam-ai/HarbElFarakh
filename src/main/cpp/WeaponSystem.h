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

// Weapon system class
class WeaponSystem {
public:
    static const std::vector<WeaponDef> WEAPONS;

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