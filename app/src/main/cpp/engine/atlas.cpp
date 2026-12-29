// ============================================================
//  atlas.cpp — رسم كل أصول اللعبة إجرائياً داخل أطلس 1024x1024
//  الترتيب: Pixelfunctions -> Glyphs -> Sprites -> Background
// ============================================================
#include "atlas.h"

#include <algorithm>
#include <cmath>
#include <utility>

namespace harb {
namespace {

// خط حروف 5x7 لكل حرف: 7 صفوف × 5 أعمدة مفصولة بـ '/'
struct GlyphDef { char ch; const char* rows; };
constexpr GlyphDef kGlyphs[] = {
    {' ', "...../...../...../...../...../...../....."},
    {'A', ".###./#...#/#...#/#####/#...#/#...#/#...#"},
    {'B', "####./#...#/#...#/####./#...#/#...#/####."},
    {'C', ".###./#...#/#..../#..../#..../#...#/.###."},
    {'D', "####./#...#/#...#/#...#/#...#/#...#/####."},
    {'E', "#####/#..../#..../####./#..../#..../#####"},
    {'F', "#####/#..../#..../####./#..../#..../#...."},
    {'G', ".###./#...#/#..../#.###/#...#/#...#/.###."},
    {'H', "#...#/#...#/#...#/#####/#...#/#...#/#...#"},
    {'I', ".###./..#../..#../..#../..#../..#../.###."},
    {'J', "....#/....#/....#/....#/#...#/#...#/.###."},
    {'K', "#...#/#..#./#.#../##.../#.#../#..#./#...#"},
    {'L', "#..../#..../#..../#..../#..../#..../#####"},
    {'M', "#...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#"},
    {'N', "#...#/##..#/#.#.#/#..##/#...#/#...#/#...#"},
    {'O', ".###./#...#/#...#/#...#/#...#/#...#/.###."},
    {'P', "####./#...#/#...#/####./#..../#..../#...."},
    {'Q', ".###./#...#/#...#/#...#/#.#.#/#..#./.##.#"},
    {'R', "####./#...#/#...#/####./#.#../#..#./#...#"},
    {'S', ".####/#..../#..../.###./....#/....#/####."},
    {'T', "#####/..#../..#../..#../..#../..#../..#.."},
    {'U', "#...#/#...#/#...#/#...#/#...#/#...#/.###."},
    {'V', "#...#/#...#/#...#/#...#/#...#/.#.#./..#.."},
    {'W', "#...#/#...#/#...#/#.#.#/#.#.#/##.##/#...#"},
    {'X', "#...#/.#.#./..#../..#../..#../.#.#./#...#"},
    {'Y', "#...#/#...#/.#.#./..#../..#../..#../..#.."},
    {'Z', "#####/....#/....#/..#../.#.../#..../#####"},
    {'0', ".###./#...#/#..##/#.#.#/##..#/#...#/.###."},
    {'1', "..#../.##../..#../..#../..#../..#../.###."},
    {'2', ".###./#...#/....#/....#/..#../.#.../#####"},
    {'3', ".###./#...#/....#/..##./....#/#...#/.###."},
    {'4', "...#./..##./.#.#./#..#./#####/...#./...#."},
    {'5', "#####/#..../####./....#/....#/#...#/.###."},
    {'6', ".###./#..../#..../####./#...#/#...#/.###."},
    {'7', "#####/....#/....#/..#../..#../..#../..#.."},
    {'8', ".###./#...#/#...#/.###./#...#/#...#/.###."},
    {'9', ".###./#...#/#...#/.####/....#/....#/.###."},
    {':', "...../..#../...../...../...../..#../....."},
    {'+', "...../..#../..#../.###./..#../..#../....."},
    {'.', "...../...../...../...../...../...../..#.."},
    {'%', "##..#/##.#./....#/....#/..#../.#.../#..##"},
    {'!', "..#../..#../..#../..#../..#../...../..#.."},
    {'?', ".###./#...#/....#/..##./..#../...../..#.."},
    {'-', "...../...../...../.###./...../...../....."},
    {'/', "....#/....#/....#/....#/..#../.#.../#...."},
    {'(', "...#./..#../.#.../.#.../.#.../..#../...#."},
    {')', ".#.../..#../...#./...#./...#./..#../.#..."},
};

const char* glyphRows(char ch) {
    for (const auto& g : kGlyphs) {
        if (g.ch == ch) return g.rows;
    }
    return kGlyphs[0].rows; // مسافة
}

Rgba lerpColor(Rgba a, Rgba b, float t) {
    return rgba(uint8_t(a.r + (b.r - a.r) * t),
                uint8_t(a.g + (b.g - a.g) * t),
                uint8_t(a.b + (b.b - a.b) * t), 255);
}

} // namespace

int TextureAtlas::glyphIndex(char ch) {
    int i = 0;
    for (const auto& g : kGlyphs) {
        if (g.ch == ch) return i;
        ++i;
    }
    return 0; // مسافة
}

bool TextureAtlas::glyphExists(char ch) const {
    for (const auto& g : kGlyphs) {
        if (g.ch == ch) return true;
    }
    return false;
}

SpriteRect TextureAtlas::glyphRect(char ch) const {
    const int idx = glyphIndex(ch);
    const int col = idx % kFontCols;
    const int row = idx / kFontCols;
    return SpriteRect{kFontX + col * kFontCellW, kFontY + row * kFontCellH,
                      kFontCellW, kFontCellH};
}

// ------------------------- البكسلات -------------------------
Rgba TextureAtlas::pixelAt(int x, int y) const {
    if (x < 0 || y < 0 || x >= kW || y >= kH) return Rgba{};
    const size_t o = (size_t(y) * kW + size_t(x)) * 4;
    return Rgba{pixels[o], pixels[o + 1], pixels[o + 2], pixels[o + 3]};
}

int TextureAtlas::countOpaque(const SpriteRect& rect) const {
    int n = 0;
    const int x0 = std::max(0, rect.x), y0 = std::max(0, rect.y);
    const int x1 = std::min(kW, rect.x + rect.w), y1 = std::min(kH, rect.y + rect.h);
    for (int y = y0; y < y1; ++y)
        for (int x = x0; x < x1; ++x)
            if (pixelAt(x, y).a > 200) ++n;
    return n;
}

void TextureAtlas::setPixelPx(int x, int y, Rgba c) {
    if (x < 0 || y < 0 || x >= kW || y >= kH) return;
    const size_t o = (size_t(y) * kW + size_t(x)) * 4;
    pixels[o] = c.r; pixels[o + 1] = c.g; pixels[o + 2] = c.b; pixels[o + 3] = c.a;
}

void TextureAtlas::blendPixelPx(int x, int y, Rgba c) {
    if (x < 0 || y < 0 || x >= kW || y >= kH) return;
    const size_t o = (size_t(y) * kW + size_t(x)) * 4;
    const float sa = c.a / 255.f;
    const float da = pixels[o + 3] / 255.f;
    const float outA = sa + da * (1.f - sa);
    if (outA <= 0.0001f) { pixels[o + 3] = 0; return; }
    pixels[o]     = uint8_t((c.r * sa + pixels[o] * da * (1.f - sa)) / outA);
    pixels[o + 1] = uint8_t((c.g * sa + pixels[o + 1] * da * (1.f - sa)) / outA);
    pixels[o + 2] = uint8_t((c.b * sa + pixels[o + 2] * da * (1.f - sa)) / outA);
    pixels[o + 3] = uint8_t(outA * 255.f);
}

void TextureAtlas::fillRectPx(float x, float y, float w, float h, Rgba c) {
    const int x0 = std::max(0, int(std::floor(x)));
    const int y0 = std::max(0, int(std::floor(y)));
    const int x1 = std::min(kW, int(std::ceil(x + w)));
    const int y1 = std::min(kH, int(std::ceil(y + h)));
    for (int yy = y0; yy < y1; ++yy)
        for (int xx = x0; xx < x1; ++xx) setPixelPx(xx, yy, c);
}

void TextureAtlas::fillEllipsePx(float cx, float cy, float rx, float ry, Rgba c, bool blend) {
    if (rx <= 0.f || ry <= 0.f) return;
    const int x0 = std::max(0, int(std::floor(cx - rx)));
    const int x1 = std::min(kW, int(std::ceil(cx + rx)));
    const int y0 = std::max(0, int(std::floor(cy - ry)));
    const int y1 = std::min(kH, int(std::ceil(cy + ry)));
    for (int y = y0; y < y1; ++y) {
        for (int x = x0; x < x1; ++x) {
            const float dx = (x + 0.5f - cx) / rx;
            const float dy = (y + 0.5f - cy) / ry;
            if (dx * dx + dy * dy <= 1.f) {
                if (blend) blendPixelPx(x, y, c);
                else setPixelPx(x, y, c);
            }
        }
    }
}

void TextureAtlas::fillTrianglePx(float x0, float y0, float x1, float y1,
                                  float x2, float y2, Rgba c) {
    const int minX = std::max(0, int(std::floor(std::min({x0, x1, x2}))));
    const int maxX = std::min(kW, int(std::ceil(std::max({x0, x1, x2}))));
    const int minY = std::max(0, int(std::floor(std::min({y0, y1, y2}))));
    const int maxY = std::min(kH, int(std::ceil(std::max({y0, y1, y2}))));
    const float denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2);
    if (std::abs(denom) < 1e-9f) return;
    for (int y = minY; y < maxY; ++y) {
        for (int x = minX; x < maxX; ++x) {
            const float px = x + 0.5f, py = y + 0.5f;
            const float a = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / denom;
            const float b = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / denom;
            const float cc = 1.f - a - b;
            if (a >= 0.f && b >= 0.f && cc >= 0.f) setPixelPx(x, y, c);
        }
    }
}

void TextureAtlas::fillPolygonPx(const std::vector<std::array<float, 2>>& pts, Rgba c) {
    if (pts.size() < 3) return;
    float minX = pts[0][0], maxX = pts[0][0], minY = pts[0][1], maxY = pts[0][1];
    for (const auto& p : pts) {
        minX = std::min(minX, p[0]); maxX = std::max(maxX, p[0]);
        minY = std::min(minY, p[1]); maxY = std::max(maxY, p[1]);
    }
    const int x0 = std::max(0, int(std::floor(minX)));
    const int x1 = std::min(kW, int(std::ceil(maxX)));
    const int y0 = std::max(0, int(std::floor(minY)));
    const int y1 = std::min(kH, int(std::ceil(maxY)));
    const int n = int(pts.size());
    for (int y = y0; y < y1; ++y) {
        for (int x = x0; x < x1; ++x) {
            const float px = x + 0.5f, py = y + 0.5f;
            bool inside = false;
            for (int i = 0, j = n - 1; i < n; j = i++) {
                const float xi = pts[i][0], yi = pts[i][1];
                const float xj = pts[j][0], yj = pts[j][1];
                const bool crosses = ((yi > py) != (yj > py));
                if (crosses) {
                    const float xInt = xi + (py - yi) / (yj - yi) * (xj - xi);
                    if (px < xInt) inside = !inside;
                }
            }
            if (inside) setPixelPx(x, y, c);
        }
    }
}

void TextureAtlas::drawLinePx(float x0, float y0, float x1, float y1, float width, Rgba c) {
    const float len = std::hypot(x1 - x0, y1 - y0);
    const int steps = std::max(1, int(len * 2.f));
    const float r = width * 0.5f + 0.4f;
    for (int i = 0; i <= steps; ++i) {
        const float t = float(i) / float(steps);
        fillEllipsePx(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, r, r, c, true);
    }
}

void TextureAtlas::drawGlyphPx(char ch, float centerX, float centerY, int scale, Rgba c) {
    const char* rows = glyphRows(ch);
    const float gw = 5.f * float(scale), gh = 7.f * float(scale);
    const float ox = centerX - gw * 0.5f, oy = centerY - gh * 0.5f;
    int row = 0, col = 0;
    for (const char* p = rows; *p; ++p) {
        if (*p == '/') { ++row; col = 0; continue; }
        if (*p == '#') {
            fillRectPx(ox + col * scale, oy + row * scale,
                       float(scale), float(scale), c);
        }
        ++col;
    }
}

void TextureAtlas::drawFontCell(char ch, int cellX, int cellY) {
    drawGlyphPx(ch, cellX + kFontCellW * 0.5f, cellY + kFontCellH * 0.5f, 3,
                rgba(255, 255, 255, 255));
}

// ------------------------- السفينة -------------------------
void TextureAtlas::drawShip(int cx, int cy) {
    const Rgba wing = rgba(255, 112, 67);
    const Rgba wingShade = rgba(216, 67, 21);

    // الأجنحة
    fillPolygonPx({{float(cx), float(cy - 8)}, {float(cx - 9), float(cy + 14)},
                   {float(cx - 34), float(cy + 24)}, {float(cx - 34), float(cy + 33)},
                   {float(cx - 8), float(cy + 25)}}, wing);
    fillPolygonPx({{float(cx), float(cy - 8)}, {float(cx + 9), float(cy + 14)},
                   {float(cx + 34), float(cy + 24)}, {float(cx + 34), float(cy + 33)},
                   {float(cx + 8), float(cy + 25)}}, wing);
    // ظل الأجنحة السفلي
    fillPolygonPx({{float(cx - 34), float(cy + 27)}, {float(cx - 34), float(cy + 33)},
                   {float(cx - 8), float(cy + 25)}, {float(cx - 11), float(cy + 19)}}, wingShade);
    fillPolygonPx({{float(cx + 34), float(cy + 27)}, {float(cx + 34), float(cy + 33)},
                   {float(cx + 8), float(cy + 25)}, {float(cx + 11), float(cy + 19)}}, wingShade);

    // المدافع الجانبية
    fillRectPx(cx - 33, cy + 18, 6, 15, rgba(55, 71, 79));
    fillRectPx(cx + 27, cy + 18, 6, 15, rgba(55, 71, 79));

    // الجسم: نصف فاتح / نصف متوسط
    fillPolygonPx({{float(cx), float(cy - 34)}, {float(cx - 11), float(cy + 2)},
                   {float(cx - 9), float(cy + 26)}, {float(cx + 9), float(cy + 26)},
                   {float(cx + 11), float(cy + 2)}}, rgba(178, 235, 242));
    fillPolygonPx({{float(cx), float(cy - 34)}, {float(cx + 11), float(cy + 2)},
                   {float(cx + 9), float(cy + 26)}, {float(cx), float(cy + 26)}},
                  rgba(77, 208, 225));

    // مقدمة برتقالية
    fillTrianglePx(cx - 4, cy - 31, cx + 4, cy - 31, cx, cy - 22, rgba(255, 152, 0));

    // قمرة القيادة
    fillEllipsePx(cx, cy - 13, 6, 11, rgba(2, 136, 209));
    fillEllipsePx(cx - 2, cy - 18, 3, 6, rgba(179, 229, 252));
    fillEllipsePx(cx - 2.5f, cy - 21, 1.3f, 2.6f, rgba(255, 255, 255));
}

// ------------------------- الدجاج -------------------------
void TextureAtlas::drawChicken(int cx, int cy, float s, int frame, bool bossVariant) {
    auto X = [&](float ox) { return cx + ox * s; };
    auto Y = [&](float oy) { return cy + oy * s; };
    const Rgba orange = rgba(255, 152, 0);
    const Rgba red = rgba(239, 43, 60);
    const Rgba white = rgba(255, 255, 255);

    // الأرجل المتدلية والأقدام
    fillRectPx(X(-9) - 1.5f * s, Y(21), 3.f * s, 11.f * s, orange);
    fillRectPx(X(6) - 1.5f * s, Y(21), 3.f * s, 11.f * s, orange);
    fillRectPx(X(-13), Y(31), 9.f * s, 2.5f * s, orange);
    fillRectPx(X(4), Y(31), 9.f * s, 2.5f * s, orange);

    // ريش الذيل خلف الرأس
    fillEllipsePx(X(-13), Y(-19), 5.f * s, 11.f * s, rgba(232, 230, 245));
    fillEllipsePx(X(13), Y(-19), 5.f * s, 11.f * s, rgba(232, 230, 245));
    fillEllipsePx(X(0), Y(-23), 5.f * s, 12.f * s, rgba(232, 230, 245));

    // الجناحان حسب إطار الحركة
    const float wingY = (frame == 0) ? -3.f : 9.f;
    fillEllipsePx(X(-23), Y(wingY), 14.f * s, 7.f * s, rgba(237, 234, 248));
    fillEllipsePx(X(23), Y(wingY), 14.f * s, 7.f * s, rgba(237, 234, 248));
    fillEllipsePx(X(-25), Y(wingY + 1.f), 9.f * s, 4.f * s, rgba(207, 201, 232));
    fillEllipsePx(X(25), Y(wingY + 1.f), 9.f * s, 4.f * s, rgba(207, 201, 232));

    // الجسم مع ظل جانبي
    fillEllipsePx(X(0), Y(5), 23.f * s, 27.f * s, rgba(201, 194, 230));
    fillEllipsePx(X(0), Y(4), 22.f * s, 26.f * s, white);
    fillEllipsePx(X(7), Y(12), 13.f * s, 16.f * s, rgba(205, 200, 232, 110), true);

    // الرأس
    fillEllipsePx(X(0), Y(-16), 16.5f * s, 16.5f * s, rgba(201, 194, 230));
    fillEllipsePx(X(0), Y(-17), 15.5f * s, 15.5f * s, white);

    if (bossVariant) {
        // تاج ذهبي بدل العُرف
        fillPolygonPx({{X(-13), Y(-30)}, {X(-13), Y(-42)}, {X(-6), Y(-34)},
                       {X(0), Y(-45)}, {X(6), Y(-34)}, {X(13), Y(-42)},
                       {X(13), Y(-30)}}, rgba(255, 217, 61));
        fillRectPx(X(-13), Y(-32), 26.f * s, 4.f * s, rgba(241, 196, 15));
        fillEllipsePx(X(0), Y(-37), 3.f * s, 3.f * s, red);
        // حواجب غاضبة
        drawLinePx(X(-11), Y(-26), X(-2), Y(-21), 2.4f * s, rgba(198, 40, 40));
        drawLinePx(X(11), Y(-26), X(2), Y(-21), 2.4f * s, rgba(198, 40, 40));
    } else {
        // العُرف الأحمر: 3 كرات
        fillEllipsePx(X(-8), Y(-29), 6.f * s, 6.f * s, red);
        fillEllipsePx(X(0), Y(-33), 7.f * s, 7.f * s, red);
        fillEllipsePx(X(8), Y(-29), 6.f * s, 6.f * s, red);
    }

    // وجنتان ورديتان خفيفتان
    fillEllipsePx(X(-10), Y(-9), 3.5f * s, 3.f * s, rgba(255, 130, 160, 100), true);
    fillEllipsePx(X(10), Y(-9), 3.5f * s, 3.f * s, rgba(255, 130, 160, 100), true);

    // العينان
    fillEllipsePx(X(-6), Y(-18), 2.4f * s, 2.4f * s, rgba(34, 34, 34));
    fillEllipsePx(X(6), Y(-18), 2.4f * s, 2.4f * s, rgba(34, 34, 34));
    fillEllipsePx(X(-6.8f), Y(-19), 0.9f * s, 0.9f * s, white);
    fillEllipsePx(X(5.2f), Y(-19), 0.9f * s, 0.9f * s, white);

    // المنقار والأجور
    fillTrianglePx(X(-5), Y(-14), X(5), Y(-14), X(0), Y(-6), orange);
    fillTrianglePx(X(-3), Y(-9), X(3), Y(-9), X(0), Y(-4.5f), rgba(245, 124, 0));
    fillEllipsePx(X(0), Y(-2), 4.f * s, 6.f * s, red);
}

// ------------------------- باقي الكائنات -------------------------
void TextureAtlas::drawEggSprite(int cx, int cy) {
    fillEllipsePx(cx, cy, 13, 19, rgba(243, 156, 18));
    fillEllipsePx(cx - 2, cy - 3, 10, 15, rgba(255, 217, 61));
    fillEllipsePx(cx - 5, cy - 7, 4, 7, rgba(255, 255, 255, 220), true);
}

void TextureAtlas::drawBulletSprite(int cx, int cy) {
    fillEllipsePx(cx, cy, 5, 16, rgba(79, 195, 247));
    fillEllipsePx(cx, cy - 2, 3.2f, 12, rgba(179, 229, 252));
    fillEllipsePx(cx, cy - 6, 1.8f, 6, rgba(255, 255, 255));
}

void TextureAtlas::drawMissileSprite(int cx, int cy) {
    // الزعانف
    fillPolygonPx({{float(cx - 8), float(cy + 10)}, {float(cx - 16), float(cy + 24)},
                   {float(cx - 5), float(cy + 24)}}, rgba(230, 74, 25));
    fillPolygonPx({{float(cx + 8), float(cy + 10)}, {float(cx + 16), float(cy + 24)},
                   {float(cx + 5), float(cy + 24)}}, rgba(230, 74, 25));
    // الجسم والمقدمة
    fillPolygonPx({{float(cx), float(cy - 30)}, {float(cx + 8), float(cy + 10)},
                   {float(cx + 5), float(cy + 22)}, {float(cx - 5), float(cy + 22)},
                   {float(cx - 8), float(cy + 10)}}, rgba(255, 112, 67));
    fillTrianglePx(cx - 8, cy - 10, cx + 8, cy - 10, cx, cy - 30, rgba(255, 224, 130));
    // نافذة وشريط
    fillEllipsePx(cx, cy + 3, 5, 5, rgba(79, 195, 247));
    fillEllipsePx(cx - 1.5f, cy + 1, 1.8f, 1.8f, rgba(255, 255, 255));
    fillRectPx(cx - 7, cy + 13, 14, 4, rgba(216, 67, 21));
}

void TextureAtlas::drawFlameSprite(int cx, int cyTop) {
    fillTrianglePx(cx - 9, cyTop + 6, cx + 9, cyTop + 6, cx, cyTop + 38, rgba(255, 152, 0));
    fillEllipsePx(cx, cyTop + 14, 9, 16, rgba(255, 152, 0));
    fillTrianglePx(cx - 6, cyTop + 7, cx + 6, cyTop + 7, cx, cyTop + 28, rgba(255, 217, 61));
    fillEllipsePx(cx, cyTop + 12, 6, 11, rgba(255, 217, 61));
    fillEllipsePx(cx, cyTop + 9, 3, 6, rgba(255, 249, 196));
}

void TextureAtlas::drawFeatherSprite(int cx, int cy) {
    fillEllipsePx(cx, cy, 18, 7, rgba(255, 255, 255));
    fillEllipsePx(cx - 4, cy - 2, 10, 3.5f, rgba(237, 234, 248));
    drawLinePx(cx - 16, cy + 6, cx + 16, cy - 6, 1.6f, rgba(150, 140, 190));
    for (int i = 0; i < 4; ++i) {
        const float t = -0.6f + i * 0.4f;
        drawLinePx(cx + 16 * t, cy - 6 * t, cx + 16 * t - 5, cy - 6 * t - 5,
                   1.f, rgba(180, 172, 210, 180));
    }
}

void TextureAtlas::drawSoftSprite(int cx, int cy) {
    const int r = 22;
    for (int y = cy - r; y <= cy + r; ++y) {
        for (int x = cx - r; x <= cx + r; ++x) {
            const float d = std::hypot(float(x - cx), float(y - cy)) / float(r);
            if (d >= 1.f) continue;
            const float a = (1.f - d) * (1.f - d);
            blendPixelPx(x, y, rgba(255, 255, 255, uint8_t(a * 255.f)));
        }
    }
}

void TextureAtlas::drawHeartSprite(int cx, int cy, float s) {
    const Rgba pink = rgba(255, 94, 138);
    fillEllipsePx(cx - 9 * s, cy - 6 * s, 10 * s, 10 * s, pink);
    fillEllipsePx(cx + 9 * s, cy - 6 * s, 10 * s, 10 * s, pink);
    fillPolygonPx({{cx - 18 * s, cy - 1 * s}, {cx + 18 * s, cy - 1 * s},
                   {float(cx), cy + 20 * s}}, pink);
    fillEllipsePx(cx - 10 * s, cy - 9 * s, 3.5f * s, 3.5f * s,
                  rgba(255, 255, 255, 180), true);
}

void TextureAtlas::drawPowerCell(int idx, Rgba color, char letter, bool heartShape) {
    const SpriteRect& r = power[idx];
    const float cx = r.x + r.w * 0.5f, cy = r.y + r.h * 0.5f;
    fillEllipsePx(cx, cy, 29, 29, rgba(255, 255, 255));
    fillEllipsePx(cx, cy, 24, 24, color);
    fillEllipsePx(cx - 8, cy - 10, 10, 6, rgba(255, 255, 255, 70), true);
    if (heartShape) {
        drawHeartSprite(int(cx), int(cy), 0.85f);
    } else {
        drawGlyphPx(letter, cx, cy + 1, 3, rgba(255, 255, 255));
    }
}

// ------------------------- الخلفية -------------------------
void TextureAtlas::drawBackground() {
    const int bx = background.x, by = background.y;
    const int bw = background.w, bh = background.h;
    const Rgba top = rgba(13, 6, 48), bottom = rgba(36, 16, 88);

    for (int y = 0; y < bh; ++y) {
        const Rgba c = lerpColor(top, bottom, float(y) / float(bh - 1));
        for (int x = 0; x < bw; ++x) setPixelPx(bx + x, by + y, c);
    }

    // مولّد عشوائي حتمي (LCG) لنتائج ثابتة بين التشغيلات
    uint32_t state = 1234567u;
    auto rnd01 = [&]() {
        state = state * 1664525u + 1013904223u;
        return float(state >> 8) / float(1u << 24);
    };

    // سُدم ملوّنة ناعمة
    const Rgba palettes[3] = {rgba(124, 77, 255), rgba(255, 110, 64), rgba(64, 180, 255)};
    for (int i = 0; i < 26; ++i) {
        const float cx = rnd01() * bw, cy = rnd01() * bh;
        const float r = 30.f + rnd01() * 90.f;
        const Rgba base = palettes[int(rnd01() * 3.f) % 3];
        const float maxA = (i % 3 == 0) ? 26.f : 14.f;
        const int x0 = std::max(0, int(cx - r)), x1 = std::min(bw, int(cx + r));
        const int y0 = std::max(0, int(cy - r)), y1 = std::min(bh, int(cy + r));
        for (int y = y0; y < y1; ++y) {
            for (int x = x0; x < x1; ++x) {
                const float d = std::hypot(x - cx, y - cy) / r;
                if (d >= 1.f) continue;
                const float a = maxA * std::pow(1.f - d, 1.5f);
                blendPixelPx(bx + x, by + y, rgba(base.r, base.g, base.b, uint8_t(a)));
            }
        }
    }

    // نجوم
    for (int i = 0; i < 240; ++i) {
        const int x = int(rnd01() * bw), y = int(rnd01() * bh);
        const uint8_t a = uint8_t(120 + rnd01() * 135);
        blendPixelPx(bx + x, by + y, rgba(255, 255, 255, a));
        if (rnd01() < 0.35f) blendPixelPx(bx + x + 1, by + y, rgba(255, 255, 255, uint8_t(a * 0.7f)));
    }
    // نجوم براقة بشكل صليب
    for (int i = 0; i < 12; ++i) {
        const int x = int(rnd01() * bw), y = int(rnd01() * bh);
        for (int k = -3; k <= 3; ++k) {
            const uint8_t a = uint8_t(200 - std::abs(k) * 45);
            blendPixelPx(bx + x + k, by + y, rgba(255, 255, 255, a));
            blendPixelPx(bx + x, by + y + k, rgba(255, 255, 255, a));
        }
    }
}

// ------------------------- البناء الكامل -------------------------
TextureAtlas::TextureAtlas() : pixels(size_t(kW) * size_t(kH) * 4, 0) {
    // تخطيط الخلايا في الأطلس
    ship = {0, 0, 128, 128};
    chickenA = {128, 0, 128, 128};
    chickenB = {256, 0, 128, 128};
    boss = {384, 0, 256, 256};
    egg = {640, 0, 48, 64};
    bullet = {688, 0, 24, 48};
    missile = {712, 0, 48, 80};
    flame = {760, 0, 32, 48};
    feather = {792, 0, 48, 24};
    soft = {840, 0, 48, 48};
    heart = {888, 0, 48, 48};
    power[0] = {0, 256, 64, 64};
    power[1] = {64, 256, 64, 64};
    power[2] = {128, 256, 64, 64};
    power[3] = {192, 256, 64, 64};
    background = {0, 320, 512, 512};

    drawShip(ship.x + ship.w / 2, ship.y + ship.h / 2);
    drawChicken(chickenA.x + chickenA.w / 2, chickenA.y + chickenA.h / 2, 1.f, 0, false);
    drawChicken(chickenB.x + chickenB.w / 2, chickenB.y + chickenB.h / 2, 1.f, 1, false);
    drawChicken(boss.x + boss.w / 2, boss.y + boss.h / 2, 2.f, 0, true);
    drawEggSprite(egg.x + egg.w / 2, egg.y + egg.h / 2);
    drawBulletSprite(bullet.x + bullet.w / 2, bullet.y + bullet.h / 2);
    drawMissileSprite(missile.x + missile.w / 2, missile.y + missile.h / 2);
    drawFlameSprite(flame.x + flame.w / 2, flame.y + 4);
    drawFeatherSprite(feather.x + feather.w / 2, feather.y + feather.h / 2);
    drawSoftSprite(soft.x + soft.w / 2, soft.y + soft.h / 2);
    drawHeartSprite(heart.x + heart.w / 2, heart.y + heart.h / 2, 1.f);

    drawPowerCell(0, rgba(255, 71, 87), 'P', false);
    drawPowerCell(1, rgba(41, 182, 246), 'S', false);
    drawPowerCell(2, rgba(255, 167, 38), 'M', false);
    drawPowerCell(3, rgba(255, 94, 138), '+', true);

    drawBackground();

    for (const auto& g : kGlyphs) {
        const SpriteRect r = glyphRect(g.ch);
        drawFontCell(g.ch, r.x, r.y);
    }
}

} // namespace harb
