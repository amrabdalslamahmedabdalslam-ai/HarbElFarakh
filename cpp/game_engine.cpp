#include <jni.h>
#include <android/log.h>
#include <cmath>
#include <vector>

#define LOG_TAG "HarbEngineCPP"
#define LOGI(...) android_log_print(ANDROID_LOG_INFO, LOG_TAG, VA_ARGS__)

struct Entity {
    float x, y;
    float vx, vy;
    float radius;
    bool active;
};

static float playerX = 360.0f;
static float playerY = 1100.0f;
static std::vector<Entity> bullets;
static std::vector<Entity> enemies;

extern "C" {

// تهيئة المحرك عند بدء اللعبة
JNIEXPORT void JNICALL
Java_com_geoamr_harbelfarakh_NativeEngine_initEngine(JNIEnv* env, jclass clazz, jint width, jint height) {
    playerX = width / 2.0f;
    playerY = height - 180.0f;
    bullets.clear();
    enemies.clear();
    LOGI("C++ Engine Initialized: %dx%d", width, height);
}

// استقبال حركة اللمس من Java
JNIEXPORT void JNICALL
Java_com_geoamr_harbelfarakh_NativeEngine_onTouchMove(JNIEnv* env, jclass clazz, jfloat x, jfloat y) {
    playerX = x;
}

// تحديث الفيزياء وحلقة اللعبة (يُستدعى 60 مرة في الثانية)
JNIEXPORT void JNICALL
Java_com_geoamr_harbelfarakh_NativeEngine_updateFrame(JNIEnv* env, jclass clazz, jfloat deltaTime) {
    // 1. تحريك الطلقات
    for (auto& b : bullets) {
        if (!b.active) continue;
        b.y += b.vy * deltaTime;
        if (b.y < -50.0f) b.active = false;
    }

    // 2. تحريك الأعداء وفحص التصادم (Collision Detection)
    for (auto& e : enemies) {
        if (!e.active) continue;
        e.y += e.vy * deltaTime;

        for (auto& b : bullets) {
            if (!b.active) continue;
            float dx = e.x - b.x;
            float dy = e.y - b.y;
            float distSq = dx * dx + dy * dy;
            float minDist = e.radius + b.radius;
            if (distSq <= minDist * minDist) {
                b.active = false;
                e.active = false;
                break;
            }
        }
    }
}

// إرجاع إحداثيات اللاعب الحالية إلى Java
JNIEXPORT jfloat JNICALL
Java_com_geoamr_harbelfarakh_NativeEngine_getPlayerX(JNIEnv* env, jclass clazz) {
    return playerX;
}

}
