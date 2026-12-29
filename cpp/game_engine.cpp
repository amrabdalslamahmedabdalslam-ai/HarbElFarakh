#include <jni.h>
#include <GLES2/gl2.h>
#include <vector>
#include <cmath>
#include <algorithm>
#include <cstdlib>

struct Entity { float x, y, w, h, vx, vy, hp; int kind; bool active; };
struct Star { float x, y, speed, size; };

static float g_playerX = 360.0f, g_playerY = 1080.0f;
static float g_fireTimer = 0.0f, g_spawnTimer = 0.0f;
static int g_score = 0;
static std::vector<Entity> g_bullets, g_enemies;
static std::vector<Star> g_stars;
static GLuint g_program = 0;
static GLint g_posAttr = -1, g_colorUni = -1, g_resUni = -1;

static const char* VS = "attribute vec2 aAos; uniform vec2 uRes; void main(){ vec2 c=(aPos/uRes)*2.0-1.0; gl_Position=vec4(c.x,-c.y,0.0,1.0); }";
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
}extern "C" {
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
JNIEXPORT jfloat JNICALL Java_com_mygame_space_GameView_nativeStep(JNIEnv* e, jobject t, jfloat dt) { return dt; }
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeCreate(JNIEnv* e, jobject t) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeDestroy(JNIEnv* e, jobject t) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeClearEntities(JNIEnv* e, jobject t) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeSpawnExplosion(JNIEnv* e, jobject t, jfloat x, jfloat y, jint c, jint p, jint k) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeSpawnText(JNIEnv* e, jobject t, jfloat x, jfloat y, jstring tx, jint c, jfloat s) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddBullet(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat d, jint w, jint p, jboolean f) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddEgg(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jboolean r) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddPickup(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jint k, jint w) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddRock(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat r, jfloat rot, jfloat rs, jfloat hp) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddParticle(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat l, jfloat ml, jfloat s, jint c, jint k) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddLightningArc(JNIEnv* e, jobject t, jfloat x1, jfloat y1, jfloat x2, jfloat y2, jfloat l, jint c) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddFloatingText(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vy, jfloat l, jfloat ml, jfloat s, jint c, jstring tx) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddStar(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat z, jfloat px, jfloat py) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeAddChicken(JNIEnv* e, jobject t, jfloat x, jfloat y, jfloat vx, jfloat vy, jfloat hp, jint k, jboolean s, jfloat hf, jfloat st, jfloat ry, jfloat rt, jboolean d, jfloat dvx, jfloat dvy, jfloat dc) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeFireWeapon(JNIEnv* e, jobject t, jint w, jint wl, jfloat px, jfloat py, jfloat pbp) {}
JNIEXPORT void JNICALL Java_com_mygame_space_GameView_nativeSyncChickens(JNIEnv* e, jobject t, jobjectArray arr) {}
}
