// ============================================================
//  renderer.cpp — تنفيذ OpenGL ES: EGL + أطلس واحد + دفعة رسم واحدة
// ============================================================
#ifdef __ANDROID__

#include "renderer.h"

#include <android/log.h>
#include <cctype>
#include <cmath>
#include <utility>

#define LOG_TAG "HarbRender"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace harb {
namespace {

const char* kVertexShader =
    "attribute vec2 aPos;\n"
    "attribute vec2 aUV;\n"
    "attribute vec4 aColor;\n"
    "varying vec2 vUV;\n"
    "varying vec4 vColor;\n"
    "void main() {\n"
    "  vUV = aUV;\n"
    "  vColor = aColor;\n"
    "  gl_Position = vec4(aPos, 0.0, 1.0);\n"
    "}\n";

const char* kFragmentShader =
    "precision mediump float;\n"
    "varying vec2 vUV;\n"
    "varying vec4 vColor;\n"
    "uniform sampler2D uTex;\n"
    "void main() {\n"
    "  vec4 tex = texture2D(uTex, vUV);\n"
    "  gl_FragColor = tex * vColor;\n"
    "  if (gl_FragColor.a < 0.01) discard;\n"
    "}\n";

constexpr std::array<float, 4> kWhite{1.f, 1.f, 1.f, 1.f};
constexpr std::array<float, 4> kGold{1.f, 0.85f, 0.25f, 1.f};
constexpr std::array<float, 4> kOrange{1.f, 0.62f, 0.25f, 1.f};

std::string padScore(int score) {
    std::string s = std::to_string(score);
    if (s.size() < 7) s.insert(0, 7 - s.size(), '0');
    return s;
}

char upperChar(char c) {
    return char(std::toupper(static_cast<unsigned char>(c)));
}

} // namespace

Renderer::Renderer() = default;

Renderer::~Renderer() { destroy(); }

void Renderer::setSurfaceSize(int wPx, int hPx) {
    surfW_.store(wPx);
    surfH_.store(hPx);
}

// ------------------------- EGL -------------------------
bool Renderer::initEGL(ANativeWindow* window) {
    display_ = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display_ == EGL_NO_DISPLAY) {
        LOGE("eglGetDisplay failed: %d", eglGetError());
        return false;
    }
    if (eglInitialize(display_, nullptr, nullptr) != EGL_TRUE) {
        LOGE("eglInitialize failed: %d", eglGetError());
        return false;
    }

    const EGLint configAttribs[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 0,
        EGL_STENCIL_SIZE, 0,
        EGL_NONE
    };
    EGLConfig config = nullptr;
    EGLint numConfigs = 0;
    if (!eglChooseConfig(display_, configAttribs, &config, 1, &numConfigs) ||
        numConfigs < 1) {
        LOGE("eglChooseConfig failed: %d", eglGetError());
        return false;
    }

    const EGLint contextAttribs[] = {
        EGL_CONTEXT_CLIENT_VERSION, 2,
        EGL_NONE
    };
    context_ = eglCreateContext(display_, config, EGL_NO_CONTEXT, contextAttribs);
    if (context_ == EGL_NO_CONTEXT) {
        LOGE("eglCreateContext failed: %d", eglGetError());
        return false;
    }

    surface_ = eglCreateWindowSurface(display_, config, window, nullptr);
    if (surface_ == EGL_NO_SURFACE) {
        LOGE("eglCreateWindowSurface failed: %d", eglGetError());
        return false;
    }

    if (!eglMakeCurrent(display_, surface_, surface_, context_)) {
        LOGE("eglMakeCurrent failed: %d", eglGetError());
        return false;
    }
    eglSwapInterval(display_, 1); // مزامنة مع إشارة العرض (VSync) — بلا تمزيق شاشة
    return true;
}

GLuint Renderer::loadShader(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        GLint len = 0;
        glGetShaderiv(shader, GL_INFO_LOG_LENGTH, &len);
        std::string log(size_t(len > 0 ? len : 1), ' ');
        glGetShaderInfoLog(shader, len, nullptr, log.data());
        LOGE("shader compile failed: %s", log.c_str());
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

// ------------------------- GL -------------------------
bool Renderer::initGL() {
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

    GLuint vs = loadShader(GL_VERTEX_SHADER, kVertexShader);
    GLuint fs = loadShader(GL_FRAGMENT_SHADER, kFragmentShader);
    if (!vs || !fs) return false;

    program_ = glCreateProgram();
    glAttachShader(program_, vs);
    glAttachShader(program_, fs);
    glLinkProgram(program_);
    GLint linked = 0;
    glGetProgramiv(program_, GL_LINK_STATUS, &linked);
    glDeleteShader(vs);
    glDeleteShader(fs);
    if (!linked) {
        LOGE("program link failed");
        return false;
    }

    attrPos_ = glGetAttribLocation(program_, "aPos");
    attrUV_ = glGetAttribLocation(program_, "aUV");
    attrColor_ = glGetAttribLocation(program_, "aColor");
    if (attrPos_ < 0 || attrUV_ < 0 || attrColor_ < 0) {
        LOGE("missing shader attributes");
        return false;
    }

    // رفع الأطلس كخريطة واحدة
    glGenTextures(1, &textureId_);
    glBindTexture(GL_TEXTURE_2D, textureId_);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, TextureAtlas::kW, TextureAtlas::kH, 0,
                 GL_RGBA, GL_UNSIGNED_BYTE, atlas_.pixels.data());

    glGenBuffers(1, &vbo_);
    glBindBuffer(GL_ARRAY_BUFFER, vbo_);
    return true;
}

bool Renderer::init(ANativeWindow* window) {
    if (!window) return false;
    window_ = window;
    if (!initEGL(window)) {
        destroy();
        return false;
    }
    if (!initGL()) {
        destroy();
        return false;
    }
    ready_ = true;
    LOGI("renderer ready (%dx%d atlas)", TextureAtlas::kW, TextureAtlas::kH);
    return true;
}

void Renderer::destroy() {
    ready_ = false;
    if (display_ != EGL_NO_DISPLAY) {
        eglMakeCurrent(display_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (program_) glDeleteProgram(program_);
        if (textureId_) glDeleteTextures(1, &textureId_);
        if (vbo_) glDeleteBuffers(1, &vbo_);
        if (surface_ != EGL_NO_SURFACE) eglDestroySurface(display_, surface_);
        if (context_ != EGL_NO_CONTEXT) eglDestroyContext(display_, context_);
        eglTerminate(display_);
        display_ = EGL_NO_DISPLAY;
        surface_ = EGL_NO_SURFACE;
        context_ = EGL_NO_CONTEXT;
        program_ = 0;
        textureId_ = 0;
        vbo_ = 0;
    }
    if (window_) {
        ANativeWindow_release(window_);
        window_ = nullptr;
    }
}

// ------------------------- التحويل والدفعات -------------------------
float Renderer::toClipX(float logicalX, const GameEngine& engine) const {
    const float sw = surfW_.load() > 0 ? float(surfW_.load()) : GameEngine::kWorldW;
    const float xPx = logicalX * engine.viewScale() + engine.viewOffX() +
                      (engine.surfaceW() > 0 ? 0.f : logicalX * (sw / GameEngine::kWorldW - engine.viewScale()));
    return (xPx / sw) * 2.f - 1.f + shakeX_;
}

float Renderer::toClipY(float logicalY, const GameEngine& engine) const {
    const float sh = surfH_.load() > 0 ? float(surfH_.load()) : GameEngine::kWorldH;
    const float yPx = logicalY * engine.viewScale() + engine.viewOffY() +
                      (engine.surfaceH() > 0 ? 0.f : logicalY * (sh / GameEngine::kWorldH - engine.viewScale()));
    return 1.f - (yPx / sh) * 2.f + shakeY_;
}

// تحويل المنطقي->Clip يحتاج محرك اللعبة (view transform)، لذا تُبنى
// القوائم (quads) بإحداثيات منطقية وتُحوّل داخل draw() عبر tri().
namespace {
std::array<float, 4> withAlpha(const std::array<float, 4>& c, float a) {
    return {c[0], c[1], c[2], c[3] * a};
}
} // namespace

// ------------------------- الرسم الكامل -------------------------
bool Renderer::draw(const GameEngine& engine) {
    if (!ready_) return false;

    const int sw = surfW_.load();
    const int sh = surfH_.load();
    if (sw > 0 && sh > 0) glViewport(0, 0, sw, sh);
    else glViewport(0, 0, int(GameEngine::kWorldW), int(GameEngine::kWorldH));

    const float t = engine.time();
    shakeX_ = engine.shake() > 0.f ? std::sin(t * 127.1f) * engine.shake() * 0.06f : 0.f;
    shakeY_ = engine.shake() > 0.f ? std::cos(t * 141.7f) * engine.shake() * 0.045f : 0.f;

    verts_.clear();
    if (verts_.capacity() < 8192) verts_.reserve(8192);

    auto tri = [&](float lx0, float ly0, const SpriteRect& r, int corner,
                   const std::array<float, 4>& tint) {
        // corner: 0=TL 1=TR 2=BL 3=BR — يُستخدم لبناء المثلثات
        const float u0 = float(r.x) / float(TextureAtlas::kW);
        const float u1 = float(r.x + r.w) / float(TextureAtlas::kW);
        const float vTop = 1.f - float(r.y) / float(TextureAtlas::kH);
        const float vBot = 1.f - float(r.y + r.h) / float(TextureAtlas::kH);
        float uu = u0, vv = vTop;
        if (corner == 1) { uu = u1; vv = vTop; }
        if (corner == 2) { uu = u0; vv = vBot; }
        if (corner == 3) { uu = u1; vv = vBot; }
        verts_.push_back(Vertex{toClipX(lx0, engine), toClipY(ly0, engine),
                                uu, vv, tint[0], tint[1], tint[2], tint[3]});
    };

    auto quad = [&](float cx, float cy, float w, float h, const SpriteRect& rect,
                    float rot, const std::array<float, 4>& tint) {
        const float hw = w * 0.5f, hh = h * 0.5f;
        const float c = std::cos(rot), s = std::sin(rot);
        const float local[4][2] = {{-hw, -hh}, {hw, -hh}, {-hw, hh}, {hw, hh}};
        float px[4], py[4];
        for (int i = 0; i < 4; ++i) {
            px[i] = cx + local[i][0] * c - local[i][1] * s;
            py[i] = cy + local[i][0] * s + local[i][1] * c;
        }
        // مثلثان: TL BL TR و TR BL BR
        tri(px[0], py[0], rect, 0, tint);
        tri(px[2], py[2], rect, 2, tint);
        tri(px[1], py[1], rect, 1, tint);
        tri(px[1], py[1], rect, 1, tint);
        tri(px[2], py[2], rect, 2, tint);
        tri(px[3], py[3], rect, 3, tint);
    };

    auto solidRect = [&](float cx, float cy, float w, float h,
                         const std::array<float, 4>& color) {
        const SpriteRect dot{atlas_.soft.x + atlas_.soft.w / 2 - 2,
                             atlas_.soft.y + atlas_.soft.h / 2 - 2, 4, 4};
        quad(cx, cy, w, h, dot, 0.f, color);
    };

    auto text = [&](float x, float y, const std::string& s, float size,
                    const std::array<float, 4>& color, int align) {
        const float cellH = size * 1.5f;
        const float cellW = cellH * 0.75f;
        const float advance = cellW * 0.82f;
        const float totalW = float(s.size()) * advance;
        float startX = x;
        if (align == 0) startX = x - totalW * 0.5f;
        if (align == 2) startX = x - totalW;
        float cursorX = startX;
        for (char raw : s) {
            const char ch = upperChar(raw);
            const SpriteRect gr = atlas_.glyphRect(ch);
            if (atlas_.glyphExists(ch) && ch != ' ') {
                quad(cursorX + cellW * 0.5f, y, cellW, cellH, gr, 0.f, color);
            }
            cursorX += advance;
        }
    };

    auto textShadowed = [&](float x, float y, const std::string& s, float size,
                            const std::array<float, 4>& color, int align) {
        text(x + 2.f, y + 2.f, s, size,
             std::array<float, 4>{0.f, 0.f, 0.f, color[3] * 0.55f}, align);
        text(x, y, s, size, color, align);
    };

    const float W = GameEngine::kWorldW;
    const float H = GameEngine::kWorldH;

    // الخلفية
    quad(W * 0.5f, H * 0.5f, W, H, atlas_.background, 0.f, kWhite);

    // القوى الساقطة
    for (const auto& p : engine.powerups()) {
        if (!p.alive) continue;
        const float pulse = 1.f + std::sin(t * 6.f + p.phase) * 0.1f;
        const float wob = std::sin(t * 4.f + p.phase) * 0.18f;
        quad(p.pos.x, p.pos.y, 52.f * pulse, 52.f * pulse,
             atlas_.power[size_t(p.kind)], wob, kWhite);
    }

    // البيض
    for (const auto& e : engine.eggs()) {
        if (!e.alive) continue;
        const float s = e.radius / 11.f;
        quad(e.pos.x, e.pos.y, 44.f * s, 58.f * s, atlas_.egg, e.rot, kWhite);
    }

    // الدجاج
    for (const auto& c : engine.chickens()) {
        if (!c.alive) continue;
        const bool isBoss = c.type == ChickenType::Boss;
        const int frame = int(t * 9.f + c.phase * 3.f) % 2;
        const SpriteRect& rect = isBoss ? atlas_.boss
                                        : (frame == 0 ? atlas_.chickenA : atlas_.chickenB);
        const float size = 108.f * c.scale;
        std::array<float, 4> tint = kWhite;
        if (c.hitFlash > 0.f) tint = {1.f, 0.55f, 0.55f, 1.f};
        else if (isBoss && c.maxHp > 0 && float(c.hp) < 0.3f * float(c.maxHp)) {
            const float pulse = 0.9f + 0.1f * std::sin(t * 10.f);
            tint = {1.f, pulse, pulse, 1.f};
        }
        quad(c.pos.x, c.pos.y, size, size, rect, 0.f, tint);
    }

    // رصاص اللاعب
    for (const auto& b : engine.bullets()) {
        if (!b.alive) continue;
        const float rot = std::atan2(b.vel.y, b.vel.x) + 3.14159f * 0.5f;
        quad(b.pos.x, b.pos.y, 24.f, 40.f, atlas_.bullet, rot, kWhite);
    }

    // الصواريخ
    for (const auto& m : engine.missiles()) {
        if (!m.alive) continue;
        const float rot = std::atan2(m.vel.y, m.vel.x) + 3.14159f * 0.5f;
        quad(m.pos.x, m.pos.y, 52.f, 68.f, atlas_.missile, rot, kWhite);
    }

    // الجسيمات
    for (const auto& p : engine.particles()) {
        if (!p.alive) continue;
        const float fade = std::clamp(p.life / std::max(p.maxLife, 0.001f), 0.f, 1.f);
        std::array<float, 4> tint = withAlpha(p.color, fade);
        if (p.kind == 0) {
            quad(p.pos.x, p.pos.y, p.size * 3.2f, p.size * 1.6f,
                 atlas_.feather, p.rot, tint);
        } else if (p.kind == 1) {
            quad(p.pos.x, p.pos.y, p.size * 4.f, p.size * 4.f,
                 atlas_.soft, 0.f, tint);
        } else {
            quad(p.pos.x, p.pos.y, p.size * 4.f, p.size * 4.f,
                 atlas_.soft, 0.f, withAlpha(tint, 0.6f));
        }
    }

    const Player& pl = engine.player();
    const bool showPlayer = engine.state() != GameState::GameOver;

    if (showPlayer) {
        // لهب المحرك (وميض حي)
        const float flameH = 52.f + std::sin(t * 31.f) * 8.f;
        const std::array<float, 4> flameTint{1.f, 1.f, 1.f, 0.95f};
        quad(pl.pos.x, pl.pos.y + 16.f + flameH * 0.32f, 38.f, flameH,
             atlas_.flame, pl.tilt, flameTint);

        // الدرع
        if (pl.shield > 0) {
            const float pulse = 1.f + std::sin(t * 6.f) * 0.06f;
            quad(pl.pos.x, pl.pos.y, 158.f * pulse, 158.f * pulse, atlas_.soft, 0.f,
                 std::array<float, 4>{0.3f, 0.75f, 1.f, 0.32f});
            quad(pl.pos.x, pl.pos.y, 128.f * pulse, 128.f * pulse, atlas_.soft, 0.f,
                 std::array<float, 4>{0.6f, 0.9f, 1.f, 0.22f});
        }

        std::array<float, 4> shipTint = kWhite;
        if (pl.invulnTimer > 0.f && engine.state() == GameState::Playing &&
            int(t * 12.f) % 2 == 0) {
            shipTint = withAlpha(shipTint, 0.35f);
        }
        quad(pl.pos.x, pl.pos.y, 124.f, 124.f, atlas_.ship, pl.tilt, shipTint);
    }

    // نصوص عائمة (نقاط/قوى)
    for (const auto& ft : engine.texts()) {
        const float fade = std::clamp(ft.life / std::max(ft.maxLife, 0.001f), 0.f, 1.f);
        textShadowed(ft.pos.x, ft.pos.y, ft.text, ft.size,
                     withAlpha(ft.color, fade), 0);
    }

    // تعتيم خفيف لحالتي الإيقاف/النهاية (لوحات الواجهة من Java فوقه)
    if (engine.state() == GameState::Paused) {
        solidRect(W * 0.5f, H * 0.5f, W, H, {0.f, 0.f, 0.f, 0.45f});
    } else if (engine.state() == GameState::GameOver) {
        solidRect(W * 0.5f, H * 0.5f, W, H, {0.06f, 0.f, 0.02f, 0.4f});
    }

    // HUD أثناء اللعب
    if (engine.state() == GameState::Playing || engine.state() == GameState::Paused) {
        text(18.f, 26.f, "SCORE " + padScore(engine.score()), 21.f, kGold, 1);
        text(18.f, 52.f, "COINS " + std::to_string(engine.coins()), 15.f, kWhite, 1);

        const Chicken* boss = engine.findBoss();
        if (boss) {
            const float bw = 520.f, bx = W * 0.5f;
            textShadowed(bx, 14.f, "MOTHER HEN", 15.f,
                         std::array<float, 4>{1.f, 0.45f, 0.65f, 1.f}, 0);
            solidRect(bx, 34.f, bw + 6.f, 18.f, {1.f, 1.f, 1.f, 0.55f});
            solidRect(bx, 34.f, bw, 12.f, {0.f, 0.f, 0.f, 0.6f});
            const float ratio = boss->maxHp > 0
                ? std::clamp(float(boss->hp) / float(boss->maxHp), 0.f, 1.f) : 0.f;
            if (ratio > 0.f) {
                solidRect(bx - bw * 0.5f + bw * ratio * 0.5f, 34.f,
                          bw * ratio, 12.f, {0.92f, 0.22f, 0.22f, 0.95f});
            }
        } else {
            textShadowed(W * 0.5f, 26.f, "WAVE " + std::to_string(engine.wave()),
                         21.f, kWhite, 0);
        }

        // القلوب (حيوات) من اليمين
        for (int i = 0; i < pl.lives; ++i) {
            quad(W - 26.f - float(i) * 30.f, 26.f, 27.f, 23.f, atlas_.heart, 0.f, kWhite);
        }
        text(W - 18.f, 54.f, "WEAPON " + std::to_string(pl.weaponLevel + 1),
             15.f, {0.4f, 0.85f, 1.f, 1.f}, 2);
        text(W - 18.f, 78.f, "MISSILES " + std::to_string(pl.missiles),
             15.f, kOrange, 2);

        if (engine.combo() >= 2) {
            const float pulseSize = 19.f * (1.f + 0.08f * std::sin(t * 10.f));
            textShadowed(W * 0.5f, 62.f,
                         "COMBO X" + std::to_string(std::min(engine.combo(), 5)),
                         pulseSize, kOrange, 0);
        }
    }

    // إعلان الموجة/الزعيم
    const Banner& banner = engine.banner();
    if (banner.timer > 0.f && (engine.state() == GameState::Playing ||
                                engine.state() == GameState::MissionComplete)) {
        const float a = banner.timer > 1.9f
            ? std::clamp((2.2f - banner.timer) / 0.3f, 0.f, 1.f)
            : std::clamp(banner.timer / 0.6f, 0.f, 1.f);
        textShadowed(W * 0.5f, 252.f, banner.text, 44.f, withAlpha(kGold, a), 0);
        if (!banner.sub.empty()) {
            textShadowed(W * 0.5f, 296.f, banner.sub, 19.f, withAlpha(kWhite, a), 0);
        }
    }

    // الدفع الواحد لكل الإطار
    glUseProgram(program_);
    glBindTexture(GL_TEXTURE_2D, textureId_);
    glBindBuffer(GL_ARRAY_BUFFER, vbo_);
    glBufferData(GL_ARRAY_BUFFER, GLsizeiptr(verts_.size() * sizeof(Vertex)),
                 verts_.data(), GL_STREAM_DRAW);
    glEnableVertexAttribArray(GLuint(attrPos_));
    glEnableVertexAttribArray(GLuint(attrUV_));
    glEnableVertexAttribArray(GLuint(attrColor_));
    glVertexAttribPointer(GLuint(attrPos_), 2, GL_FLOAT, GL_FALSE,
                          GLsizeiptr(sizeof(Vertex)),
                          reinterpret_cast<const void*>(offsetof(Vertex, x)));
    glVertexAttribPointer(GLuint(attrUV_), 2, GL_FLOAT, GL_FALSE,
                          GLsizeiptr(sizeof(Vertex)),
                          reinterpret_cast<const void*>(offsetof(Vertex, u)));
    glVertexAttribPointer(GLuint(attrColor_), 4, GL_FLOAT, GL_FALSE,
                          GLsizeiptr(sizeof(Vertex)),
                          reinterpret_cast<const void*>(offsetof(Vertex, r)));

    glClearColor(0.02f, 0.01f, 0.08f, 1.f);
    glClear(GL_COLOR_BUFFER_BIT);
    glDrawArrays(GL_TRIANGLES, 0, GLsizei(verts_.size()));

    glDisableVertexAttribArray(GLuint(attrPos_));
    glDisableVertexAttribArray(GLuint(attrUV_));
    glDisableVertexAttribArray(GLuint(attrColor_));

    if (eglSwapBuffers(display_, surface_) != EGL_TRUE) {
        LOGE("eglSwapBuffers failed: %d", eglGetError());
        ready_ = false;
        return false;
    }
    return true;
}

} // namespace harb

#endif // __ANDROID__
