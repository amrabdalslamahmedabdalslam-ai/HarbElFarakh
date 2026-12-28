#ifndef ENTITY_MANAGER_H
#define ENTITY_MANAGER_H

#include <vector>
#include <string>

constexpr float VW = 720.0f;
constexpr float VH = 1280.0f;

struct Bullet {
    float x, y, vx, vy, dmg, rot;
    int wep, pierceLeft;
    bool fromSat;
};

struct Egg {
    float x, y, vx, vy;
    bool red;
};

struct Pickup {
    float x, y, vx, vy, rot;
    int kind;
    int wepIdx;
};

struct Rock {
    float x, y, vx, vy, radius, rot, rotSpeed, hp;
};

struct Particle {
    float x, y, vx, vy, life, maxLife, size, rot, rotSpd;
    int color, kind;
};

struct LightningArc {
    float x1, y1, x2, y2, life;
    int color;
};

struct FloatingText {
    float x, y, vy, life, maxLife, size;
    int color;
    char text[32];
};

struct Star {
    float x, y, z, prevX, prevY;
};

struct Chicken {
    float x, y;           // current render position
    float vx, vy;         // velocity
    float hp, maxHp;
    int kind;             // 0=white,1=red,2=blue shield,3=green diver,4=armored,5=gold
    bool shielded;
    float shieldTimer;
    float hitFlash;
    float squawkTimer;
    float recoilY;
    float recoilTilt;
    bool diving;
    float diveVx, diveVy;
    float diveCooldown;
};

// Global-ish containers accessed from Java via JNI
extern std::vector<Bullet>      bullets;
extern std::vector<Egg>         eggs;
extern std::vector<Pickup>      pickups;
extern std::vector<Rock>        rocks;
extern std::vector<Particle>    particles;
extern std::vector<LightningArc> arcs;
extern std::vector<FloatingText> texts;
extern std::vector<Star>        stars;
extern std::vector<Chicken>     chickens;

// Core update functions
void updateEntities(float dt);
void clearAllEntities();
void spawnExplosion(float x, float y, int color, int particleCount, int kind);
void spawnRing(float cx, float cy, int color, float radius, float duration);
void spawnText(float x, float y, const char* text, int color, float size);

// Check collisions between entities.
// Currently supports bullet-chicken and player-chicken checks.
// Java should pass relevant entity coordinates when calling.
// Returns true if any collision was detected.
bool checkCollisions(
    float bulletX, float bulletY, float bulletRadius,
    float chickenX, float chickenY, float chickenRadius);

// Additional collision checks can be added as needed.

// -------------------------------------------------------
// Wave System Functions (Transferred from WaveFactory.java)
// -------------------------------------------------------

// Get number of waves in a level
// Java: public static int getWavesInLevel(int level)
// Returns: 2 if level%5==0, 3 if level>=25, else 2
int getWavesInLevel(int level);

// Check if wave is a boss wave
// Java: public static boolean isBossWave(int level, int waveIdx)
// Returns: true if level%5==0 && waveIdx==getWavesInLevel(level)-1
bool isBossWave(int level, int waveIdx);

// Get wave banner text
// Java: public static String getWaveBanner(int level, int waveIdx)
// Returns: "تحذير! زعيم المرحلة" for boss, "الموجة الأخيرة!" for last wave, or "الموجة X/Y"
void getWaveBanner(int level, int waveIdx, std::string& buffer);

// Get formation pattern ID
// Java: public static int pickPattern(int level, int waveIdx)
// Returns: 0-7 for different formation patterns
int pickPattern(int level, int waveIdx);

// Get background index for level
// Java: public static int getBackgroundIndex(int level)
// Returns: 0-4 for the 5 galaxy backgrounds
int getBackgroundIndex(int level);

// Chicken creation (transferred from makeChicken)
// Creates a Chicken with given parameters
// Parameters: x, y (position), vx, vy (velocity), hp, kind, shielded, hitFlash, squawkTimer, recoilY, recoilTilt, diving, diveVx, diveVy, diveCooldown
void addChicken(float x, float y, float vx, float vy, float hp, int kind, bool shielded, float hitFlash, float squawkTimer, float recoilY, float recoilTilt, bool diving, float diveVx, float diveVy, float diveCooldown);

// Wave progression check
// Returns true if the current wave is clear (all chickens + boss defeated)
// Simplified Java logic: chickens.isEmpty() && boss==null
bool isWaveClear();

#endif // ENTITY_MANAGER_H