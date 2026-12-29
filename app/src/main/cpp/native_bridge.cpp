// ============================================================
//  native_bridge.cpp — طبقة JNI وخيط الرسم الأصلي
//  ------------------------------------------------------------
//  مسؤوليات هذا الملف (وهي حدوده الصارمة):
//  1) استقبال دورة حياة السطح من Java (SurfaceView) وتحويلها
//     إلى خيط رسم C++ يملك: Game Loop (Fixed-Step 120Hz)
//     + تحديث المحرك + رسم OpenGL ES — على نفس الخيط.
//  2) استقبال اللمس والأوامر من Java وتمريرها للمحرك عبر
//     قوائم آمنة الخيوط (تُستهلك داخل update على خيط المحرك).
//  3) إعادة أحداث خفيفة إلى Java (صوت وحالة) عبر المستمع المسجل.
//  لا توجد أي استدعاءات JNI لكل إطار، ولا أي نسخ من حالة اللعب
//  في Java — المحرك هو المالك الوحيد للحقيقة (Single Source).
// ============================================================
#include <jni.h>

#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h> // ANativeWindow_fromSurface

#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <thread>
#include <vector>

#include "engine/game_engine.h"
#include "engine/renderer.h"

#define LOG_TAG "HarbJNI"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {

JavaVM* gVm = nullptr;
jobject gListener = nullptr;      // GlobalRef للمستمع في Java
jmethodID gOnSoundEvent = nullptr;
jmethodID gOnGameState = nullptr;
std::mutex gListenerMutex; // يحمي تبديل المستمع مقابل استدعاءات خيط الرسم

std::mutex gLifecycleMutex;
std::unique_ptr<harb::GameEngine> gEngine;
std::thread gRenderThread;
std::atomic<bool> gStop{false};
std::atomic<int> gSurfW{0};
std::atomic<int> gSurfH{0};

void clearPendingException(JNIEnv* env, const char* where) {
    if (env && env->ExceptionCheck()) {
        LOGE("Java exception at %s (cleared)", where);
        env->ExceptionDescribe();
        env->ExceptionClear();
    }
}

void forwardEvents(JNIEnv* env, const std::vector<harb::Event>& events) {
    std::lock_guard<std::mutex> lock(gListenerMutex);
    if (!env || !gListener || !gOnSoundEvent) return;
    for (const auto& e : events) {
        env->CallVoidMethod(gListener, gOnSoundEvent, jint(e.type));
        clearPendingException(env, "onSoundEvent");
    }
}

void forwardState(JNIEnv* env, int stateCode) {
    std::lock_guard<std::mutex> lock(gListenerMutex);
    if (!env || !gListener || !gOnGameState) return;
    env->CallVoidMethod(gListener, gOnGameState, jint(stateCode));
    clearPendingException(env, "onGameStateChanged");
}

// خيط الرسم: يملك EGL وGL والمحرك طوال عمره. لا ينادي واجهة Java
// إلا بأحداث خفيفة عبر المستمع المسجل.
void renderThreadMain(harb::GameEngine* engine, ANativeWindow* window) {
    harb::Renderer renderer;
    if (!renderer.init(window)) {
        LOGE("renderer init failed — thread exits");
        return;
    }

    JNIEnv* env = nullptr;
    bool attached = false;
    if (gVm) {
        if (gVm->AttachCurrentThread(&env, nullptr) == JNI_OK && env) {
            attached = true;
        } else {
            LOGE("AttachCurrentThread failed — events disabled");
            env = nullptr;
        }
    }

    int lastState = engine->stateCode();
    forwardState(env, lastState); // مزامنة أولى للواجهة

    int appliedW = 0, appliedH = 0;
    auto lastFrame = std::chrono::steady_clock::now();
    double accumulator = 0.0;
    constexpr double kStep = 1.0 / 120.0; // محاكاة ثابتة 120Hz

    while (!gStop.load(std::memory_order_relaxed)) {
        const auto now = std::chrono::steady_clock::now();
        double frameDt = std::chrono::duration<double>(now - lastFrame).count();
        lastFrame = now;
        if (frameDt > 0.1) frameDt = 0.1; // حماية من قفزات الساعة/الاستئناف
        accumulator += frameDt;

        int steps = 0;
        while (accumulator >= kStep && steps < 6) {
            engine->update(float(kStep));
            accumulator -= kStep;
            ++steps;
        }
        if (steps == 6) accumulator = 0.0; // رمي الزائد: لا حلزون موت

        forwardEvents(env, engine->drainEvents());

        const int stateCode = engine->stateCode();
        if (stateCode != lastState) {
            lastState = stateCode;
            forwardState(env, stateCode);
        }

        const int w = gSurfW.load(), h = gSurfH.load();
        if (w != appliedW || h != appliedH) {
            appliedW = w; appliedH = h;
            renderer.setSurfaceSize(w, h);
        }

        if (!renderer.draw(*engine)) break; // فقدان السطح: اخرج بهدوء
    }

    renderer.destroy();
    if (attached && gVm) gVm->DetachCurrentThread();
    LOGI("render thread exits");
}

} // namespace

extern "C" {

// ------------------------- المستمع -------------------------
JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeSetListener(
        JNIEnv* env, jclass /*clazz*/, jobject listener) {
    env->GetJavaVM(&gVm);
    std::lock_guard<std::mutex> lock(gListenerMutex);
    if (gListener) {
        env->DeleteGlobalRef(gListener);
        gListener = nullptr;
        gOnSoundEvent = nullptr;
        gOnGameState = nullptr;
    }
    if (!listener) return;

    gListener = env->NewGlobalRef(listener);
    if (!gListener) {
        LOGE("NewGlobalRef failed");
        return;
    }
    jclass cls = env->GetObjectClass(listener);
    if (!cls) {
        env->DeleteGlobalRef(gListener);
        gListener = nullptr;
        clearPendingException(env, "GetObjectClass");
        return;
    }
    gOnSoundEvent = env->GetMethodID(cls, "onSoundEvent", "(I)V");
    gOnGameState = env->GetMethodID(cls, "onGameStateChanged", "(I)V");
    env->DeleteLocalRef(cls);
    clearPendingException(env, "GetMethodID");
    if (!gOnSoundEvent || !gOnGameState) {
        LOGE("listener methods missing (onSoundEvent/onGameStateChanged)");
        env->DeleteGlobalRef(gListener);
        gListener = nullptr;
        gOnSoundEvent = nullptr;
        gOnGameState = nullptr;
    }
}

// ------------------------- التهيئة -------------------------
JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeInit(JNIEnv* env, jclass /*clazz*/) {
    env->GetJavaVM(&gVm);
    std::lock_guard<std::mutex> lock(gLifecycleMutex);
    if (!gEngine) {
        gEngine = std::make_unique<harb::GameEngine>();
        gEngine->init();
        const auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
        gEngine->seedRandom(uint32_t(ms & 0xffffffffu) ^ 0x9e3779b9u);
        LOGI("engine created (time-seeded)");
    }
}

// ------------------------- دورة حياة السطح -------------------------
JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeSurfaceCreated(
        JNIEnv* env, jclass /*clazz*/, jobject surface) {
    env->GetJavaVM(&gVm);
    std::lock_guard<std::mutex> lock(gLifecycleMutex);
    if (gRenderThread.joinable()) {
        LOGI("surfaceCreated ignored — render thread already running");
        return;
    }
    if (!surface) {
        LOGE("surfaceCreated with null surface ignored");
        return;
    }
    if (!gEngine) {
        gEngine = std::make_unique<harb::GameEngine>();
        gEngine->init();
        const auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
        gEngine->seedRandom(uint32_t(ms & 0xffffffffu) ^ 0x9e3779b9u);
    }
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window) {
        LOGE("ANativeWindow_fromSurface failed");
        return;
    }
    gStop.store(false);
    harb::GameEngine* engine = gEngine.get();
    gRenderThread = std::thread([engine, window]() {
        renderThreadMain(engine, window);
    });
    LOGI("render thread started");
}

JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeSurfaceChanged(
        JNIEnv* /*env*/, jclass /*clazz*/, jint width, jint height) {
    gSurfW.store(width);
    gSurfH.store(height);
    if (gEngine) gEngine->resizeSurface(width, height);
}

JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeSurfaceDestroyed(
        JNIEnv* /*env*/, jclass /*clazz*/) {
    std::lock_guard<std::mutex> lock(gLifecycleMutex);
    gStop.store(true);
    if (gRenderThread.joinable()) {
        gRenderThread.join(); // لا تحرير لأي مورد قبل انتهاء الخيط
    }
    LOGI("surface destroyed — render thread joined");
}

// ------------------------- الإدخال والأوامر -------------------------
JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeTouch(
        JNIEnv* /*env*/, jclass /*clazz*/, jint action, jfloat x, jfloat y) {
    if (!gEngine) return;
    // MotionEvent: DOWN=0, UP=1, MOVE=2, CANCEL=3 (نتجاهل اللمسات الثانوية)
    if (action != 0 && action != 1 && action != 2 && action != 3) return;
    const bool down = (action == 0 || action == 2);
    gEngine->enqueueTouchPx(x, y, down);
}

JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeCommand(
        JNIEnv* /*env*/, jclass /*clazz*/, jint command) {
    if (!gEngine) return;
    if (command < 0 || command > 6) {
        LOGE("invalid command ignored: %d", int(command));
        return;
    }
    gEngine->enqueueCommand(static_cast<harb::Command>(command));
}

// ------------------------- قراءات لحظية -------------------------
JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetScore(JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->score()) : 0;
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetWave(JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->wave()) : 0;
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetState(JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->stateCode()) : 0;
}

// ------------------------- المهمات -------------------------
JNIEXPORT void JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeSetMission(
        JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    if (!gEngine) return;
    if (index < 0 || index >= harb::GameEngine::kMissionCount) {
        LOGE("invalid mission index ignored: %d", int(index));
        return;
    }
    gEngine->setMission(int(index));
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetMissionCount(
        JNIEnv* /*env*/, jclass /*clazz*/) {
    return harb::GameEngine::kMissionCount;
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetMission(
        JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->missionIndex()) : 0;
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetGalaxy(
        JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->galaxy()) : 1;
}

JNIEXPORT jint JNICALL
Java_com_harbelfarakh_game_NativeBridge_nativeGetLives(
        JNIEnv* /*env*/, jclass /*clazz*/) {
    return gEngine ? jint(gEngine->lives()) : 0;
}

} // extern "C"
