#include <jni.h>
#include <GLES2/gl2.h>
#include <android/log.h>
#include <vector>
#include <cmath>
#include <algorithm>
#include <cstdlib>

#define LOGI(...) android_log_print(ANDROID_LOG_INFO, "HarbEngineCPP", VA_ARGS__)

struct Entity {
    float x, y, w, h;
    float vx, vy;
    float hp;
    int kind;
    bool active;
};

struct Star {
    float x, y, speed, size;
};

// حالة المحرك في C++
static float g_screenW = 720.0f;
static float g_screenH = 1280.0f;
static float g_playerX = 360.0f;
static float g_playerY = 1080.0f;
static float g_fireTimer = 0.0f;
static float g_spawnTimer = 0.0f;
static int g_score = 0;
static int g_lives = 3;

static std::vector<Entity> g_bullets;
static std::vector<Entity> g_enemies;
static std::vector<Entity> g_particles;
static std::vector<Star> g_stars;

static GLuint g_program = 0;
static GLint g_posAttr = -1;
static GLint g_colorUni = -1;
static GLint g_resUni = -1;

static const char* VERTEX_SHADER =
    "attribute vec2 aPos;\n"
    "uniform vec2 uRes;\n"
    "void main() {\n"
    "   vec2 zeroToOne = aPos / uRes;\n"
    "   vec2 clip = zeroToOne * 2.0 - 1.0;\n"
    "   gl_Position = vec4(clip.x, -clip.y, 0.0, 1.0);\n"
    "}\n";

static const char* FRAGMENT_SHADER =
    "precision mediump float;\n"
    "uniform vec4 uColor;\n"
    "void main() {\n"
    "   gl_FragColor = uColor;\n"
    "}\n";

static GLuint compileShader(GLenum type, const char* src) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    return shader;
}

static void drawQuad(float cx, float cy, float w, float h, float r, float g, float b, float a) {
    float hw = w * 0.5f, hh = h * 0.5f;
    float verts[] = {
        cx - hw, cy - hh,
        cx + hw, cy - hh,
        cx - hw, cy + hh,
        cx + hw, cy + hh
    };
    glUniform4f(g_colorUni, r, g, b, a);
    glVertexAttribPointer(g_posAttr, 2, GL_FLOAT, GL_FALSE, 0, verts);
    glEnableVertexAttribArray(g_posAttr);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
}

static void spawnExplosion(float x, float y, int count) {
    for (int i = 0; i < count; ++i) {
        float ang = (rand() % 360) * 3.14159f / 180.0f;
        float spd = 120.0f + (rand() % 220);
        g_particles.push_back({x, y, 8.0f, 8.0f, std::cos(ang) * spd, std::sin(ang) * spd, 0.4f, 0, true});
    }
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_mygame_space_NativeBridge_onSurfaceCreated(JNIEnv* env, jclass clazz) {
    GLuint vs = compileShader(GL_VERTEX_SHADER, VERTEX_SHADER);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
    g_program = glCreateProgram();
    glAttachShader(g_program, vs);
    glAttachShader(g_program, fs);
    glLinkProgram(g_program);
    glUseProgram(g_program);

    g_posAttr = glGetAttribLocation(g_program, "aPos");
    g_colorUni = glGetUniformLocation(g_program, "uColor");
    g_resUni = glGetUniformLocation(g_program, "uRes");

    g_stars.clear();
    for (int i = 0; i < 90; ++i) {
        g_stars.push_back({(float)(rand() % 720), (float)(rand() % 1280), 90.0f + (rand() % 240), 2.0f + (rand() % 3)});
    }
    LOGI("OpenGL ES C++ Renderer Initialized");
}

JNIEXPORT void JNICALL
Java_com_mygame_space_NativeBridge_onSurfaceChanged(JNIEnv* env, jclass clazz, jint width, jint height) {
    glViewport(0, 0, width, height);
    g_screenW = 720.0f;
    g_screenH = 1280.0f;
    g_playerX = g_screenW * 0.5f;
    g_playerY = g_screenH - 180.0f;
}

JNIEXPORT void JNICALL
Java_com_mygame_space_NativeBridge_onTouchMove(JNIEnv* env, jclass clazz, jfloat normX) {
    g_playerX = std::max(50.0f, std::min(g_screenW - 50.0f, normX * g_screenW));
}

JNIEXPORT jint JNICALL
Java_com_mygame_space_NativeBridge_stepAndRender(JNIEnv* env, jclass clazz, jfloat dt) {
    if (dt > 0.05f) dt = 0.05f;

    // 1. تحديث النجوم
    for (auto& s : g_stars) {
        s.y += s.speed * dt;
        if (s.y > g_screenH) { s.y = 0.0f; s.x = (float)(rand() % 720); }
    }

// 2. إطلاق النار التلقائي من C++
    g_fireTimer -= dt;
    if (g_fireTimer <= 0.0f) {
        g_fireTimer = 0.16f;
        g_bullets.push_back({g_playerX - 16.0f, g_playerY - 45.0f, 8.0f, 26.0f, 0.0f, -1150.0f, 1.0f, 0, true});
        g_bullets.push_back({g_playerX + 16.0f, g_playerY - 45.0f, 8.0f, 26.0f, 0.0f, -1150.0f, 1.0f, 0, true});
    }

    // 3. توليد موجات الفراخ
    g_spawnTimer -= dt;
    if (g_spawnTimer <= 0.0f && g_enemies.size() < 24) {
        g_spawnTimer = 0.65f;
        float ex = 70.0f + (rand() % 580);
        float vx = ((rand() % 2 == 0) ? 1.0f : -1.0f) * (80.0f + (rand() % 90));
        g_enemies.push_back({ex, -40.0f, 54.0f, 48.0f, vx, 140.0f, 2.0f, rand() % 3, true});
    }

    // 4. تحريك الطلقات وفحص التصادم (Collision Detection)
    for (auto& b : g_bullets) {
        if (!b.active) continue;
        b.y += b.vy * dt;
        if (b.y < -40.0f) { b.active = false; continue; }

        for (auto& e : g_enemies) {
            if (!e.active) continue;
            if (stdcat << 'EOF' > cpp/game_engine.cpp
#include <jni.h>
#include <GLES2/gl2.h>
#include <android/log.h>
#include <vector>
#include <cmath>
#include <algorithm>
#include <cstdlib>

struct Entity { float x, y, w, h, vx, vy, hp; int kind; bool active; };
struct Star { float x, y, speed, size; };

static float g_screenW = 720.0f, g_screenH = 1280.0f;
static float g_playerX = 360.0f, g_playerY = 1080.0f;
static float g_fireTimer = 0.0f, g_spawnTimer = 0.0f;
static int g_score = 0, g_lives = 3;
static std::vector<Entity> g_bullets, g_enemies, g_particles;
static std::vector<Star> g_stars;
static GLuint g_program = 0;
static GLint g_posAttr = -1, g_colorUni = -1, g_resUni = -1;

static const char* VS = "attribute vec2 aPos; uniform vec2 uRes; void main(){ vec2 c=(aPos/uRes)*2.0-1.0; gl_Position=vec4(c.x,-c.y,0.0,1.0); }";
static const char* FS = "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

static GLuint compileShader(GLenum t, const char* s) {
    GLuint sh = glCreateShader(t); glShaderSource(sh, 1, &s, nullptr); glCompileShader(sh); return sh;
}

static void drawQuad(float cx, float cy, float w, float h, float r, float g, float b, float a) {
    float hw = w * 0.5f, hh = h * 0.5f;
    float v[] = { cx-hw, cy-hh, cx+hw, cy-hh, cx-hw, cy+hh, cx+hw, cy+hh };
    glUniform4f(g_colorUni, r, g, b, a);
    glVertexAttribPointer(g_posAttr, 2, GL_FLOAT, GL_FALSE, 0, v);
    glEnableVertexAttribArray(g_posAttr);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
}
extern "C" {
JNIEXPORT void JNICALL Java_com_mygame_space_NativeBridge_onSurfaceCreated(JNIEnv* e, jclass c) {
    g_program = glCreateProgram();
    glAttachShader(g_program, compileShader(GL_VERTEX_SHADER, VS));
    glAttachShader(g_program, compileShader(GL_FRAGMENT_SHADER, FS));
    glLinkProgram(g_program); glUseProgram(g_program);
    g_posAttr = glGetAttribLocation(g_program, "aPos");
    g_colorUni = glGetUniformLocation(g_program, "uColor");
    g_resUni = glGetUniformLocation(g_program, "uRes");
    g_stars.clear();
    for (int i = 0; i < 90; ++i) g_stars.push_back({(float)(rand()%720), (float)(rand()%1280), 90.0f+(rand()%240), 2.5f});
}
JNIEXPORT void JNICALL Java_com_mygame_space_NativeBridge_onSurfaceChanged(JNIEnv* e, jclass c, jint w, jint h) { glViewport(0, 0, w, h); }
JNIEXPORT void JNICALL Java_com_mygame_space_NativeBridge_onTouchMove(JNIEnv* e, jclass c, jfloat nx) { g_playerX = std::max(50.0f, std::min(670.0f, nx * 720.0f)); }
JNIEXPORT jint JNICALL Java_com_mygame_space_NativeBridge_stepAndRender(JNIEnv* e, jclass c, jfloat dt) {
    if (dt > 0.05f) dt = 0.05f;
    for (auto& s : g_stars) { s.y += s.speed * dt; if (s.y > 1280.0f) { s.y = 0.0f; s.x = (float)(rand()%720); } }
    if ((g_fireTimer -= dt) <= 0.0f) {
        g_fireTimer = 0.16f;
        g_bullets.push_back({g_playerX-16, g_playerY-45, 8, 26, 0, -1150, 1, 0, true});
        g_bullets.push_back({g_playerX+16, g_playerY-45, 8, 26, 0, -1150, 1, 0, true});
    }
    if ((g_spawnTimer -= dt) <= 0.0f && g_enemies.size() < 24) {
        g_spawnTimer = 0.65f;
        g_enemies.push_back({70.0f+(rand()%580), -40, 54, 48, (rand()%2?1:-1)*120.0f, 140, 2, rand()%3, true});
    }
    for (auto& b : g_bullets) {
        if (!b.active) continue;
        b.y += b.vy * dt; if (b.y < -40) { b.active = false; continue; }
        for (auto& en : g_enemies) {
            if (en.active && std::abs(b.x-en.x)<31 && std::abs(b.y-en.y)<37) {
                b.active = false; if ((en.hp -= 1) <= 0) { en.active = false; g_score += 100; } break;
            }
        }
    }
    for (auto& en : g_enemies) {
        if (!en.active) continue;
        en.x += en.vx * dt; en.y += en.vy * dt;
        if (en.x < 45 || en.x > 675) en.vx = -en.vx;
        if (en.y > 1330) en.active = false;
    }
    g_bullets.erase(std::remove_if(g_bullets.begin(), g_bullets.end(), [](const Entity& x){return !x.active;}), g_bullets.end());
    g_enemies.erase(std::remove_if(g_enemies.begin(), g_enemies.end(), [](const Entity& x){return !x.active;}), g_enemies.end());
    glClearColor(0.02f, 0.03f, 0.10f, 1.0f); glClear(GL_COLOR_BUFFER_BIT);
    glUseProgram(g_program); glUniform2f(g_resUni, 720.0f, 1280.0f);
    for (const auto& s : g_stars) drawQuad(s.x, s.y, s.size, s.size, 0.8f, 0.9f, 1.0f, 0.85f);
    for (const auto& b : g_bullets) drawQuad(b.x, b.y, b.w, b.h, 0.0f, 0.95f, 1.0f, 1.0f);
    for (const auto& en : g_enemies) drawQuad(en.x, en.y, en.w, en.h, 1.0f, en.kind==1?0.25f:0.85f, 0.25f, 1.0f);
    drawQuad(g_playerX, g_playerY, 34, 76, 0.1f, 0.75f, 1.0f, 1.0f);
    drawQuad(g_playerX, g_playerY+12, 84, 24, 0.95f, 0.25f, 0.35f, 1.0f);
    return g_score;
}
}
