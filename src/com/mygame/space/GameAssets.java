package com.mygame.space;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Loads the 5 painted galaxy backgrounds and pre-bakes glow textures + crisp
 * 3D-shaded arcade renderers with minimal per-frame allocations.
 */
public class GameAssets {
    public static final int NUM_BGS = 5;
    public final Bitmap[] bgs = new Bitmap[NUM_BGS];

    // Pre-baked soft glow sprites (for blazing 60 FPS additive bloom)
    public final Bitmap glowCyan, glowGold, glowRed, glowGreen, glowMagenta, glowWhite, glowOrange;
    // Pre-baked metallic/specular shaders for common reuse
    private final RadialGradient rockGrad;
    private final RadialGradient shieldBubbleGrad;
    private final LinearGradient steelGrad;
    private final LinearGradient goldTrimGrad;

    // Pre-allocated scratch paints/paths/rects to eliminate GC stutter
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint addPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();
    private final RectF srcRf = new RectF();
    private final Camera cam3D = new Camera();
    private final Matrix mat3D = new Matrix();

    // 10 distinct heroic ships metadata
    public static final String[] PLANE_NAMES = {
            "الفارس", "المقاتلة", "الدبور", "الصقر", "العنقاء",
            "الجبار", "الشبح", "النجم", "المدمر", "الأسطورة"
    };
    public static final int[] PLANE_PRICES = {0, 250, 550, 950, 1500, 2300, 3400, 5000, 7200, 11000};
    public static final int[] PLANE_PWR = {16, 26, 38, 52, 70, 95, 125, 165, 215, 290};
    public static final int[] PLANE_LIVES = {3, 3, 4, 4, 5, 5, 6, 6, 7, 8};
    public static final int[] PLANE_SHOTS = {1, 1, 2, 2, 2, 3, 3, 3, 4, 4};
    public static final int[] PLANE_PRIMARY = {
            0xFFE53935, 0xFF00B0FF, 0xFF00E676, 0xFF7C4DFF, 0xFFFFB300,
            0xFFFF6D00, 0xFF37474F, 0xFFF50057, 0xFFD500F9, 0xFFF5F7FA
    };
    public static final int[] PLANE_ACCENT = {
            0xFFFFD54F, 0xFF80D8FF, 0xFFCCFF90, 0xFFEA80FC, 0xFFFF5252,
            0xFFFFEA00, 0xFF00E5FF, 0xFFFFD740, 0xFF18FFFF, 0xFFFFD700
    };

    // Chapter palettes matching the 5 galaxy backgrounds
    public static final int[] CHAPTER_ACCENTS = {
            0xFF40C4FF, 0xFFFF7043, 0xFF1DE9B6, 0xFFEA80FC, 0xFFFFD740
    };
    public static final String[] CHAPTER_NAMES = {
            "سديم أوريون الأزرق",
            "حزام المستعر الأحمر",
            "القطاع الزمردي",
            "قلب المجرة البنفسجي",
            "عاصفة الكسوف الذهبية"
    };

    public GameAssets(Context ctx) {
        addPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        String pkg = ctx.getPackageName();
        for (int i = 0; i < NUM_BGS; i++) {
            int id = ctx.getResources().getIdentifier("galaxy_bg_" + (i + 1), "drawable", pkg);
            if (id != 0) {
                try {
                    bgs[i] = BitmapFactory.decodeResource(ctx.getResources(), id, opts);
                } catch (OutOfMemoryError ignored) {
                    bgs[i] = null;
                }
            }
        }

        glowCyan = makeGlowBitmap(96, 0xFF00E5FF);
        glowGold = makeGlowBitmap(96, 0xFFFFD740);
        glowRed = makeGlowBitmap(96, 0xFFFF2A4A);
        glowGreen = makeGlowBitmap(96, 0xFF00FF88);
        glowMagenta = makeGlowBitmap(96, 0xFFFF40FF);
        glowWhite = makeGlowBitmap(96, 0xFFFFFFFF);
        glowOrange = makeGlowBitmap(96, 0xFFFF8800);

        rockGrad = new RadialGradient(-10, -10, 46,
                new int[]{0xFFC5A88F, 0xFF8C6B53, 0xFF543C2D, 0xFF2B1C14},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        shieldBubbleGrad = new RadialGradient(0, 0, 68,
                new int[]{0x0000E5FF, 0x1000E5FF, 0x6600E5FF, 0xCC99F5FF},
                new float[]{0f, 0.60f, 0.86f, 1f}, Shader.TileMode.CLAMP);
        steelGrad = new LinearGradient(-20, 0, 20, 0,
                new int[]{0xFF607D8B, 0xFFCFD8DC, 0xFFFFFFFF, 0xFFB0BEC5, 0xFF455A64},
                new float[]{0f, 0.25f, 0.50f, 0.78f, 1f}, Shader.TileMode.CLAMP);
        goldTrimGrad = new LinearGradient(-20, 0, 20, 0,
                new int[]{0xFF9C6600, 0xFFFFD54F, 0xFFFFFFBB, 0xFFFFB300, 0xFF8C5400},
                new float[]{0f, 0.30f, 0.50f, 0.75f, 1f}, Shader.TileMode.CLAMP);
    }

    private Bitmap makeGlowBitmap(int size, int color) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        float c = size / 2f;
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new RadialGradient(c, c, c,
                new int[]{
                        Color.argb(220, 255, 255, 255),
                        Color.argb(150, r, g, b),
                        Color.argb(55, r, g, b),
                        Color.argb(0, r, g, b)
                },
                new float[]{0f, 0.22f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(c, c, c, gp);
        return bmp;
    }

    public void drawGlow(Canvas c, Bitmap glow, float x, float y, float radius, int alpha) {
        if (glow == null || alpha <= 2) return;
        addPaint.setAlpha(Math.min(255, alpha));
        rf.set(x - radius, y - radius, x + radius, y + radius);
        c.drawBitmap(glow, null, rf, addPaint);
        addPaint.setAlpha(255);
    }

    public void drawBackground(Canvas c, int bgIdx, float vw, float vh, float scrollY) {
        Bitmap bg = bgs[Math.abs(bgIdx) % NUM_BGS];
        if (bg == null) {
            c.drawColor(0xFF040718);
            return;
        }
        // Subtle seamless slow vertical pan (gentle mirror wrap to avoid hard seam)
        float wrap = ((scrollY % (vh * 2f)) + vh * 2f) % (vh * 2f);
        if (wrap > vh) {
            // Draw mirrored smoothly using alpha fade between top & bottom
            float y = wrap - vh;
            srcRf.set(0, 0, bg.getWidth(), bg.getHeight());
            p.setAlpha(255);
            rf.set(0, y - vh, vw, y);
            c.drawBitmap(bg, null, rf, p);
            c.save();
            c.scale(1f, -1f, vw * 0.5f, y + vh * 0.5f);
            rf.set(0, y, vw, y + vh);
            c.drawBitmap(bg, null, rf, p);
            c.restore();
        } else {
            p.setAlpha(255);
            c.save();
            c.scale(1f, -1f, vw * 0.5f, wrap - vh * 0.5f);
            rf.set(0, wrap - vh, vw, wrap);
            c.drawBitmap(bg, null, rf, p);
            c.restore();
            rf.set(0, wrap, vw, wrap + vh);
            c.drawBitmap(bg, null, rf, p);
        }
    }

    /**
     * Apply real 3D perspective rotation around (x, y) using android.graphics.Camera.
     */
    private void apply3DTilt(Canvas c, float x, float y, float rotX, float rotY, float rotZ) {
        cam3D.save();
        cam3D.setLocation(0f, 0f, -14f);
        cam3D.rotateX(rotX);
        cam3D.rotateY(rotY);
        cam3D.rotateZ(rotZ);
        cam3D.getMatrix(mat3D);
        cam3D.restore();
        mat3D.preTranslate(0f, 0f);
        mat3D.postTranslate(x, y);
        c.concat(mat3D);
    }

    public void drawEnemyDrone(Canvas c, float x, float y, float scale, int kind,
                               float phase, float hpRatio, boolean shielded, boolean hitFlash,
                               float recoilTilt, boolean diving) {
        int core = hitFlash ? Color.WHITE : (kind == 1 ? 0xFFFF4568 :
                (kind == 2 ? 0xFF42D8FF : (kind == 3 ? 0xFF7CFFB2 :
                        (kind == 4 ? 0xFFC4CFDF : (kind == 5 ? 0xFFFFD66B : 0xFFB58AFF)))));
        int edge = hitFlash ? Color.WHITE : (kind == 1 ? 0xFFFFA0A8 :
                (kind == 2 ? 0xFFB7F3FF : (kind == 3 ? 0xFFC1FFD8 :
                        (kind == 4 ? 0xFFF0F4FC : (kind == 5 ? 0xFFFFF1B5 : 0xFFE0C8FF)))));
        Bitmap glow = kind == 1 ? glowRed : (kind == 3 ? glowGreen :
                (kind == 5 ? glowGold : (kind == 4 ? glowWhite : glowCyan)));
        drawGlow(c, glow, x, y, 48f * scale, hitFlash ? 210 : 105);

        p.setShader(null);
        p.setColor(0x46000000);
        rf.set(x - 31f * scale, y + 18f * scale, x + 31f * scale, y + 34f * scale);
        c.drawOval(rf, p);

        float nx = Math.max(-1f, Math.min(1f, (x - WaveFactory.VW * 0.5f) / (WaveFactory.VW * 0.5f)));
        c.save();
        apply3DTilt(c, x, y, diving ? -16f : 5f, -nx * 18f + recoilTilt, recoilTilt * 0.35f);
        c.scale(scale, scale);

        float pulse = (float) Math.sin(phase * 5f) * 4f;
        p.setColor(hitFlash ? Color.WHITE : 0xFF26364E);
        path.reset();
        path.moveTo(-18f, -9f);
        path.lineTo(-43f, -22f - pulse);
        path.lineTo(-36f, 3f);
        path.lineTo(-19f, 14f);
        path.close();
        c.drawPath(path, p);
        path.reset();
        path.moveTo(18f, -9f);
        path.lineTo(43f, -22f + pulse);
        path.lineTo(36f, 3f);
        path.lineTo(19f, 14f);
        path.close();
        c.drawPath(path, p);

        p.setColor(hitFlash ? Color.WHITE : 0xFF526783);
        path.reset();
        path.moveTo(0f, -33f);
        path.lineTo(27f, -15f);
        path.lineTo(24f, 17f);
        path.lineTo(0f, 31f);
        path.lineTo(-24f, 17f);
        path.lineTo(-27f, -15f);
        path.close();
        c.drawPath(path, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(edge);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(core);
        c.drawCircle(0f, 0f, 15f, p);
        p.setColor(hitFlash ? Color.WHITE : 0xFF132239);
        c.drawCircle(0f, 0f, 9f, p);
        drawGlow(c, glow, 0f, 0f, 23f, 150);
        p.setColor(edge);
        c.drawCircle(-3f, -3f, 3.2f, p);

        p.setColor(hitFlash ? Color.WHITE : 0xFF8CA1BB);
        c.drawCircle(-31f, -4f, 3f, p);
        c.drawCircle(31f, -4f, 3f, p);
        c.drawLine(-14f, 20f, -8f, 26f + pulse * 0.25f, p);
        c.drawLine(14f, 20f, 8f, 26f - pulse * 0.25f, p);

        if (hpRatio > 0f && hpRatio < 0.99f) {
            p.setColor(0xAA000000);
            rf.set(-22f, -45f, 22f, -40f);
            c.drawRoundRect(rf, 2.5f, 2.5f, p);
            p.setColor(hpRatio > 0.5f ? 0xFF00E676 : (hpRatio > 0.25f ? 0xFFFFD740 : 0xFFFF1744));
            rf.set(-22f, -45f, -22f + 44f * hpRatio, -40f);
            c.drawRoundRect(rf, 2.5f, 2.5f, p);
        }
        if (shielded) {
            p.setShader(shieldBubbleGrad);
            c.drawCircle(0f, 0f, 53f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f);
            p.setColor(0xCC80D8FF);
            c.drawCircle(0f, 0f, 51f, p);
            p.setStyle(Paint.Style.FILL);
        }
        c.restore();
    }

    /**
     * Draw sleek 3D-shaded arcade fighter jet (10 distinct hull tints & wing styles).
     */
    public void drawShip(Canvas c, float x, float y, int type, float tiltDeg, float scale,
                         float time, boolean shieldActive, int weaponColor, boolean hitFlash) {
        int safeType = Math.max(0, Math.min(9, type));
        int primary = hitFlash ? Color.WHITE : PLANE_PRIMARY[safeType];
        int accent = hitFlash ? Color.WHITE : PLANE_ACCENT[safeType];
        float wingSpan = 50f + (safeType % 5) * 4f + (safeType >= 5 ? 6f : 0f);
        float bankSq = Math.max(0.76f, 1f - Math.abs(tiltDeg) * 0.008f);

        // Soft 3D cast drop-shadow for floating depth
        p.setShader(null);
        p.setColor(0x44000000);
        rf.set(x - wingSpan * 0.65f * scale + 10f, y + 18f * scale, x + wingSpan * 0.65f * scale + 14f, y + 58f * scale);
        c.drawOval(rf, p);

        c.save();
        apply3DTilt(c, x, y, 10f, -tiltDeg * 0.95f, tiltDeg * 0.42f);
        c.scale(scale, scale);

        // Soft thruster glow bloom underneath
        float flicker = 0.85f + 0.30f * (float) Math.sin(time * 42f);
        drawGlow(c, glowCyan, -12, 44, 24 * flicker, 165);
        drawGlow(c, glowCyan, 12, 44, 24 * flicker, 165);
        if (safeType >= 4) {
            drawGlow(c, glowOrange, 0, 50, 26 * flicker, 120);
        }

        // Animated twin plasma exhaust flames
        drawExhaustFlame(c, -12, 34, 8.5f, 34f * flicker, accent);
        drawExhaustFlame(c, 12, 34, 8.5f, 34f * flicker, accent);
        if (safeType >= 6) {
            drawExhaustFlame(c, 0, 38, 10f, 44f * flicker, 0xFFFFFFFF);
        }

        // Swept dark undercarriage shadow wings for depth
        p.setShader(null);
        p.setColor(0xFF1B263B);
        path.reset();
        path.moveTo(0, -18);
        path.lineTo(-wingSpan, 24);
        path.lineTo(-wingSpan + 10, 38);
        path.lineTo(-14, 24);
        path.lineTo(14, 24);
        path.lineTo(wingSpan - 10, 38);
        path.lineTo(wingSpan, 24);
        path.close();
        c.drawPath(path, p);

        // Main metallic wings
        p.setShader(steelGrad);
        path.reset();
        path.moveTo(0, -32);
        path.lineTo(-wingSpan + 2, 16);
        path.lineTo(-wingSpan + 12, 32);
        path.lineTo(-14, 18);
        path.lineTo(14, 18);
        path.lineTo(wingSpan - 12, 32);
        path.lineTo(wingSpan - 2, 16);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);

        // Primary colored wing stripes
        p.setColor(primary);
        path.reset();
        path.moveTo(-14, -4);
        path.lineTo(-wingSpan + 7, 18);
        path.lineTo(-wingSpan + 16, 26);
        path.lineTo(-16, 12);
        path.close();
        c.drawPath(path, p);
        path.reset();
        path.moveTo(14, -4);
        path.lineTo(wingSpan - 7, 18);
        path.lineTo(wingSpan - 16, 26);
        path.lineTo(16, 12);
        path.close();
        c.drawPath(path, p);

        // Forward canards for high-tier ships
        if (safeType >= 2) {
            p.setColor(accent);
            path.reset();
            path.moveTo(0, -48);
            path.lineTo(-24, -18);
            path.lineTo(-10, -14);
            path.lineTo(10, -14);
            path.lineTo(24, -18);
            path.close();
            c.drawPath(path, p);
        }

        // Wingtip twin laser pods glowing with current weapon color
        p.setColor(0xFF263238);
        rf.set(-wingSpan + 1, 2, -wingSpan + 13, 30);
        c.drawRoundRect(rf, 4, 4, p);
        rf.set(wingSpan - 13, 2, wingSpan - 1, 30);
        c.drawRoundRect(rf, 4, 4, p);
        p.setColor(weaponColor);
        c.drawCircle(-wingSpan + 7, 3, 4.2f, p);
        c.drawCircle(wingSpan - 7, 3, 4.2f, p);

        // Rear twin stabilizers
        p.setColor(primary);
        path.reset();
        path.moveTo(-16, 10);
        path.lineTo(-24, 34);
        path.lineTo(-11, 32);
        path.close();
        c.drawPath(path, p);
        path.reset();
        path.moveTo(16, 10);
        path.lineTo(24, 34);
        path.lineTo(11, 32);
        path.close();
        c.drawPath(path, p);

        // Central cylindrical 3D fuselage
        p.setShader(safeType == 9 ? goldTrimGrad : steelGrad);
        path.reset();
        path.moveTo(0, -64);
        path.cubicTo(-14, -42, -18, 0, -16, 35);
        path.lineTo(16, 35);
        path.cubicTo(18, 0, 14, -42, 0, -64);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);

        // Nose accent cone
        p.setColor(primary);
        path.reset();
        path.moveTo(0, -64);
        path.lineTo(-8, -40);
        path.lineTo(8, -40);
        path.close();
        c.drawPath(path, p);

        // Specular center ridge line
        p.setColor(0x99FFFFFF);
        p.setStrokeWidth(2.4f);
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(0, -56, 0, 30, p);
        // Subtle hull outline for crisp contrast against bright nebulae
        p.setColor(0xAA0A1628);
        p.setStrokeWidth(1.8f);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        // Engine thruster nozzles
        p.setColor(0xFF37474F);
        c.drawRoundRect(-17, 31, -7, 39, 3, 3, p);
        c.drawRoundRect(7, 31, 17, 39, 3, 3, p);

        // Glossy glass cockpit canopy with sky reflection
        p.setColor(0xFF0A2540);
        rf.set(-9.5f, -34, 9.5f, 4);
        c.drawOval(rf, p);
        p.setColor(safeType == 7 || safeType == 8 ? 0xFFFF80AB : 0xFF29B6F6);
        rf.set(-7.5f, -31, 7.5f, 0);
        c.drawOval(rf, p);
        p.setColor(0xEEFFFFFF);
        rf.set(-5, -27, -0.5f, -12);
        c.drawOval(rf, p);
        c.drawCircle(-2.5f, -29, 2f, p);

        // Wing edge specular highlight
        p.setColor(0x66FFFFFF);
        p.setStrokeWidth(1.6f);
        c.drawLine(-wingSpan + 6, 15, -6, -24, p);
        c.drawLine(wingSpan - 6, 15, 6, -24, p);

        c.restore();

        // Pulsing energy shield bubble when invincible/shielded
        if (shieldActive) {
            float pulse = 1f + 0.06f * (float) Math.sin(time * 12f);
            float rad = 66f * scale * pulse;
            c.save();
            c.translate(x, y - 4 * scale);
            c.scale(rad / 68f, rad / 68f);
            p.setShader(shieldBubbleGrad);
            c.drawCircle(0, 0, 68f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(0xCC80F5FF);
            c.drawCircle(0, 0, 66f, p);
            // Rotating hex highlight arcs
            p.setStrokeWidth(4.5f);
            p.setColor(0xEEFFFFFF);
            rf.set(-64, -64, 64, 64);
            float a = (time * 110f) % 360f;
            c.drawArc(rf, a, 55f, false, p);
            c.drawArc(rf, a + 180f, 55f, false, p);
            p.setStyle(Paint.Style.FILL);
            c.restore();
        }
    }

    private void drawExhaustFlame(Canvas c, float cx, float topY, float hw, float len, int outerColor) {
        p.setColor(outerColor);
        p.setAlpha(210);
        path.reset();
        path.moveTo(cx - hw, topY);
        path.quadTo(cx - hw * 0.6f, topY + len * 0.65f, cx, topY + len);
        path.quadTo(cx + hw * 0.6f, topY + len * 0.65f, cx + hw, topY);
        path.close();
        c.drawPath(path, p);

        p.setColor(Color.WHITE);
        p.setAlpha(245);
        path.reset();
        path.moveTo(cx - hw * 0.55f, topY);
        path.quadTo(cx, topY + len * 0.65f, cx + hw * 0.55f, topY);
        path.close();
        c.drawPath(path, p);
        p.setAlpha(255);
    }

    public void drawBossCore(Canvas c, float x, float y, int bossType, float phase,
                             float armorRatio, boolean shielded, boolean hitFlash,
                             float chargeRatio) {
        p.setShader(null);
        int core = hitFlash ? Color.WHITE : (bossType == 0 ? 0xFF7E79FF :
                (bossType == 1 ? 0xFFFF526D : (bossType == 2 ? 0xFF52DFFF : 0xFFFFC04D)));
        int edge = hitFlash ? Color.WHITE : (bossType == 0 ? 0xFFD8D5FF :
                (bossType == 1 ? 0xFFFFC2C8 : (bossType == 2 ? 0xFFC6FAFF : 0xFFFFF0B3)));
        Bitmap glow = bossType == 1 ? glowRed : (bossType == 2 ? glowCyan :
                (bossType == 3 ? glowGold : glowMagenta));
        drawGlow(c, glow, x, y, 190f, 145 + (int) (35f * Math.sin(phase * 3f)));

        c.save();
        apply3DTilt(c, x, y, 5f + (float) Math.sin(phase * 1.7f) * 3f,
                (float) Math.sin(phase) * 8f, (float) Math.sin(phase * 0.8f) * 3f);
        c.rotate(phase * 8f);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8f);
        p.setColor(0xAA233653);
        rf.set(-112f, -112f, 112f, 112f);
        c.drawOval(rf, p);
        p.setStrokeWidth(4f);
        p.setColor(edge);
        rf.set(-100f, -100f, 100f, 100f);
        c.drawArc(rf, phase * 34f, 245f, false, p);
        p.setColor(0x886D8BAA);
        c.drawArc(rf, phase * -26f + 180f, 78f, false, p);
        p.setStyle(Paint.Style.FILL);

        for (int i = 0; i < 6; i++) {
            c.save();
            c.rotate(i * 60f);
            p.setColor(hitFlash ? Color.WHITE : 0xFF344962);
            rf.set(-17f, -105f, 17f, -72f);
            c.drawRoundRect(rf, 6f, 6f, p);
            p.setColor(edge);
            c.drawCircle(0f, -91f, 4f, p);
            c.restore();
        }

        p.setColor(hitFlash ? Color.WHITE : 0xFF26364E);
        path.reset();
        path.moveTo(0f, -68f);
        path.lineTo(58f, -34f);
        path.lineTo(58f, 34f);
        path.lineTo(0f, 68f);
        path.lineTo(-58f, 34f);
        path.lineTo(-58f, -34f);
        path.close();
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setColor(edge);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        p.setColor(core);
        c.drawCircle(0f, 0f, 36f, p);
        p.setColor(0xFF101C32);
        c.drawCircle(0f, 0f, 25f, p);
        drawGlow(c, glow, 0f, 0f, 58f, 190);
        p.setColor(edge);
        c.drawCircle(0f, 0f, 12f + chargeRatio * 12f, p);
        p.setColor(Color.WHITE);
        c.drawCircle(-4f, -5f, 4f, p);

        if (armorRatio > 0f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(10f);
            p.setColor(0xFF8CA1BB);
            rf.set(-80f, -80f, 80f, 80f);
            c.drawArc(rf, -90f, 360f * armorRatio, false, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (shielded) {
            p.setShader(shieldBubbleGrad);
            c.drawCircle(0f, 0f, 94f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(0xCC80D8FF);
            c.drawCircle(0f, 0f, 92f, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (chargeRatio > 0f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f + chargeRatio * 4f);
            p.setColor(edge);
            rf.set(-46f, -46f, 46f, 46f);
            c.drawArc(rf, -90f, 360f * chargeRatio, false, p);
            p.setStyle(Paint.Style.FILL);
        }
        c.restore();
    }

    public void drawEnergyCell(Canvas c, float x, float y, float rotDeg, float scale) {
        drawGlow(c, glowCyan, x, y, 34f * scale, 145);
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg);
        c.scale(scale, scale);
        p.setShader(null);
        p.setColor(0xFF145A76);
        path.reset();
        path.moveTo(0f, -24f);
        path.lineTo(19f, -10f);
        path.lineTo(16f, 14f);
        path.lineTo(0f, 24f);
        path.lineTo(-16f, 14f);
        path.lineTo(-19f, -10f);
        path.close();
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFF80F5FF);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB8FFFF);
        c.drawCircle(0f, 0f, 8f, p);
        p.setColor(Color.WHITE);
        c.drawCircle(-3f, -4f, 3f, p);
        c.restore();
    }

    /**
     * Draw a glowing weapon cache.
     */
    public void drawGiftBox(Canvas c, float x, float y, int color, float time, String badge) {
        float pulse = 1f + 0.08f * (float) Math.sin(time * 8f);
        drawGlow(c, glowWhite, x, y, 36 * pulse, 110);

        c.save();
        c.translate(x, y);
        c.rotate((float) Math.sin(time * 4f) * 8f);
        c.scale(pulse, pulse);

        float s = 20f;
        // Shadow border
        p.setColor(0xFF0A1020);
        rf.set(-s - 2, -s - 2, s + 2, s + 2);
        c.drawRoundRect(rf, 7, 7, p);

        // Colored box body
        p.setColor(color);
        rf.set(-s, -s, s, s);
        c.drawRoundRect(rf, 6, 6, p);

        // Top gloss band
        p.setColor(0x55FFFFFF);
        rf.set(-s + 2, -s + 2, s - 2, -4);
        c.drawRoundRect(rf, 4, 4, p);

        // White metallic ribbon cross
        p.setColor(0xFFF5F7FA);
        c.drawRect(-3.8f, -s, 3.8f, s, p);
        c.drawRect(-s, -3.8f, s, 3.8f, p);

        // Bow loops on top
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(Color.WHITE);
        c.drawCircle(-7, -s - 3, 5, p);
        c.drawCircle(7, -s - 3, 5, p);
        p.setStyle(Paint.Style.FILL);

        // Center crisp badge letter/symbol
        p.setColor(0xFF0A1020);
        c.drawCircle(0, 0, 9.5f, p);
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(12f);
        p.setFakeBoldText(true);
        c.drawText(badge, 0, 4.5f, p);
        p.setFakeBoldText(false);

        c.restore();
    }

    /**
     * Draw shield / nuke / key pickup orbs.
     */
    public void drawPowerOrb(Canvas c, float x, float y, int kind, float time) {
        // kind: 0=shield, 1=nuke missile, 2=golden key, 3=coin star
        float pulse = 1f + 0.08f * (float) Math.sin(time * 9f);
        Bitmap glow = kind == 0 ? glowCyan : (kind == 1 ? glowRed : glowGold);
        drawGlow(c, glow, x, y, 36 * pulse, 150);

        c.save();
        c.translate(x, y);
        c.scale(pulse, pulse);

        int col = kind == 0 ? 0xFF00E5FF : (kind == 1 ? 0xFFFF1744 : 0xFFFFD740);
        p.setColor(0xFF0D1B2A);
        c.drawCircle(0, 0, 20, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(col);
        c.drawCircle(0, 0, 18, p);
        p.setStyle(Paint.Style.FILL);

        if (kind == 0) {
            // Shield icon
            p.setColor(0xFF80F5FF);
            path.reset();
            path.moveTo(0, -11);
            path.lineTo(10, -6);
            path.lineTo(8, 5);
            path.lineTo(0, 12);
            path.lineTo(-8, 5);
            path.lineTo(-10, -6);
            path.close();
            c.drawPath(path, p);
        } else if (kind == 1) {
            // Nuke missile icon
            p.setColor(Color.WHITE);
            path.reset();
            path.moveTo(0, -12);
            path.lineTo(6, -2);
            path.lineTo(6, 7);
            path.lineTo(10, 11);
            path.lineTo(3, 9);
            path.lineTo(-3, 9);
            path.lineTo(-10, 11);
            path.lineTo(-6, 7);
            path.lineTo(-6, -2);
            path.close();
            c.drawPath(path, p);
            p.setColor(0xFFFFD740);
            c.drawCircle(0, -1, 3, p);
        } else {
            // Golden Key / Star
            p.setColor(0xFFFFEA00);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.5f);
            c.drawCircle(-4, -3, 6, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(1, -5, 13, -1, p);
            c.drawRect(7, -1, 10, 6, p);
            c.drawRect(11, -1, 14, 5, p);
        }
        c.restore();
    }

    public void drawPlasmaShard(Canvas c, float x, float y, boolean charged, float time) {
        int color = charged ? 0xFFFF4D79 : 0xFF91D9FF;
        Bitmap glow = charged ? glowRed : glowCyan;
        drawGlow(c, glow, x, y, charged ? 30f : 23f, 150);
        c.save();
        c.translate(x, y);
        c.rotate((charged ? -1f : 1f) * time * 115f);
        p.setShader(null);
        p.setColor(color);
        path.reset();
        path.moveTo(0f, -18f);
        path.lineTo(11f, -4f);
        path.lineTo(8f, 12f);
        path.lineTo(0f, 18f);
        path.lineTo(-8f, 12f);
        path.lineTo(-11f, -4f);
        path.close();
        c.drawPath(path, p);
        p.setColor(Color.WHITE);
        c.drawCircle(-2.5f, -6f, 3f, p);
        c.restore();
    }

    /**
     * Draw craggy spinning 3D space asteroid / meteor.
     */
    public void drawAsteroid(Canvas c, float x, float y, float radius, float rotDeg) {
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg);
        float sc = radius / 38f;
        c.scale(sc, sc);

        // Soft glowing rim behind falling meteor
        p.setShader(rockGrad);
        path.reset();
        path.moveTo(-12, -36);
        path.lineTo(14, -33);
        path.lineTo(35, -16);
        path.lineTo(37, 10);
        path.lineTo(22, 32);
        path.lineTo(-4, 37);
        path.lineTo(-28, 26);
        path.lineTo(-37, 2);
        path.lineTo(-29, -22);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);

        // Craters
        p.setColor(0x88382317);
        c.drawCircle(-10, -8, 9, p);
        c.drawCircle(14, 10, 7, p);
        c.drawCircle(-6, 17, 5, p);
        p.setColor(0x55E2C3A3);
        c.drawCircle(-12, -10, 4, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(0x55FFAB70);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /**
     * Draw orbiting satellite wingman pod with pulsing energy core.
     */
    public void drawSatellite(Canvas c, float x, float y, int weaponColor, float time) {
        drawGlow(c, glowCyan, x, y, 22, 110);
        c.save();
        c.translate(x, y);
        c.rotate(time * 90f);
        p.setColor(0xFFCFD8DC);
        c.drawRect(-14, -3, 14, 3, p);
        p.setColor(0xFF263238);
        c.drawCircle(0, 0, 9.5f, p);
        p.setColor(weaponColor);
        c.drawCircle(0, 0, 5.5f, p);
        c.restore();
    }

    /**
     * Draw a 5-point star (crisp vector shape).
     */
    public void drawStar(Canvas c, float cx, float cy, float outerR, float innerR, int color, boolean outlined) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            float r = (i % 2 == 0) ? outerR : innerR;
            float px = cx + (float) Math.cos(ang) * r;
            float py = cy + (float) Math.sin(ang) * r;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path, p);
        if (outlined) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setColor(0x885D4037);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    public void drawEnergyShard(Canvas c, float x, float y, float rotDeg, float alpha, int color) {
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg);
        p.setShader(null);
        p.setColor(Color.argb(Math.max(0, Math.min(255, (int) (alpha * 220f))),
                Color.red(color), Color.green(color), Color.blue(color)));
        path.reset();
        path.moveTo(0f, -12f);
        path.lineTo(6f, -1f);
        path.lineTo(2f, 10f);
        path.lineTo(-4f, 4f);
        path.close();
        c.drawPath(path, p);
        c.restore();
    }
}
