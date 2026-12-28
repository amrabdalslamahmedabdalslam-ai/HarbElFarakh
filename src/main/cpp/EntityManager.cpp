#include "EntityManager.h"
#include "Collision.h"
#include "WeaponSystem.h"

#include <cmath>
#include <algorithm>
#include <cstdlib>
#include <cstring>
#include <string>

// Define the global containers that Java JNI will reference.
std::vector<Bullet>      bullets;
std::vector<Egg>         eggs;
std::vector<Pickup>      pickups;
std::vector<Rock>        rocks;
std::vector<Particle>    particles;
std::vector<LightningArc> arcs;
std::vector<FloatingText> texts;
std::vector<Star>        stars;
std::vector<Chicken>     chickens;

// Game state for native engine
float gameSpeedMultiplier = 1.f;
float timeAccumulator = 0.f;

// -------------------------------------------------------
// Core Entity Updates (called each frame from nativeStep)
// -------------------------------------------------------

void updateEntities(float dt) {
    // Update time accumulator
    timeAccumulator += dt;

    // --- Bullets ---
    for (auto it = bullets.begin(); it != bullets.end(); ) {
        it->x += it->vx * dt;
        it->y += it->vy * dt;

        // Photon gentle flutter (weapon 5)
        if (it->wep == 5) {
            it->x += (float)std::sin(timeAccumulator * 22.f + it->y * 0.03f) * 90.f * dt;
        }

        // Spinning forks (weapon 9)
        if (it->wep == 9) {
            it->rot += 540.f * dt;
        }

        // Check if bullet is off-screen
        if (it->y < -80.f || it->x < -60.f || it->x > VW + 60.f) {
            it = bullets.erase(it);
            continue;
        }

        // Decrement pierce count
        if (it->pierceLeft > 0) {
            it->pierceLeft--;
        }

        ++it;
    }

    // --- Eggs ---
    for (auto it = eggs.begin(); it != eggs.end(); ) {
        it->x += it->vx * dt;
        it->y += it->vy * dt;
        // Gravity
        it->vy += 300.f * dt;
        if (it->y > VH + 50.f) {
            it = eggs.erase(it);
        } else {
            ++it;
        }
    }

    // --- Pickups ---
    for (auto& p : pickups) {
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.rot += 120.f * dt; // Rotation animation
    }

    // --- Rocks ---
    for (auto& r : rocks) {
        r.x += r.vx * dt;
        r.y += r.vy * dt;
        r.rot += r.rotSpeed * dt;
    }

    // --- Particles ---
    for (auto it = particles.begin(); it != particles.end(); ) {
        it->x += it->vx * dt;
        it->y += it->vy * dt;
        it->life -= dt;
        it->rot += it->rotSpd * dt;
        if (it->life <= 0.f) {
            it = particles.erase(it);
        } else {
            ++it;
        }
    }

    // --- Lightning arcs ---
    for (auto it = arcs.begin(); it != arcs.end(); ) {
        it->life -= dt;
        if (it->life <= 0.f) {
            it = arcs.erase(it);
        } else {
            ++it;
        }
    }

    // --- Floating texts ---
    for (auto it = texts.begin(); it != texts.end(); ) {
        it->y += it->vy * dt;
        it->life -= dt;
        if (it->life <= 0.f) {
            it = texts.erase(it);
        } else {
            ++it;
        }
    }

    // --- Stars (background) ---
    float starSpeed = 290.f;
    for (auto& s : stars) {
        s.prevX = VW * 0.5f + (s.x / s.z) * 420.f;
        s.prevY = VH * 0.5f + (s.y / s.z) * 420.f;
        s.z -= starSpeed * dt;
        if (s.z <= 12.f) {
            s.z = 1000.f;
            s.x = (float)(std::rand() % 1600 - 800);
            s.y = (float)(std::rand() % 2400 - 1200);
        }
    }

    // --- Chickens ---
    for (auto& ch : chickens) {
        // Update position based on velocity
        ch.x += ch.vx * dt;
        ch.y += ch.vy * dt;

        // Simple AI: dive if diving
        if (ch.diving) {
            ch.y += ch.diveVy * dt;
            ch.x += ch.diveVx * dt;
            ch.diveCooldown -= dt;
            if (ch.diveCooldown <= 0.f) {
                ch.diving = false;
            }
        }

        // Update hit flash
        if (ch.hitFlash > 0.f) {
            ch.hitFlash = std::max(0.f, ch.hitFlash - dt);
        }

        // Update squawk timer
        if (ch.squawkTimer > 0.f) {
            ch.squawkTimer = std::max(0.f, ch.squawkTimer - dt);
        }

        // Keep chickens on screen bounds (basic)
        ch.x = std::max(0.f, std::min(VW, ch.x));
        ch.y = std::max(0.f, std::min(VH, ch.y));
    }
}

// -------------------------------------------------------
// Spawn Functions
// -------------------------------------------------------

void spawnRing(float cx, float cy, int color, float radius, float duration) {
    // Ring is a particle effect - add as particle
    Particle p;
    p.x = cx;
    p.y = cy;
    p.vx = 0.f;
    p.vy = 0.f;
    p.life = duration;
    p.maxLife = duration;
    p.size = radius;
    p.color = color;
    p.kind = 2; // ring
    particles.push_back(p);
}

void spawnExplosion(float x, float y, int color, int particleCount, int kind) {
    // Create explosion particles
    for (int i = 0; i < particleCount; i++) {
        float angle = (float)i / particleCount * 6.28318530718f;
        float speed = 80.f + (float)(std::rand() % 120);
        Particle p;
        p.x = x;
        p.y = y;
        p.vx = (float)std::cos(angle) * speed;
        p.vy = (float)std::sin(angle) * speed;
        p.life = 0.4f + (float)(std::rand() % 400) / 1000.f;
        p.maxLife = p.life;
        p.size = 2.f + (float)(std::rand() % 6);
        p.color = color;
        p.kind = 0; // spark
        particles.push_back(p);
    }
}

void spawnText(float x, float y, const char* text, int color, float size) {
    if (!text) return;
    FloatingText ft;
    ft.x = x;
    ft.y = y;
    ft.vy = 20.f;
    ft.life = 1.2f;
    ft.maxLife = 1.2f;
    ft.size = size;
    ft.color = color;
    // Copy text safely (limited length)
    size_t n = std::min(strlen(text), (size_t)31);
    memcpy(ft.text, text, n);
    ft.text[n] = '\0';
    texts.push_back(ft);
}

void clearAllEntities() {
    bullets.clear();
    eggs.clear();
    pickups.clear();
    rocks.clear();
    particles.clear();
    arcs.clear();
    texts.clear();
    stars.clear();
    chickens.clear();
}

// -------------------------------------------------------
// Wave System Functions (Transferred from WaveFactory.java)
// -------------------------------------------------------

// Get number of waves in a level
// Java: public static int getWavesInLevel(int level)
// Returns: 2 if level%5==0, 3 if level>=25, else 2
int getWavesInLevel(int level) {
    if (level % 5 == 0) return 2; // 1 warm-up wave + epic Boss!
    if (level >= 25) return 3;
    return 2;
}

// Check if wave is a boss wave
// Java: public static boolean isBossWave(int level, int waveIdx)
// Returns: true if level%5==0 && waveIdx==getWavesInLevel(level)-1
bool isBossWave(int level, int waveIdx) {
    return (level % 5 == 0) && (waveIdx == getWavesInLevel(level) - 1);
}

// Get wave banner text
// Java: public static String getWaveBanner(int level, int waveIdx)
// Returns: "تحذير! زعيم المرحلة" for boss, "الموجة الأخيرة!" for last wave, or "الموجة X/Y"
void getWaveBanner(int level, int waveIdx, std::string& buffer) {
    if (isBossWave(level, waveIdx)) {
        buffer = "تحذير! زعيم المرحلة";
        return;
    }
    int total = getWavesInLevel(level);
    if (waveIdx == total - 1 && total >= 2) {
        buffer = "الموجة الأخيرة!";
        return;
    }
    buffer = "الموجة " + std::to_string(waveIdx + 1) + " / " + std::to_string(total);
}

// Get formation pattern ID
// Java: public static int pickPattern(int level, int waveIdx)
// Returns: 0-7 for different formation patterns
int pickPattern(int level, int waveIdx) {
    if (level == 1 && waveIdx == 0) return 0;
    if (level == 1 && waveIdx == 1) return 1;
    return (level * 3 + waveIdx * 5) % 8;
}

// Get background index for level
// Java: public static int getBackgroundIndex(int level)
// Returns: 0-4 for the 5 galaxy backgrounds
int getBackgroundIndex(int level) {
    return ((level - 1) / 20) % 5;
}

// Chicken creation (transferred from makeChicken)
void addChicken(float x, float y, float vx, float vy, float hp, int kind, bool shielded, float hitFlash, float squawkTimer, float recoilY, float recoilTilt, bool diving, float diveVx, float diveVy, float diveCooldown) {
    Chicken ch;
    ch.x = x;
    ch.y = y;
    ch.vx = vx;
    ch.vy = vy;
    ch.hp = hp;
    ch.kind = kind;
    ch.shielded = shielded;
    ch.shieldTimer = 0.0f;
    ch.hitFlash = hitFlash;
    ch.squawkTimer = squawkTimer;
    ch.recoilY = recoilY;
    ch.recoilTilt = recoilTilt;
    ch.diving = diving;
    ch.diveVx = diveVx;
    ch.diveVy = diveVy;
    ch.diveCooldown = diveCooldown;
    chickens.push_back(ch);
}

// Wave progression check
// Returns true if the current wave is clear (all chickens + boss defeated)
bool isWaveClear() {
    return chickens.empty();
}