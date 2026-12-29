#pragma once
// ============================================================
//  atlas.h — أطلس رسومات إجرائي (Procedural Texture Atlas)
//  كل صور اللعبة (سفينة، دجاج، بيض، زعيم، خلفية، خط الحروف)
//  تُرسم برمجياً هنا كبكسلات RGBA في الذاكرة، ثم يرفعها الـ
//  Renderer كخريطة OpenGL واحدة. لا توجد أي ملفات صور خارجية
//  ولا أي أصول مأخوذة من ألعاب أخرى.
//  هذا الملف C++ خالص (بدون GL/Android) وقابل للاختبار على المضيف.
// ============================================================
#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace harb {

struct Rgba {
    uint8_t r = 0, g = 0, b = 0, a = 0;
};

struct SpriteRect {
    int x = 0, y = 0, w = 0, h = 0;
};

class TextureAtlas {
public:
    static constexpr int kW = 1024;
    static constexpr int kH = 1024;

    // خلايا الخط الرقمي (5x7 مصغرة ×3 داخل خلية 24x32)
    static constexpr int kFontCellW = 24;
    static constexpr int kFontCellH = 32;
    static constexpr int kFontCols = 16;
    static constexpr int kFontX = 512;
    static constexpr int kFontY = 320;

    std::vector<uint8_t> pixels; // RGBA8 بترتيب الصورة (y للأسفل)

    SpriteRect ship;
    SpriteRect chickenA; // جناح مرفوع
    SpriteRect chickenB; // جناح منخفض
    SpriteRect boss;
    SpriteRect egg;
    SpriteRect bullet;
    SpriteRect missile;
    SpriteRect flame;
    SpriteRect feather;
    SpriteRect soft;     // جسيم دائري ناعم (شرارات/دخان)
    SpriteRect heart;
    SpriteRect power[4]; // بترتيب PowerKind: Weapon, Shield, Missile, Life
    SpriteRect background;

    TextureAtlas();

    // مستطيل خلية حرف ما في الأطلس (أحرف غير معروفة -> مسافة)
    SpriteRect glyphRect(char ch) const;
    bool glyphExists(char ch) const;
    static int glyphIndex(char ch);

    // وصول البكسلات (للرسم والاختبارات)
    Rgba pixelAt(int x, int y) const;
    int countOpaque(const SpriteRect& rect) const;

private:
    void setPixelPx(int x, int y, Rgba c);
    void blendPixelPx(int x, int y, Rgba c);
    void fillRectPx(float x, float y, float w, float h, Rgba c);
    void fillEllipsePx(float cx, float cy, float rx, float ry, Rgba c, bool blend = false);
    void fillTrianglePx(float x0, float y0, float x1, float y1,
                        float x2, float y2, Rgba c);
    void fillPolygonPx(const std::vector<std::array<float, 2>>& pts, Rgba c);
    void drawLinePx(float x0, float y0, float x1, float y1, float width, Rgba c);
    void drawGlyphPx(char ch, float centerX, float centerY, int scale, Rgba c);

    // رسامو الكائنات (كلها داخل خلاياها)
    void drawShip(int cx, int cy);
    void drawChicken(int cx, int cy, float s, int frame, bool bossVariant);
    void drawEggSprite(int cx, int cy);
    void drawBulletSprite(int cx, int cy);
    void drawMissileSprite(int cx, int cy);
    void drawFlameSprite(int cx, int cy);
    void drawFeatherSprite(int cx, int cy);
    void drawSoftSprite(int cx, int cy);
    void drawHeartSprite(int cx, int cy, float s);
    void drawPowerCell(int idx, Rgba color, char letter, bool heartShape);
    void drawBackground();
    void drawFontCell(char ch, int cellX, int cellY);
};

inline Rgba rgba(uint8_t r, uint8_t g, uint8_t b, uint8_t a = 255) {
    return Rgba{r, g, b, a};
}

} // namespace harb
