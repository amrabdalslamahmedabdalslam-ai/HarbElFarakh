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
    private final RadialGradient whiteChickenGrad;
    private final RadialGradient redChickenGrad;
    private final RadialGradient blueChickenGrad;
    private final RadialGradient greenChickenGrad;
    private final RadialGradient goldChickenGrad;
    private final RadialGradient drumstickGrad;
    private final RadialGradient eggWhiteGrad;
    private final RadialGradient eggRedGrad;
    private final RadialGradient rockGrad;
    private final RadialGradient shieldBubbleGrad;
    private final RadialGradient bossShellGrad;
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

        whiteChickenGrad = new RadialGradient(-10, -12, 42,
                new int[]{0xFFFFFFFF, 0xFFF2F5FA, 0xFFCFD8E6, 0xFF96A6BD},
                new float[]{0f, 0.45f, 0.78f, 1f}, Shader.TileMode.CLAMP);
        redChickenGrad = new RadialGradient(-10, -12, 42,
                new int[]{0xFFFFB2A3, 0xFFF44336, 0xFFB71C1C, 0xFF6B0B0B},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        blueChickenGrad = new RadialGradient(-10, -12, 42,
                new int[]{0xFFE1F5FE, 0xFF4FC3F7, 0xFF0277BD, 0xFF013B66},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        greenChickenGrad = new RadialGradient(-10, -12, 42,
                new int[]{0xFFCCFF90, 0xFF00E676, 0xFF008E46, 0xFF004D26},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        goldChickenGrad = new RadialGradient(-10, -12, 42,
                new int[]{0xFFFFFFD8, 0xFFFFD54F, 0xFFFF9800, 0xFF9E4700},
                new float[]{0f, 0.45f, 0.78f, 1f}, Shader.TileMode.CLAMP);

        drumstickGrad = new RadialGradient(-6, -4, 24,
                new int[]{0xFFFFCC70, 0xFFD97724, 0xFF9A3E0A, 0xFF5A2104},
                new float[]{0f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP);
        eggWhiteGrad = new RadialGradient(-4, -6, 20,
                new int[]{0xFFFFFFFF, 0xFFFFF8E8, 0xFFD7CDBE, 0xFF9A9082},
                new float[]{0f, 0.48f, 0.82f, 1f}, Shader.TileMode.CLAMP);
        eggRedGrad = new RadialGradient(-4, -6, 20,
                new int[]{0xFFFFD0B0, 0xFFFF3D3D, 0xFFB00020, 0xFF550010},
                new float[]{0f, 0.42f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        rockGrad = new RadialGradient(-10, -10, 46,
                new int[]{0xFFC5A88F, 0xFF8C6B53, 0xFF543C2D, 0xFF2B1C14},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP);
        shieldBubbleGrad = new RadialGradient(0, 0, 68,
                new int[]{0x0000E5FF, 0x1000E5FF, 0x6600E5FF, 0xCC99F5FF},
                new float[]{0f, 0.60f, 0.86f, 1f}, Shader.TileMode.CLAMP);
        bossShellGrad = new RadialGradient(-14, -18, 62,
                new int[]{0xFFFFFFFF, 0xFFFFF7E6, 0xFFD8CEBF, 0xFF8D8273},
                new float[]{0f, 0.48f, 0.82f, 1f}, Shader.TileMode.CLAMP);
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

    /**
     * Draw expressive Chicken Invaders style 3D space chicken.
     * kind: 0=white, 1=red commander, 2=blue shield, 3=green diver, 4=armored knight, 5=golden bonus
     */
    public void drawChicken(Canvas c, float x, float y, float scale, int kind,
                            float phase, float hpRatio, boolean shielded, boolean hitFlash) {
        drawChicken(c, x, y, scale, kind, phase, hpRatio, shielded, hitFlash, 0f, 0f, false);
    }

    /**
     * Draw expressive Chicken Invaders style 3D space chicken with true Camera 3D
     * perspective tilt, soft cast shadow, rim light, startled eyes, and open screaming beak.
     */
    public void drawChicken(Canvas c, float x, float y, float scale, int kind,
                            float phase, float hpRatio, boolean shielded, boolean hitFlash,
                            float squawkAmt, float recoilTilt, boolean diving) {
        float flapSpeed = squawkAmt > 0.1f ? 22f : 10.5f;
        float flap = (float) Math.sin(phase * flapSpeed);
        float bobY = (float) Math.cos(phase * 5.2f) * 2.8f;
        float wingDeg = flap * (squawkAmt > 0.1f ? 38f : 28f);

        // True 3D facing toward player center + dive lean + hit recoil rock!
        float normX = Math.max(-1f, Math.min(1f, (x - WaveFactory.VW * 0.5f) / (WaveFactory.VW * 0.5f)));
        float rotY = -normX * 22f + recoilTilt * 1.15f;
        float rotX = (diving ? -20f : 6f) + squawkAmt * 22f + (float) Math.sin(phase * 3.1f) * 4f;
        float rotZ = recoilTilt * 0.6f + (float) Math.sin(phase * 2.5f) * 3.5f;
        // Squash-and-stretch punch on bullet hit
        float sx = scale * (1f + squawkAmt * 0.11f);
        float sy = scale * (1f - squawkAmt * 0.08f);

        // Soft 3D cast drop shadow underneath chicken
        p.setShader(null);
        p.setColor(0x46000000);
        rf.set(x - 28f * scale + 6f, y + 18f * scale + bobY, x + 28f * scale + 8f, y + 40f * scale + bobY);
        c.drawOval(rf, p);

        c.save();
        apply3DTilt(c, x, y + bobY, rotX, rotY, rotZ);
        c.scale(sx, sy);

        // Feet tucked beneath plump body (kick frantically when squawking!)
        float kick = squawkAmt * (float) Math.sin(phase * 48f) * 6f;
        p.setShader(null);
        p.setColor(0xFFFF8F00);
        drawFoot(c, -12, 26 + kick);
        drawFoot(c, 12, 26 - kick);

        // Wing colors per type
        int wingOuter = hitFlash ? Color.WHITE : (kind == 1 ? 0xFFD32F2F : (kind == 2 ? 0xFF0288D1 :
                (kind == 3 ? 0xFF00C853 : (kind == 5 ? 0xFFFFB300 : 0xFFECEFF1))));
        int wingTip = hitFlash ? Color.WHITE : (kind == 1 ? 0xFFFFCA28 : (kind == 2 ? 0xFF80D8FF :
                (kind == 3 ? 0xFFB9F6CA : (kind == 5 ? 0xFFFFF59D : 0xFFCFD8DC))));

        // Left & Right layered feathered flapping wings with 3D foreshortening
        drawFeatheredWing(c, -22, -2, -1f, wingDeg, wingOuter, wingTip);
        drawFeatheredWing(c, 22, -2, 1f, wingDeg, wingOuter, wingTip);

        // Plump 3D-shaded chicken body
        if (hitFlash) {
            p.setShader(null);
            p.setColor(Color.WHITE);
        } else {
            switch (kind) {
                case 1: p.setShader(redChickenGrad); break;
                case 2: p.setShader(blueChickenGrad); break;
                case 3: p.setShader(greenChickenGrad); break;
                case 5: p.setShader(goldChickenGrad); break;
                default: p.setShader(whiteChickenGrad); break;
            }
        }
        rf.set(-29, -27, 29, 30);
        c.drawOval(rf, p);
        p.setShader(null);

        // 3D glossy rim light arc (top-left cool space highlight + belly sheen)
        if (!hitFlash) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.8f);
            p.setColor(0x88E3F6FF);
            rf.set(-27, -25, 27, 28);
            c.drawArc(rf, 195, 110, false, p);
            p.setColor(0x44FFCC80);
            c.drawArc(rf, 20, 95, false, p);
            p.setStyle(Paint.Style.FILL);
        }

        // Subtle fluffy chest plumage contour
        p.setColor(hitFlash ? Color.WHITE : 0x48FFFFFF);
        rf.set(-18, -4, 18, 22);
        c.drawOval(rf, p);

        // Scalloped glossy red comb on head
        int combCol = hitFlash ? Color.WHITE : (kind == 2 ? 0xFF00E5FF : (kind == 5 ? 0xFFFFEA00 : 0xFFE51923));
        p.setColor(combCol);
        c.drawCircle(-9, -27, 6.5f, p);
        c.drawCircle(0, -32, 8.5f, p);
        c.drawCircle(9, -27, 6.5f, p);
        p.setColor(0x99FFFFFF);
        c.drawCircle(-2, -35, 3f, p);

        // Armored knight helmet for kind == 4
        if (kind == 4) {
            p.setShader(steelGrad);
            rf.set(-28, -32, 28, -4);
            c.drawArc(rf, 180, 180, true, p);
            p.setShader(null);
            p.setColor(0xFF455A64);
            c.drawRect(-28, -19, 28, -12, p);
            p.setColor(0xFFFFD54F);
            c.drawCircle(-19, -15.5f, 2.2f, p);
            c.drawCircle(0, -15.5f, 2.2f, p);
            c.drawCircle(19, -15.5f, 2.2f, p);
        }

        // Commander golden shoulder epaulets for kind == 1
        if (kind == 1) {
            p.setColor(0xFFFFD54F);
            c.drawOval(-32, -8, -18, 6, p);
            c.drawOval(18, -8, 32, 6, p);
        }

        // Red wattle hanging below beak (swings when squawking!)
        p.setColor(combCol);
        float wattleOff = squawkAmt * 5f;
        rf.set(-5.5f, 6 + wattleOff, 5.5f, 19 + wattleOff);
        c.drawOval(rf, p);

        // Expressive cartoon eyes (wide startled O_O when hit/squawking!)
        boolean shocked = squawkAmt > 0.15f;
        boolean blinking = !shocked && (Math.sin(phase * 1.4f + x * 0.03f) > 0.97f);
        if (blinking) {
            p.setColor(0xFF1A237E);
            p.setStrokeWidth(3f);
            c.drawLine(-16, -9, -5, -9, p);
            c.drawLine(5, -9, 16, -9, p);
        } else {
            float eyeR = shocked ? 9.2f : 7.6f;
            float pupR = shocked ? 2.4f : 3.6f;
            p.setColor(Color.WHITE);
            c.drawCircle(-10.5f, -10.5f, eyeR, p);
            c.drawCircle(10.5f, -10.5f, eyeR, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f);
            p.setColor(0xFF263238);
            c.drawCircle(-10.5f, -10.5f, eyeR, p);
            c.drawCircle(10.5f, -10.5f, eyeR, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(kind == 1 || kind == 3 ? 0xFF3E0000 : 0xFF0A0A14);
            c.drawCircle(-9.5f, -10f, pupR, p);
            c.drawCircle(9.5f, -10f, pupR, p);
            p.setColor(Color.WHITE);
            c.drawCircle(-11.4f, -12.6f, 1.9f, p);
            c.drawCircle(7.6f, -12.6f, 1.9f, p);
        }

        // Fierce slanted eyebrows (raised up when shocked!)
        p.setColor(kind == 2 ? 0xFF01579B : 0xFF263238);
        p.setStrokeWidth(3.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (shocked) {
            c.drawLine(-19, -22, -6, -24, p);
            c.drawLine(19, -22, 6, -24, p);
        } else {
            c.drawLine(-18, -18, -5, -14, p);
            c.drawLine(18, -18, 5, -14, p);
        }

        // Diver goggles for kind == 3
        if (kind == 3) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(0xFFFFEA00);
            c.drawCircle(-10.5f, -10, 9f, p);
            c.drawCircle(10.5f, -10, 9f, p);
            c.drawLine(-2, -10, 2, -10, p);
            p.setStyle(Paint.Style.FILL);
        }

        // Glossy 3D articulated beak — opens WIDE screaming "BWAK!" when hit!
        float openGap = squawkAmt * 11.5f;
        if (openGap > 1.2f) {
            // Dark mouth interior + red tongue
            p.setColor(0xFF4A0810);
            rf.set(-9.5f, -1f, 9.5f, 3.5f + openGap);
            c.drawOval(rf, p);
            p.setColor(0xFFFF5252);
            rf.set(-5f, 2f + openGap * 0.42f, 5f, 3.5f + openGap);
            c.drawOval(rf, p);
            // Lower mandible hinged down
            p.setColor(0xFFF57C00);
            path.reset();
            path.moveTo(-9, 1.5f + openGap * 0.45f);
            path.lineTo(9, 1.5f + openGap * 0.45f);
            path.lineTo(0, 10.5f + openGap);
            path.close();
            c.drawPath(path, p);
        }
        // Upper glossy 3D beak
        p.setColor(0xFFFF9800);
        path.reset();
        path.moveTo(-11, -1 - openGap * 0.25f);
        path.lineTo(11, -1 - openGap * 0.25f);
        path.lineTo(0, 10.5f - openGap * 0.4f);
        path.close();
        c.drawPath(path, p);
        p.setColor(0xFFFFE066);
        path.reset();
        path.moveTo(-9.5f, -1 - openGap * 0.25f);
        path.lineTo(9.5f, -1 - openGap * 0.25f);
        path.lineTo(0, 4.2f - openGap * 0.25f);
        path.close();
        c.drawPath(path, p);

        // Soft outline for razor-sharp separation against nebulae
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(0x55122038);
        rf.set(-29, -27, 29, 30);
        c.drawOval(rf, p);
        p.setStyle(Paint.Style.FILL);

        // Small HP bar above multi-hit chickens once damaged
        if (hpRatio > 0 && hpRatio < 0.99f) {
            float bw = 42f;
            p.setColor(0xAA000000);
            rf.set(-bw * 0.5f, -43, bw * 0.5f, -38);
            c.drawRoundRect(rf, 2.5f, 2.5f, p);
            p.setColor(hpRatio > 0.5f ? 0xFF00E676 : (hpRatio > 0.25f ? 0xFFFFD740 : 0xFFFF1744));
            rf.set(-bw * 0.5f, -43, -bw * 0.5f + bw * hpRatio, -38);
            c.drawRoundRect(rf, 2.5f, 2.5f, p);
        }

        // Frost shield bubble
        if (shielded) {
            c.scale(0.68f, 0.68f);
            p.setShader(shieldBubbleGrad);
            c.drawCircle(0, 0, 68f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(0xCC80D8FF);
            c.drawCircle(0, 0, 66f, p);
            p.setStyle(Paint.Style.FILL);
        }

        c.restore();
    }

    private void drawFeatheredWing(Canvas c, float ox, float oy, float dir, float deg, int outerCol, int tipCol) {
        c.save();
        c.translate(ox, oy);
        c.rotate(dir * deg);
        // Three layered feathers for organic silhouette
        p.setColor(tipCol);
        rf.set(dir < 0 ? -36 : 4, -8, dir < 0 ? -4 : 36, 12);
        c.drawOval(rf, p);
        p.setColor(outerCol);
        rf.set(dir < 0 ? -31 : 1, -13, dir < 0 ? -1 : 31, 6);
        c.drawOval(rf, p);
        p.setColor(tipCol);
        rf.set(dir < 0 ? -24 : 2, 2, dir < 0 ? -2 : 24, 17);
        c.drawOval(rf, p);
        c.restore();
    }

    private void drawFoot(Canvas c, float fx, float fy) {
        p.setStrokeWidth(4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(fx, fy - 4, fx, fy + 8, p);
        c.drawLine(fx, fy + 6, fx - 6, fy + 12, p);
        c.drawLine(fx, fy + 6, fx + 6, fy + 12, p);
        c.drawLine(fx, fy + 6, fx, fy + 13, p);
    }

    /**
     * Draw epic multi-phase Boss Chicken with cracked egg shell or cyber/frost/golden armor.
     */
    public void drawBoss(Canvas c, float x, float y, int bossType, float phase,
                         float shellRatio, boolean bossShield, boolean hitFlash,
                         float laserChargeRatio) {
        drawBoss(c, x, y, bossType, phase, shellRatio, bossShield, hitFlash, laserChargeRatio, 0f, 0f);
    }

    public void drawBoss(Canvas c, float x, float y, int bossType, float phase,
                         float shellRatio, boolean bossShield, boolean hitFlash,
                         float laserChargeRatio, float squawkAmt, float recoilTilt) {
        float sc = 2.85f;
        int kind = bossType == 0 ? 0 : (bossType == 1 ? 1 : (bossType == 2 ? 2 : 5));
        float glowAlpha = 120 + (int) (45 * Math.sin(phase * 5f));

        // Dramatic boss aura behind body
        Bitmap aura = bossType == 1 ? glowRed : (bossType == 2 ? glowCyan : (bossType == 3 ? glowGold : glowOrange));
        drawGlow(c, aura, x, y, 165, (int) glowAlpha);

        // Draw giant 3D boss chicken with open-beak hit reaction
        drawChicken(c, x, y, sc, kind, phase * 0.7f, 1f, bossShield, hitFlash, squawkAmt, recoilTilt, false);

        // Golden crown for Final Rooster / Emperor
        if (bossType == 0 || bossType == 3) {
            c.save();
            c.translate(x, y - 92);
            p.setShader(goldTrimGrad);
            path.reset();
            path.moveTo(-44, 16);
            path.lineTo(-48, -22);
            path.lineTo(-22, 0);
            path.lineTo(0, -34);
            path.lineTo(22, 0);
            path.lineTo(48, -22);
            path.lineTo(44, 16);
            path.close();
            c.drawPath(path, p);
            p.setShader(null);
            p.setColor(0xFFFF1744);
            c.drawCircle(0, -4, 7, p);
            p.setColor(0xFF00E5FF);
            c.drawCircle(-26, 2, 5.5f, p);
            c.drawCircle(26, 2, 5.5f, p);
            c.restore();
        }

        // Laser cannon charging core on Cyborg boss
        if (bossType == 1) {
            float cy = y + 58;
            p.setColor(0xFF263238);
            c.drawCircle(x, cy, 24, p);
            p.setColor(laserChargeRatio > 0.7f ? 0xFFFFFFFF : 0xFFFF0055);
            c.drawCircle(x, cy, 12 + laserChargeRatio * 14f, p);
            if (laserChargeRatio > 0.1f) {
                drawGlow(c, glowRed, x, cy, 45 + laserChargeRatio * 55f, (int) (180 * laserChargeRatio));
            }
        }

        // Giant cracked Eggshell armor overlay when shellRatio > 0
        if (shellRatio > 0f) {
            c.save();
            c.translate(x, y + 4);
            p.setShader(bossShellGrad);
            p.setAlpha(232);
            rf.set(-108, -118, 108, 118);
            c.drawOval(rf, p);
            p.setShader(null);
            p.setAlpha(255);

            // Progressive crack lines as shell weakens
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4.5f);
            p.setColor(0xFF4E4035);
            if (shellRatio < 0.85f) {
                path.reset();
                path.moveTo(-25, -75); path.lineTo(-5, -35); path.lineTo(-22, 0);
                path.lineTo(10, 38); path.lineTo(-8, 72);
                c.drawPath(path, p);
            }
            if (shellRatio < 0.55f) {
                path.reset();
                path.moveTo(45, -60); path.lineTo(18, -22); path.lineTo(42, 18); path.lineTo(12, 55);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(-68, -15); path.lineTo(-22, 0); path.lineTo(18, -22);
                c.drawPath(path, p);
            }
            if (shellRatio < 0.3f) {
                // Fiery inner light peeking through cracks
                p.setColor(0xFFFFD54F);
                p.setStrokeWidth(2.4f);
                c.drawLine(-5, -35, -22, 0, p);
                c.drawLine(18, -22, 42, 18, p);
            }
            p.setStyle(Paint.Style.FILL);
            c.restore();
        }
    }

    /**
     * Draw delicious glossy golden roasted drumstick.
     */
    public void drawDrumstick(Canvas c, float x, float y, float rotDeg, float scale) {
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg);
        c.scale(scale, scale);

        // White bone handle & knuckles
        p.setShader(null);
        p.setColor(0xFFF5F2EC);
        c.drawRoundRect(-4.5f, -26, 4.5f, 4, 3, 3, p);
        c.drawCircle(-5.5f, -26, 5.5f, p);
        c.drawCircle(5.5f, -26, 5.5f, p);
        p.setColor(0xFFD9CFC0);
        c.drawRect(0.5f, -24, 4.2f, 2, p);

        // Glossy roasted meat bulb
        p.setShader(drumstickGrad);
        path.reset();
        path.moveTo(-6, -10);
        path.cubicTo(-19, -4, -18, 22, 0, 25);
        path.cubicTo(18, 22, 19, -4, 6, -10);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);

        // Crisp glistening highlight
        p.setColor(0xAAFFFFFF);
        rf.set(-9, -3, -3, 10);
        c.drawOval(rf, p);

        c.restore();
    }

    /**
     * Draw glossy Chicken Invaders weapon gift box with ribbon bow & pulsing aura.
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

    /**
     * Draw glossy regular white egg or dangerous pulsing red bio-egg.
     */
    public void drawEgg(Canvas c, float x, float y, boolean redExplosive, float time) {
        if (redExplosive) {
            drawGlow(c, glowRed, x, y, 24 + 5 * (float) Math.sin(time * 18f), 140);
        }
        c.save();
        c.translate(x, y);
        p.setShader(redExplosive ? eggRedGrad : eggWhiteGrad);
        path.reset();
        path.moveTo(0, -15);
        path.cubicTo(11, -14, 13, 3, 11, 11);
        path.cubicTo(8, 17, -8, 17, -11, 11);
        path.cubicTo(-13, 3, -11, -14, 0, -15);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);
        p.setColor(0xAAFFFFFF);
        c.drawOval(-5, -9, -1, -2, p);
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

    public void drawFeather(Canvas c, float x, float y, float rotDeg, float alpha, int color) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        if (a <= 4) return;
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg);
        p.setColor(color);
        p.setAlpha(a);
        rf.set(-10, -4, 10, 4);
        c.drawOval(rf, p);
        p.setColor(0xFFFFFFFF);
        p.setAlpha((int) (a * 0.7f));
        c.drawLine(-9, 0, 9, 0, p);
        p.setAlpha(255);
        c.restore();
    }

    /** Glossy parachute canopy swaying above parachuting chickens. */
    public void drawParachute(Canvas c, float x, float y, float phase, int color) {
        float sway = (float) Math.sin(phase * 4.2f) * 8f;
        c.save();
        c.translate(x, y - 48f);
        c.rotate(sway);
        // Cords attached to chicken shoulders
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(0xCCE0F7FA);
        c.drawLine(-28, 0, -14, 34, p);
        c.drawLine(0, 0, 0, 34, p);
        c.drawLine(28, 0, 14, 34, p);
        p.setStyle(Paint.Style.FILL);
        // Striped parachute dome
        rf.set(-34, -28, 34, 24);
        p.setColor(color);
        c.drawArc(rf, 180, 180, true, p);
        p.setColor(0xEEFFFFFF);
        rf.set(-13, -28, 13, 24);
        c.drawArc(rf, 180, 180, true, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0xAA0D1B2A);
        rf.set(-34, -28, 34, 24);
        c.drawArc(rf, 180, 180, true, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** Iconic big golden Whole Roast Chicken pickup (worth 5x food!). */
    public void drawWholeRoast(Canvas c, float x, float y, float rotDeg, float scale) {
        drawGlow(c, glowGold, x, y, 40f * scale, 120);
        c.save();
        c.translate(x, y);
        c.rotate(rotDeg * 0.4f);
        c.scale(scale, scale);

        // Two crossed drumstick bones
        p.setColor(0xFFF5F2EC);
        c.drawRoundRect(-24, 6, -4, 15, 4, 4, p);
        c.drawCircle(-26, 7, 5, p);
        c.drawCircle(-26, 14, 5, p);
        c.drawRoundRect(4, 6, 24, 15, 4, 4, p);
        c.drawCircle(26, 7, 5, p);
        c.drawCircle(26, 14, 5, p);

        // Plump crispy golden roast body
        p.setShader(drumstickGrad);
        rf.set(-24, -18, 24, 18);
        c.drawOval(rf, p);
        p.setShader(null);
        // Glossy highlights
        p.setColor(0xAAFFFFFF);
        rf.set(-14, -12, 4, -4);
        c.drawOval(rf, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x664A1E04);
        rf.set(-24, -18, 24, 18);
        c.drawOval(rf, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** Iconic Chicken Invaders Atomic Powerup (+1 weapon level immediately). */
    public void drawAtomPowerup(Canvas c, float x, float y, float time) {
        float pulse = 1f + 0.08f * (float) Math.sin(time * 10f);
        drawGlow(c, glowCyan, x, y, 38f * pulse, 155);
        c.save();
        c.translate(x, y);
        c.scale(pulse, pulse);
        p.setColor(0xDD0A1D3B);
        c.drawCircle(0, 0, 20f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        rf.set(-18f, -7.5f, 18f, 7.5f);
        for (int i = 0; i < 3; i++) {
            c.save();
            c.rotate(time * 130f + i * 60f);
            p.setColor(i == 0 ? 0xFF00E5FF : (i == 1 ? 0xFFFFEA00 : 0xFFFF40FF));
            c.drawOval(rf, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        c.drawCircle(0, 0, 5.5f, p);
        c.restore();
    }

    /** Classic Chicken Invaders cracked egg splat on bottom screen edge. */
    public void drawEggSplat(Canvas c, float x, float y, float alpha) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        if (a <= 4) return;
        c.save();
        c.translate(x, y);
        p.setColor(0xFFFFF8E8);
        p.setAlpha(a);
        rf.set(-34, -12, 34, 14);
        c.drawOval(rf, p);
        c.drawCircle(-22, -6, 12, p);
        c.drawCircle(24, -4, 10, p);
        p.setColor(0xFFFFC107);
        p.setAlpha(a);
        rf.set(-13, -10, 13, 8);
        c.drawOval(rf, p);
        p.setColor(0xFFFFFFFF);
        p.setAlpha((int) (a * 0.7f));
        c.drawCircle(-4, -5, 3f, p);
        p.setAlpha(255);
        c.restore();
    }
}

