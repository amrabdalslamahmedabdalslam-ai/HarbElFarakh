#pragma once
// ============================================================
//  renderer.h — رسام OpenGL ES 2.0 أصلي (Android فقط)
//  ------------------------------------------------------------
//  القرار المعماري: الرسم والتحديث معاً على خيط C++ واحد.
//  الـ Renderer يقرأ حالة GameEngine كما هي لحظة الرسم —
//  لا نسخ، لا مزامنة، لا استدعاءات JNI لكل إطار، وكل الـ
//  Sprites في خريطة أطلس واحدة تُرسم بدفعة واحدة (One Draw Call).
//  التفاصيل في docs/ARCHITECTURE_AR.md
// ============================================================
#ifdef __ANDROID__

#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <android/native_window.h>

#include <array>
#include <atomic>
#include <string>
#include <vector>

#include "atlas.h"
#include "game_engine.h"

namespace harb {

class Renderer {
public:
    Renderer();
    ~Renderer();

    Renderer(const Renderer&) = delete;
    Renderer& operator=(const Renderer&) = delete;

    // إنشاء سياق EGL وGL على الخيط الحالي (خيط الرسم). يتولى ملكية
    // مرجع ANativeWindow الممرر ويحرره في destroy().
    bool init(ANativeWindow* window);
    void setSurfaceSize(int wPx, int hPx);
    // رسم إطار كامل + تبديل المخازن. false = فقدان السطح (يجب الإيقاف).
    bool draw(const GameEngine& engine);
    void destroy();
    bool ready() const { return ready_; }

private:
    struct Vertex {
        float x, y, u, v;
        float r, g, b, a;
    };

    bool initEGL(ANativeWindow* window);
    bool initGL();
    GLuint loadShader(GLenum type, const char* source);

    float toClipX(float logicalX, const GameEngine& engine) const;
    float toClipY(float logicalY, const GameEngine& engine) const;

    // بناء القوائم والنصوص يتم داخل draw() عبر lambdas محلية
    // (quad / solidRect / text) تستفيد من تحويل المحرك مباشرة.

    EGLDisplay display_ = EGL_NO_DISPLAY;
    EGLSurface surface_ = EGL_NO_SURFACE;
    EGLContext context_ = EGL_NO_CONTEXT;
    ANativeWindow* window_ = nullptr;

    GLuint program_ = 0;
    GLuint textureId_ = 0;
    GLuint vbo_ = 0;
    GLint attrPos_ = -1, attrUV_ = -1, attrColor_ = -1;

    TextureAtlas atlas_;
    std::vector<Vertex> verts_;

    std::atomic<int> surfW_{0};
    std::atomic<int> surfH_{0};
    bool ready_ = false;

    // اهتزاز الشاشة الحالي أثناء بناء الإطار
    float shakeX_ = 0.f, shakeY_ = 0.f;
};

} // namespace harb

#endif // __ANDROID__
