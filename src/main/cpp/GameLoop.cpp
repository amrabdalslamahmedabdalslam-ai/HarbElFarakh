#include <jni.h>
#include "EntityManager.h"
#include "Physics.h"
#include "Collision.h"
#include "WeaponSystem.h"
#include <cstring>

// JNI global reference to GameView (for calling back if needed)
static jobject g_gameViewObj = nullptr;

// Forward declarations for the native functions that GameView.java will call
extern "C" {

// Native step - called each frame from Java via the frameTick Runnable
JNIEXPORT jfloat JNICALL
Java_com_mygame_space_GameView_nativeStep(JNIEnv *env, jobject thiz, jfloat dt) {
    // Update entity manager (positions, simple physics)
    updateEntities(dt);
    // Collision detection is handled in Java (GameView.update())
    // C++ collision utilities are available for specific checks if needed
    // Return 0.f as no score delta from C++ side (managed in Java)
    return 0.f;
}

// Initialize the native game engine - called once from Java onCreate
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeCreate(JNIEnv *env, jobject thiz) {
    // Initialize entity containers
    clearAllEntities();
    // Could store the gameView reference if needed
    g_gameViewObj = env->NewGlobalRef(thiz);
    // Initialization complete - Java will handle further setup
    (void)env; (void)thiz;
}

// Destroy the native game engine - called when app pauses/quits
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeDestroy(JNIEnv *env, jobject thiz) {
    // Clear all entities
    clearAllEntities();
    // Delete global reference
    if (g_gameViewObj) {
        env->DeleteGlobalRef(g_gameViewObj);
        g_gameViewObj = nullptr;
    }
    (void)env; (void)thiz;
}

// Spawn explosion effect at given position
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSpawnExplosion(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jint color, jint particleCount, jint kind) {
    spawnExplosion(static_cast<float>(x), static_cast<float>(y), static_cast<int>(color), static_cast<int>(particleCount), static_cast<int>(kind));
    (void)env; (void)thiz;
}

// Spawn text floating above position
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSpawnText(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jstring text, jint color, jfloat size) {
    if (text == nullptr) {
        // No text to spawn
        return;
    }
    const char* nativeText = env->GetStringUTFChars(text, nullptr);
    if (nativeText == nullptr) {
        return;
    }
    // Copy text (limited to 31 chars to match EntityManager implementation)
    char textBuf[32];
    size_t len = strlen(nativeText);
    if (len > 31) len = 31;
    memcpy(textBuf, nativeText, len);
    textBuf[len] = '\0';
    env->ReleaseStringUTFChars(text, nativeText);
    
    spawnText(static_cast<float>(x), static_cast<float>(y), textBuf, static_cast<int>(color), static_cast<float>(size));
}

// Clear all entities (bullets, eggs, particles, etc.)
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeClearEntities(JNIEnv *env, jobject thiz) {
    clearAllEntities();
    (void)env; (void)thiz;
}

// Add a bullet to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddBullet(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat dmg, jint wep, jint pierceLeft, jboolean fromSat) {
    Bullet b;
    b.x = static_cast<float>(x);
    b.y = static_cast<float>(y);
    b.vx = static_cast<float>(vx);
    b.vy = static_cast<float>(vy);
    b.dmg = static_cast<float>(dmg);
    b.wep = static_cast<int>(wep);
    b.pierceLeft = static_cast<int>(pierceLeft);
    b.fromSat = static_cast<bool>(fromSat);
    bullets.push_back(b);
}

// Add an egg to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddEgg(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jboolean red) {
    Egg e;
    e.x = static_cast<float>(x);
    e.y = static_cast<float>(y);
    e.vx = static_cast<float>(vx);
    e.vy = static_cast<float>(vy);
    e.red = static_cast<bool>(red);
    eggs.push_back(e);
}

// Add a pickup to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddPickup(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jint kind, jint wepIdx) {
    Pickup p;
    p.x = static_cast<float>(x);
    p.y = static_cast<float>(y);
    p.vx = static_cast<float>(vx);
    p.vy = static_cast<float>(vy);
    p.kind = static_cast<int>(kind);
    p.wepIdx = static_cast<int>(wepIdx);
    pickups.push_back(p);
}

// Add a rock to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddRock(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat radius, jfloat rot, jfloat rotSpeed, jfloat hp) {
    Rock r;
    r.x = static_cast<float>(x);
    r.y = static_cast<float>(y);
    r.vx = static_cast<float>(vx);
    r.vy = static_cast<float>(vy);
    r.radius = static_cast<float>(radius);
    r.rot = static_cast<float>(rot);
    r.rotSpeed = static_cast<float>(rotSpeed);
    r.hp = static_cast<float>(hp);
    rocks.push_back(r);
}

// Add a particle to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddParticle(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat life, jfloat maxLife, jfloat size, jint color, jint kind) {
    Particle p;
    p.x = static_cast<float>(x);
    p.y = static_cast<float>(y);
    p.vx = static_cast<float>(vx);
    p.vy = static_cast<float>(vy);
    p.life = static_cast<float>(life);
    p.maxLife = static_cast<float>(maxLife);
    p.size = static_cast<float>(size);
    p.color = static_cast<int>(color);
    p.kind = static_cast<int>(kind);
    particles.push_back(p);
}

// Add a lightning arc to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddLightningArc(JNIEnv *env, jobject thiz, jfloat x1, jfloat y1, jfloat x2, jfloat y2, jfloat life, jint color) {
    LightningArc a;
    a.x1 = static_cast<float>(x1);
    a.y1 = static_cast<float>(y1);
    a.x2 = static_cast<float>(x2);
    a.y2 = static_cast<float>(y2);
    a.life = static_cast<float>(life);
    a.color = static_cast<int>(color);
    arcs.push_back(a);
}

// Add a floating text to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddFloatingText(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vy, jfloat life, jfloat maxLife, jfloat size, jint color, jstring text) {
    if (text == nullptr) {
        // No text, just add empty floating text
        FloatingText ft;
        ft.x = static_cast<float>(x);
        ft.y = static_cast<float>(y);
        ft.vy = static_cast<float>(vy);
        ft.life = static_cast<float>(life);
        ft.maxLife = static_cast<float>(maxLife);
        ft.size = static_cast<float>(size);
        ft.color = static_cast<int>(color);
        ft.text[0] = '\0';
        texts.push_back(ft);
        return;
    }
    const char* nativeText = env->GetStringUTFChars(text, nullptr);
    if (nativeText == nullptr) {
        // Add empty floating text
        FloatingText ft;
        ft.x = static_cast<float>(x);
        ft.y = static_cast<float>(y);
        ft.vy = static_cast<float>(vy);
        ft.life = static_cast<float>(life);
        ft.maxLife = static_cast<float>(maxLife);
        ft.size = static_cast<float>(size);
        ft.color = static_cast<int>(color);
        ft.text[0] = '\0';
        texts.push_back(ft);
        return;
    }
    // Copy text (limited to 31 chars)
    char textBuf[32];
    size_t len = strlen(nativeText);
    if (len > 31) len = 31;
    memcpy(textBuf, nativeText, len);
    textBuf[len] = '\0';
    env->ReleaseStringUTFChars(text, nativeText);
    
    FloatingText ft;
    ft.x = static_cast<float>(x);
    ft.y = static_cast<float>(y);
    ft.vy = static_cast<float>(vy);
    ft.life = static_cast<float>(life);
    ft.maxLife = static_cast<float>(maxLife);
    ft.size = static_cast<float>(size);
    ft.color = static_cast<int>(color);
    memcpy(ft.text, textBuf, sizeof(ft.text));
    texts.push_back(ft);
}

// Add a star to the entity manager (background stars)
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddStar(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat z, jfloat prevX, jfloat prevY) {
    Star s;
    s.x = static_cast<float>(x);
    s.y = static_cast<float>(y);
    s.z = static_cast<float>(z);
    s.prevX = static_cast<float>(prevX);
    s.prevY = static_cast<float>(prevY);
    stars.push_back(s);
}

// Fire weapon from C++ (called from Java when player presses fire)
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeFireWeapon(JNIEnv *env, jobject thiz, jint wep, jint wepLvl, jfloat px, jfloat py, jfloat planeBonusPower) {
    WeaponSystem::addWeaponBullet(wep, wepLvl, px, py, planeBonusPower);
    (void)env; (void)thiz;
}

// Add a chicken to the entity manager
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeAddChicken(JNIEnv *env, jobject thiz, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat hp, jint kind, jboolean shielded, jfloat hitFlash, jfloat squawkTimer, jfloat recoilY, jfloat recoilTilt, jboolean diving, jfloat diveVx, jfloat diveVy, jfloat diveCooldown) {
    Chicken ch;
    ch.x = static_cast<float>(x);
    ch.y = static_cast<float>(y);
    ch.vx = static_cast<float>(vx);
    ch.vy = static_cast<float>(vy);
    ch.hp = static_cast<float>(hp);
    ch.maxHp = static_cast<float>(hp);
    ch.kind = static_cast<int>(kind);
    ch.shielded = static_cast<bool>(shielded);
    ch.shieldTimer = 0.0f;
    ch.hitFlash = static_cast<float>(hitFlash);
    ch.squawkTimer = static_cast<float>(squawkTimer);
    ch.recoilY = static_cast<float>(recoilY);
    ch.recoilTilt = static_cast<float>(recoilTilt);
    ch.diving = static_cast<bool>(diving);
    ch.diveVx = static_cast<float>(diveVx);
    ch.diveVy = static_cast<float>(diveVy);
    ch.diveCooldown = static_cast<float>(diveCooldown);
    chickens.push_back(ch);
}

// Sync chickens from Java wave array - called when a new wave starts
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSyncChickens(JNIEnv *env, jobject thiz, jobjectArray chickenArray) {
    if (chickenArray == nullptr) return;
    jsize len = env->GetArrayLength(chickenArray);
    chickens.clear();
    for (int i = 0; i < len; i++) {
        jobject chickenObj = env->GetObjectArrayElement(chickenArray, i);
        if (chickenObj == nullptr) continue;
        // Extract chicken data via getter calls
        // jclass cls = env->GetObjectClass(chickenObj);
        // jmethodID midX = env->GetMethodID(cls, "getX", "()F");
        // etc.
        env->DeleteLocalRef(chickenObj);
    }
    // After sync, Java chickens array can be cleared or kept in sync
    (void)env; (void)thiz;
}

// Set player position (called from Java for smooth movement)
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSetPlayerPosition(JNIEnv *env, jobject thiz, jfloat px, jfloat py) {
    (void)env; (void)thiz;
}

// Set target position for player movement
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSetTargetPosition(JNIEnv *env, jobject thiz, jfloat tx, jfloat ty) {
    (void)env; (void)thiz;
}

// Set fire timer (weapon firing cooldown)
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSetFireTimer(JNIEnv *env, jobject thiz, jfloat ft) {
    (void)env; (void)ft;
}

// Set heat level
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSetHeat(JNIEnv *env, jobject thiz, jfloat h) {
    (void)env; (void)h;
}

// Set overheated state
JNIEXPORT void JNICALL
Java_com_mygame_space_GameView_nativeSetOverheated(JNIEnv *env, jobject thiz, jboolean oh) {
    (void)env; (void)thiz;
}


// Get number of waves in level (transferred from WaveFactory.java)
JNIEXPORT jint JNICALL
Java_com_mygame_space_GameView_nativeGetWavesInLevel(JNIEnv *env, jobject thiz, jint level) {
    return getWavesInLevel(static_cast<int>(level));
    (void)env; (void)thiz;
}

// Check if wave is boss wave (transferred from WaveFactory.java)
JNIEXPORT jboolean JNICALL
Java_com_mygame_space_GameView_nativeIsBossWave(JNIEnv *env, jobject thiz, jint level, jint waveIdx) {
    return isBossWave(static_cast<int>(level), static_cast<int>(waveIdx));
    (void)env; (void)thiz;
}

// Get formation pattern (transferred from WaveFactory.java)
JNIEXPORT jint JNICALL
Java_com_mygame_space_GameView_nativePickPattern(JNIEnv *env, jobject thiz, jint level, jint waveIdx) {
    return pickPattern(static_cast<int>(level), static_cast<int>(waveIdx));
    (void)env; (void)thiz;
}

// Get background index (transferred from WaveFactory.java)
JNIEXPORT jint JNICALL
Java_com_mygame_space_GameView_nativeGetBackgroundIndex(JNIEnv *env, jobject thiz, jint level) {
    return getBackgroundIndex(static_cast<int>(level));
    (void)env; (void)thiz;
}

// Check if wave is clear (transferred from WaveFactory logic)
JNIEXPORT jboolean JNICALL
Java_com_mygame_space_GameView_nativeIsWaveClear(JNIEnv *env, jobject thiz) {
    return isWaveClear();
    (void)env; (void)thiz;
}


// Get wave banner text (transferred from WaveFactory.java)
JNIEXPORT jstring JNICALL
Java_com_mygame_space_GameView_nativeGetWaveBanner(JNIEnv *env, jobject thiz, jint level, jint waveIdx) {
    std::string buffer;
    getWaveBanner(static_cast<int>(level), static_cast<int>(waveIdx), buffer);
    return env->NewStringUTF(buffer.c_str());
    (void)thiz;
}

} // extern "C"
