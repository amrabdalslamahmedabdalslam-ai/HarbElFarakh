package com.mygame.space;

import java.util.ArrayList;
import java.util.Random;

/**
 * Builds varied Chicken Invaders formations across 100 levels (10 chapters),
 * each with multiple sub-waves or dramatic multi-phase boss battles.
 */
public class WaveFactory {
    public static final float VW = 720f;
    public static final float VH = 1280f;

    public static class Chicken {
        public float x, y;          // current render position
        public float vx, vy;        // native simulation velocity
        public float homeX, homeY;  // formation anchor position
        public float startX, startY;// fly-in origin
        public float enterT;        // 0..1 entry animation progress
        public float enterDelay;    // staggered swoop-in delay
        public float phase;         // wing & sway animation phase
        public float hp, maxHp;
        public int kind;            // 0=white,1=red,2=blue shield,3=green diver,4=armored,5=gold
        public boolean shielded;
        public float shieldTimer;
        public float hitFlash;      // >0 flashes white
        public float squawkTimer;   // >0 opens beak wide & widens eyes
        public float recoilY;       // upward knockback offset on hit
        public float recoilTilt;    // 3D wobble tilt angle on hit
        public boolean diving;
        public float diveVx, diveVy;
        public float diveCooldown;
    }

    public static class Boss {
        public float x, y;
        public float dir = 1f;
        public float hp, maxHp;
        public float shellHp, shellMax;
        public int type;            // 0=Egg Emperor, 1=Cyborg Laser, 2=Frost Shield, 3=Golden Rooster
        public float phase;
        public float attackTimer;
        public float laserCycle;
        public float shieldTimer;
        public boolean shielded;
        public float hitFlash;
        public float squawkTimer;
        public float recoilY;
        public float recoilTilt;
        public boolean enraged;
        public float entryY;
        public String name;
    }

    public static int getWavesInLevel(int level) {
        if (level % 5 == 0) return 2; // 1 warm-up wave + epic Boss!
        if (level >= 25) return 3;
        return 2;
    }

    public static boolean isBossWave(int level, int waveIdx) {
        return (level % 5 == 0) && (waveIdx == getWavesInLevel(level) - 1);
    }

    public static int getBackgroundIndex(int level) {
        return ((level - 1) / 20) % GameAssets.NUM_BGS;
    }

    public static String getWaveBanner(int level, int waveIdx) {
        if (isBossWave(level, waveIdx)) return "تحذير! زعيم المرحلة";
        int total = getWavesInLevel(level);
        if (waveIdx == total - 1 && total >= 2) return "الموجة الأخيرة!";
        return "الموجة " + (waveIdx + 1) + " / " + total;
    }

    /**
     * Returns formation pattern ID:
     * 0=Marching Grid, 1=V-Squadron, 2=Double Sine Serpent, 3=Spiral Ring,
     * 4=Fortress Diamond, 5=Cross/X, 6=Meteor Gauntlet (few gold + rocks), 7=Twin Escorts
     */
    public static int pickPattern(int level, int waveIdx) {
        if (level == 1 && waveIdx == 0) return 0;
        if (level == 1 && waveIdx == 1) return 1;
        return (level * 3 + waveIdx * 5) % 8;
    }

    public static void populateWave(ArrayList<Chicken> out, int level, int waveIdx, Random rng) {
        out.clear();
        int pattern = pickPattern(level, waveIdx);
        float baseHp = 22f + level * 7.5f + waveIdx * 8f;

        if (pattern == 0) {
            // Classic Marching Grid
            int cols = (level < 4) ? 5 : 6;
            int rows = Math.min(5, 3 + level / 18);
            float spacingX = (cols == 6) ? 94f : 108f;
            float startRowX = VW * 0.5f - (cols - 1) * spacingX * 0.5f;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    float hx = startRowX + c * spacingX;
                    float hy = 195f + r * 84f;
                    int kind = pickKind(r, c, level, rng);
                    float sx = (c < cols / 2) ? -80f : VW + 80f;
                    float sy = 140f + r * 60f;
                    out.add(makeChicken(hx, hy, sx, sy, (r * cols + c) * 0.045f, kind, baseHp, rng));
                }
            }
        } else if (pattern == 1) {
            // Iconic V-Wing Squadron
            int arms = Math.min(5, 3 + level / 16);
            float apexX = VW * 0.5f;
            float apexY = 395f;
            out.add(makeChicken(apexX, apexY, apexX, -100f, 0f, level >= 5 ? 1 : 0, baseHp * 1.4f, rng));
            for (int i = 1; i <= arms; i++) {
                float dx = i * 56f;
                float dy = -i * 52f;
                int kind = (i == arms) ? 3 : ((i % 2 == 0 && level >= 6) ? 2 : 0);
                out.add(makeChicken(apexX - dx, apexY + dy, -90f, 160f + i * 35f, i * 0.08f, kind, baseHp, rng));
                out.add(makeChicken(apexX + dx, apexY + dy, VW + 90f, 160f + i * 35f, i * 0.08f, kind, baseHp, rng));
            }
            // Second inner V row
            for (int i = 0; i < 3; i++) {
                float hx = apexX + (i - 1) * 110f;
                float hy = 215f + Math.abs(i - 1) * 35f;
                out.add(makeChicken(hx, hy, hx, -120f, 0.25f + i * 0.06f, level >= 10 ? 4 : 0, baseHp * 1.15f, rng));
            }
        } else if (pattern == 2) {
            // Double Sine-Wave Serpents
            int perRow = Math.min(8, 6 + level / 20);
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < perRow; i++) {
                    float hx = 80f + i * ((VW - 160f) / Math.max(1, perRow - 1));
                    float hy = 235f + row * 125f;
                    int kind = (row == 0 && level >= 8) ? 2 : (i % 3 == 0 ? 1 : 0);
                    float sx = (row == 0) ? -80f : VW + 80f;
                    out.add(makeChicken(hx, hy, sx, hy, i * 0.09f, kind, baseHp, rng));
                }
            }
            if (level >= 12) {
                for (int i = 0; i < 4; i++) {
                    float hx = 165f + i * 130f;
                    out.add(makeChicken(hx, 445f, hx, -100f, 0.5f + i * 0.06f, 3, baseHp * 0.95f, rng));
                }
            }
        } else if (pattern == 3) {
            // Rotating Cosmic Ring + Center Commander
            int count = Math.min(12, 8 + level / 14);
            float cx = VW * 0.5f, cy = 340f;
            float rx = 215f, ry = 135f;
            for (int i = 0; i < count; i++) {
                double ang = (Math.PI * 2 * i) / count;
                float hx = cx + (float) Math.cos(ang) * rx;
                float hy = cy + (float) Math.sin(ang) * ry;
                int kind = (i % 4 == 0 && level >= 6) ? 1 : (i % 3 == 0 ? 2 : 0);
                out.add(makeChicken(hx, hy, cx, -120f, i * 0.055f, kind, baseHp, rng));
            }
            out.add(makeChicken(cx, cy, cx, -160f, 0.4f, level >= 15 ? 4 : 5, baseHp * 1.9f, rng));
            out.add(makeChicken(cx - 88f, cy, -90f, cy, 0.5f, 3, baseHp * 1.1f, rng));
            out.add(makeChicken(cx + 88f, cy, VW + 90f, cy, 0.5f, 3, baseHp * 1.1f, rng));
        } else if (pattern == 4) {
            // Fortress Diamond
            int[][] layout = {
                    {0, 0, 1, 0, 0},
                    {0, 2, 4, 2, 0},
                    {1, 0, 5, 0, 1},
                    {0, 3, 1, 3, 0},
                    {0, 0, 0, 0, 0}
            };
            for (int r = 0; r < layout.length; r++) {
                for (int c = 0; c < layout[r].length; c++) {
                    if (r == 0 && (c == 0 || c == 4)) continue;
                    if (r == 4 && (c != 2)) continue;
                    if (r == 3 && (c == 0 || c == 4)) continue;
                    float hx = VW * 0.5f + (c - 2) * 105f;
                    float hy = 185f + r * 84f;
                    int kind = layout[r][c];
                    if (level < 6 && kind == 4) kind = 1;
                    out.add(makeChicken(hx, hy, hx, -120f, (r + Math.abs(c - 2)) * 0.07f, kind, baseHp * (kind == 4 ? 1.5f : 1f), rng));
                }
            }
        } else if (pattern == 5) {
            // X-Cross Formation
            float cx = VW * 0.5f, cy = 335f;
            for (int i = -2; i <= 2; i++) {
                float hx1 = cx + i * 95f;
                float hy1 = cy + i * 62f;
                int k = (i == 0) ? 5 : ((Math.abs(i) == 2 && level >= 5) ? 3 : 0);
                out.add(makeChicken(hx1, hy1, hx1, -110f, Math.abs(i) * 0.07f, k, baseHp, rng));
                if (i != 0) {
                    float hx2 = cx + i * 95f;
                    float hy2 = cy - i * 62f;
                    int k2 = (Math.abs(i) == 1 && level >= 7) ? 2 : 1;
                    out.add(makeChicken(hx2, hy2, hx2, -110f, 0.25f + Math.abs(i) * 0.07f, k2, baseHp, rng));
                }
            }
            // Flank guards
            out.add(makeChicken(110f, 225f, -90f, 225f, 0.35f, level >= 8 ? 4 : 1, baseHp * 1.25f, rng));
            out.add(makeChicken(VW - 110f, 225f, VW + 90f, 225f, 0.35f, level >= 8 ? 4 : 1, baseHp * 1.25f, rng));
        } else if (pattern == 6) {
            // Golden Bonus & Diver Ambush (pairs with falling asteroids in GameView!)
            for (int i = 0; i < 6; i++) {
                float hx = 120f + i * 96f;
                float hy = 225f + (i % 2) * 70f;
                int kind = (i == 2 || i == 3) ? 5 : 3;
                out.add(makeChicken(hx, hy, hx, -120f, i * 0.08f, kind, baseHp * 1.1f, rng));
            }
            for (int i = 0; i < 4; i++) {
                float hx = 180f + i * 120f;
                out.add(makeChicken(hx, 395f, i < 2 ? -90f : VW + 90f, 395f, 0.4f + i * 0.06f, 0, baseHp, rng));
            }
        } else {
            // Twin Shield Escorts
            for (int side = -1; side <= 1; side += 2) {
                float cx = VW * 0.5f + side * 175f;
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        float hx = cx + (c - 1) * 78f;
                        float hy = 205f + r * 82f;
                        int kind = (r == 1 && c == 1) ? 1 : (r == 0 && level >= 5 ? 2 : 0);
                        out.add(makeChicken(hx, hy, side < 0 ? -90f : VW + 90f, hy, (r * 3 + c) * 0.05f, kind, baseHp, rng));
                    }
                }
            }
            out.add(makeChicken(VW * 0.5f, 290f, VW * 0.5f, -130f, 0.4f, level >= 10 ? 4 : 5, baseHp * 1.8f, rng));
        }
    }

    public static Boss createBoss(int level) {
        Boss b = new Boss();
        b.x = VW * 0.5f;
        b.y = -180f;
        b.entryY = 235f;
        b.type = (level % 20 == 0) ? 3 : (((level / 5) - 1) % 3);
        b.maxHp = 650f + level * 220f;
        b.hp = b.maxHp;
        if (b.type == 0) {
            b.shellMax = 280f + level * 110f;
            b.shellHp = b.shellMax;
            b.name = "إمبراطور البيضة العملاقة";
        } else if (b.type == 1) {
            b.shellMax = 0f;
            b.shellHp = 0f;
            b.name = "الديك السايبورج القاتل";
        } else if (b.type == 2) {
            b.shellMax = 160f + level * 70f;
            b.shellHp = b.shellMax;
            b.name = "ملكة الدرع الجليدي";
        } else {
            b.shellMax = 350f + level * 130f;
            b.shellHp = b.shellMax;
            b.name = "الديك الذهبي الأسطوري";
        }
        b.dir = 1f;
        b.attackTimer = 1.4f;
        diveReset(b);
        return b;
    }

    private static void diveReset(Boss b) {
        b.laserCycle = 0f;
        b.shieldTimer = 0f;
    }

    private static int pickKind(int row, int col, int level, Random rng) {
        if (row == 0 && level >= 4) {
            if (level >= 15 && col % 2 == 0) return 4;
            return 1;
        }
        if (row == 1 && level >= 7 && rng.nextInt(3) == 0) return 2;
        if (row == 2 && level >= 10 && rng.nextInt(4) == 0) return 3;
        if (rng.nextInt(18) == 0) return 5; // rare golden bonus chicken!
        return 0;
    }

    private static Chicken makeChicken(float hx, float hy, float sx, float sy,
                                       float delay, int kind, float baseHp, Random rng) {
        Chicken ch = new Chicken();
        ch.homeX = hx;
        ch.homeY = hy;
        ch.startX = sx;
        ch.startY = sy;
        ch.x = sx;
        ch.y = sy;
        ch.enterT = 0f;
        ch.enterDelay = delay;
        ch.phase = rng.nextFloat() * 6.28f;
        ch.kind = kind;
        float mult = 1f;
        if (kind == 1) mult = 1.65f;
        else if (kind == 2) mult = 1.45f;
        else if (kind == 3) mult = 1.1f;
        else if (kind == 4) mult = 2.4f;
        else if (kind == 5) mult = 1.3f;
        ch.maxHp = baseHp * mult;
        ch.hp = ch.maxHp;
        ch.shielded = (kind == 2);
        ch.shieldTimer = rng.nextFloat() * 3f;
        ch.diveCooldown = 3.5f + rng.nextFloat() * 5f;
        return ch;
    }
}
