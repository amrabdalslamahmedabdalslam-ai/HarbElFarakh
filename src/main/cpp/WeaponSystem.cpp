#include "WeaponSystem.h"
#include "EntityManager.h"

#include <cmath>
#include <algorithm>

// Global instance
WeaponSystem weaponSystem;

// Weapon definitions - match Java WeaponSystem exactly
const std::vector<WeaponDef> WeaponSystem::WEAPONS = {
    {"الأيون", "I", static_cast<int>(0xFFFF3B5Cu), 0.145f, 1.75f, 1.00f, 1150.0f, 0, 12, 1, true, false, false, false},
    {"النيوترون", "N", static_cast<int>(0xFF2BFF6Bu), 0.125f, 1.85f, 1.05f, 1380.0f, 350, 12, 1, false, false, false, false},
    {"الليزر", "L", static_cast<int>(0xFFFF0055u), 0.175f, 2.55f, 1.25f, 1650.0f, 650, 12, 1, true, false, false, true},
    {"قلاية البرق", "⚡", static_cast<int>(0xFF33D6FFu), 0.155f, 2.60f, 1.35f, 1500.0f, 1100, 12, 1, false, true, true, false},
    {"البورون", "B", static_cast<int>(0xFF00FFB3u), 0.21f, 3.05f, 1.65f, 1500.0f, 1600, 12, 1, false, false, true, false},
    {"الفوتونات", "P", static_cast<int>(0xFFFFAE00u), 0.16f, 2.15f, 1.15f, 1060.0f, 2200, 12, 2, false, false, false, false},
    {"البوزيترون", "S", static_cast<int>(0xFF66F7FFu), 0.115f, 1.95f, 1.08f, 1450.0f, 2900, 12, 1, false, false, false, false},
    {"فولكان", "V", static_cast<int>(0xFFFFE135u), 0.095f, 1.50f, 0.90f, 1420.0f, 3700, 12, 2, false, false, false, false},
    {"البلازما", "Ø", static_cast<int>(0xFFEA4CFFu), 0.22f, 3.15f, 1.85f, 920.0f, 4800, 12, 1, false, true, false, false},
    {"شوكة الأواني", "Ψ", static_cast<int>(0xFFFFD700u), 0.165f, 2.10f, 1.40f, 1180.0f, 6200, 100, 1, false, false, false, false}
};

// Get weapon definition by index (with bounds checking)
const WeaponDef& WeaponSystem::getWeaponDef(int wepIdx) {
    if (wepIdx < 0 || wepIdx >= (int)WEAPONS.size()) {
        static WeaponDef def = {"", "", 0, 0, 0, 0, 0, 0, 0, 0, false, false, false, false};
        return def;
    }
    return WEAPONS[wepIdx];
}

// Get weapon name
std::string WeaponSystem::getWeaponName(int wepIdx) {
    return getWeaponDef(wepIdx).name;
}

// Get weapon badge
std::string WeaponSystem::getWeaponBadge(int wepIdx) {
    return getWeaponDef(wepIdx).badge;
}

// Get weapon color
int WeaponSystem::getWeaponColor(int wepIdx) {
    return getWeaponDef(wepIdx).color;
}

// Get fire interval for given weapon and level
// Java: speedUp = 1f - (planeIdx * 0.025f) - (wepLvl - 1) * 0.02f
// Java: return Math.max(0.068f, FIRE_INTERVAL[wepIdx] * Math.max(0.62f, speedUp));
float WeaponSystem::getFireInterval(int wepIdx, int wepLvl, int planeIdx) {
    const WeaponDef& w = getWeaponDef(wepIdx);
    float speedUp = 1.f - (planeIdx * 0.025f) - (wepLvl - 1) * 0.02f;
    return mathMax(0.068f, w.fireInterval * mathMax(0.62f, speedUp));
}

// Get damage for given weapon and level
// Java: return planePwr * DMG_MULT[wepIdx] * lvlScale;
// where lvlScale = 1f + (wepLvl - 1) * 0.16f
float WeaponSystem::getDamage(int wepIdx, int wepLvl, int planePwr) {
    const WeaponDef& w = getWeaponDef(wepIdx);
    float lvlScale = 1.f + (wepLvl - 1) * 0.16f;
    return (float)planePwr * w.damageMult * lvlScale;
}

// Get heat gain for given weapon and level
// Java: factor = max(0.58f, 1f - (planeUpg - 1) * 0.035f);
// return HEAT_PER_SHOT[wepIdx] * factor;
float WeaponSystem::getHeatGain(int wepIdx, int wepLvl, int planeUpg) {
    const WeaponDef& w = getWeaponDef(wepIdx);
    float factor = mathMax(0.58f, 1.f - (planeUpg - 1) * 0.035f);
    return w.heatPerShot * factor;
}

// Get bullet count for given weapon and level
// Java logic adapted
int WeaponSystem::getBulletCount(int wepIdx, int wepLvl, int planeBonusShots) {
    const WeaponDef& w = getWeaponDef(wepIdx);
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
    return mathMax(1, mathMin(9, base + mathMax(0, planeBonusShots - 1)));
}

// Check if weapon is piercing
bool WeaponSystem::isPiercing(int wepIdx) {
    return getWeaponDef(wepIdx).isPiercing;
}

// Check if weapon is splash
bool WeaponSystem::isSplash(int wepIdx) {
    return getWeaponDef(wepIdx).isSplash;
}

// Check if weapon is chain lightning
bool WeaponSystem::isChainLightning(int wepIdx) {
    return getWeaponDef(wepIdx).isChainLightning;
}

// Check if weapon is beam
bool WeaponSystem::isBeam(int wepIdx) {
    return getWeaponDef(wepIdx).isBeam;
}

// Get weapon speed
float WeaponSystem::getWeaponSpeed(int wepIdx) {
    return getWeaponDef(wepIdx).speed;
}

// Get weapon unlock cost
int WeaponSystem::getWeaponUnlockCost(int wepIdx) {
    return getWeaponDef(wepIdx).unlockCost;
}

// Get max weapon level
int WeaponSystem::getMaxWeaponLevel(int wepIdx) {
    return getWeaponDef(wepIdx).maxLevel;
}

// Add a bullet from weapon firing
// Called from C++ game loop when player fires
void WeaponSystem::addWeaponBullet(int wep, int wepLvl, float px, float py, float planeBonusPower) {
    const WeaponDef& w = getWeaponDef(wep);
    int count = getBulletCount(wep, wepLvl, 1); // planeBonusShots=1 assumption
    float dmg = getDamage(wep, wepLvl, (int)planeBonusPower);
    float speed = w.speed;
    bool pierce = isPiercing(wep);

    // Calculate spread
    for (int i = 0; i < count; i++) {
        float spread = i - (count - 1) * 0.5f;
        float spreadPx = (wep == 7) ? 14.0f : (wep == 8 ? 22.0f : 18.0f);
        Bullet b;
        b.x = px + spread * spreadPx;
        b.y = py - 56.0f + mathAbs(spread) * 6.0f; // Math.abs for float
        if (wep == 0 || wep == 7) {
            b.vx = spread * (wep == 7 ? 110.0f : 65.0f);
        } else if (wep == 5) {
            b.vx = spread * 95.0f;
        } else if (wep == 6) {
            b.vx = spread * 35.0f;
        } else {
            b.vx = spread * 28.0f;
        }
        b.vy = -speed;
        b.dmg = dmg;
        b.wep = wep;
        b.pierceLeft = pierce ? 2 : 0;
        if (wep == 9) {
            b.rot = (float)(rand() % 360); // Random rotation
        } else {
            b.rot = 0.0f;
        }
        b.fromSat = false;
        bullets.push_back(b);
    }
}