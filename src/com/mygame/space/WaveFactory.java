package com.mygame.space;

import java.util.ArrayList;
import java.util.Random;

/**
 * Exact Chicken Invaders mission structure:
 * 12 named Star-System Missions, each consisting of 10 signature waves
 * culminating in a multi-phase Boss Battle at Wave 10, with Asteroid Storms
 * at Wave 5, Parachute Drops, Dive-Bombers, and 3 difficulty multipliers.
 */
public class WaveFactory {
    public static final float VW = 720f;
    public static final float VH = 1280f;
    public static final int WAVES_PER_MISSION = 10;

    public static final String[] MISSION_NAMES = {
            "المجموعة الشمسية",
            "حزام الكويكبات",
            "سديم أوريون",
            "كوكب المريخ",
            "مدار زحل",
            "المستعر الأحمر",
            "القطاع الزمردي",
            "الثقب الأسود",
            "قلب المجرة",
            "الكسوف الذهبي",
            "ساحة الدمار",
            "عرش الديك الأخير"
    };

    public static final String[] MISSION_SUBTITLES = {
            "الغزو الأول",
            "عاصفة النيازك",
            "الفصيلة الجليدية",
            "كتيبة القادة",
            "فخ البيضة العملاقة",
            "سرب الغواصين",
            "جيش الدروع",
            "فوضى الفضاء",
            "فرسان البيض",
            "حرس الإمبراطور",
            "موجة الأساطير",
            "المواجهة الكبرى"
    };

    // Each mission maps cleanly to one of the 5 painted galaxy backdrops
    public static final int[] MISSION_BG = {0, 1, 0, 1, 4, 1, 2, 3, 3, 4, 3, 4};

    // Boss archetype per mission: 0=Egg Emperor, 1=Cyborg Laser, 2=Frost Shield, 3=Golden Rooster
    public static final int[] MISSION_BOSS = {0, 1, 2, 0, 1, 2, 3, 1, 2, 3, 0, 3};

    public static class Chicken {
        public float x, y;          // current render position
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
        public boolean parachute;   // drifts down under canopy during entry!
        public float telegraphTimer;// >0 glows before laying egg or diving
        public boolean pendingEgg;
        public boolean pendingDive;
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
        public boolean spawnedAdds;
        public float entryY;
        public String name;
    }

    public static String getMissionName(int mission) {
        int idx = Math.max(0, Math.min(MISSION_NAMES.length - 1, mission - 1));
        return MISSION_NAMES[idx];
    }

    public static String getMissionSubtitle(int mission) {
        int idx = Math.max(0, Math.min(MISSION_SUBTITLES.length - 1, mission - 1));
        return MISSION_SUBTITLES[idx];
    }

    public static int getBackgroundIndex(int mission) {
        int idx = Math.max(0, Math.min(MISSION_BG.length - 1, mission - 1));
        return MISSION_BG[idx];
    }

    public static boolean isAsteroidWave(int waveIdx) {
        return waveIdx == 4; // Wave 5 (0-based 4) is always the iconic Asteroid Belt!
    }

    public static boolean isBossWave(int waveIdx) {
        return waveIdx == WAVES_PER_MISSION - 1; // Wave 10 (0-based 9) is always the Boss!
    }

    public static int getAsteroidQuota(int mission, int difficulty) {
        return 14 + mission * 2 + difficulty * 6;
    }

    /**
     * Pattern IDs:
     * 0=Classic Grid, 1=V-Wing Squadron, 2=Double Sine Serpent, 3=Parachute Drop,
     * 4=Asteroid Storm, 5=Rotating Wheel, 6=Fortress Diamond, 7=X-Cross Divers,
     * 8=Twin Shield Escorts, 9=Boss Finale
     */
    public static int getWavePattern(int mission, int waveIdx) {
        if (waveIdx == 4) return 4; // Wave 5 Asteroid Storm
        if (waveIdx == 9) return 9; // Wave 10 Boss
        if (waveIdx == 3) return 3; // Wave 4 Parachute Drop
        if (waveIdx == 8) return 8; // Wave 9 Pre-Boss Elite Escorts
        // Vary earlier waves slightly by mission while preserving iconic CI rhythm
        if (waveIdx == 0) return (mission % 3 == 0) ? 1 : 0;
        if (waveIdx == 1) return (mission % 2 == 0) ? 2 : 1;
        if (waveIdx == 2) return (mission % 3 == 1) ? 5 : 2;
        if (waveIdx == 5) return (mission % 2 == 0) ? 6 : 5;
        if (waveIdx == 6) return 6;
        return 7; // waveIdx == 7: X-Cross Divers
    }

    public static String getWaveNickname(int mission, int waveIdx) {
        switch (getWavePattern(mission, waveIdx)) {
            case 0: return "الشبكة الكلاسيكية";
            case 1: return "تشكيلة حرف V";
            case 2: return "رقصة الثعبان";
            case 3: return "المظليون قادمون!";
            case 4: return "عاصفة الكويكبات!";
            case 5: return "الحلقة الدوارة";
            case 6: return "الحصن الماسي";
            case 7: return "سرب الغواصين!";
            case 8: return "طليعة الزعيم!";
            case 9: return "تحذير! الزعيم النهائي";
            default: return "موجة الغزو";
        }
    }

    public static void populateWave(ArrayList<Chicken> out, int mission, int waveIdx,
                                    float diffHpMult, Random rng) {
        out.clear();
        int pattern = getWavePattern(mission, waveIdx);
        float baseHp = (20f + mission * 18f + waveIdx * 6f) * diffHpMult;

        if (pattern == 0) {
            // Classic Marching Grid (Chicken Invaders Wave 1!)
            int cols = (mission <= 2) ? 5 : 6;
            int rows = Math.min(5, 3 + mission / 4);
            float spacingX = (cols == 6) ? 94f : 108f;
            float startRowX = VW * 0.5f - (cols - 1) * spacingX * 0.5f;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    float hx = startRowX + c * spacingX;
                    float hy = 195f + r * 84f;
                    int kind = pickKind(r, c, mission, rng);
                    float sx = (c < cols / 2) ? -80f : VW + 80f;
                    float sy = 150f + r * 55f;
                    out.add(makeChicken(hx, hy, sx, sy, (r * cols + c) * 0.042f, kind, baseHp, false, rng));
                }
            }
        } else if (pattern == 1) {
            // Iconic V-Wing Squadron
            int arms = Math.min(5, 3 + mission / 4);
            float apexX = VW * 0.5f;
            float apexY = 395f;
            out.add(makeChicken(apexX, apexY, apexX, -110f, 0f, mission >= 2 ? 1 : 0, baseHp * 1.45f, false, rng));
            for (int i = 1; i <= arms; i++) {
                float dx = i * 56f;
                float dy = -i * 52f;
                int kind = (i == arms) ? 3 : ((i % 2 == 0 && mission >= 3) ? 2 : 0);
                out.add(makeChicken(apexX - dx, apexY + dy, -90f, 160f + i * 35f, i * 0.075f, kind, baseHp, false, rng));
                out.add(makeChicken(apexX + dx, apexY + dy, VW + 90f, 160f + i * 35f, i * 0.075f, kind, baseHp, false, rng));
            }
            for (int i = 0; i < 3; i++) {
                float hx = apexX + (i - 1) * 112f;
                float hy = 215f + Math.abs(i - 1) * 32f;
                out.add(makeChicken(hx, hy, hx, -120f, 0.25f + i * 0.06f, mission >= 4 ? 4 : 5, baseHp * 1.25f, false, rng));
            }
        } else if (pattern == 2) {
            // Double Sine-Wave Serpents
            int perRow = Math.min(8, 6 + mission / 5);
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < perRow; i++) {
                    float hx = 78f + i * ((VW - 156f) / Math.max(1, perRow - 1));
                    float hy = 235f + row * 125f;
                    int kind = (row == 0 && mission >= 3) ? 2 : (i % 3 == 0 ? 1 : 0);
                    float sx = (row == 0) ? -80f : VW + 80f;
                    out.add(makeChicken(hx, hy, sx, hy, i * 0.085f, kind, baseHp, false, rng));
                }
            }
            if (mission >= 4) {
                for (int i = 0; i < 4; i++) {
                    float hx = 165f + i * 130f;
                    out.add(makeChicken(hx, 445f, hx, -110f, 0.45f + i * 0.06f, 3, baseHp, false, rng));
                }
            }
        } else if (pattern == 3) {
            // Iconic Parachute Drop Wave! Chickens float down on glowing canopies
            int cols = 5;
            int rows = Math.min(4, 2 + (mission + 1) / 4);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    float hx = 110f + c * 125f;
                    float hy = 215f + r * 95f;
                    int kind = (r == 0 && c == 2) ? 5 : ((r == 0 && mission >= 3) ? 1 : (c % 2 == 1 && mission >= 5 ? 4 : 0));
                    float driftX = hx + (rng.nextFloat() - 0.5f) * 90f;
                    out.add(makeChicken(hx, hy, driftX, -150f - r * 70f, c * 0.14f + r * 0.28f, kind, baseHp, true, rng));
                }
            }
        } else if (pattern == 4) {
            // Wave 5: Asteroid Storm escort — just 2 juicy Golden Bonus Chickens flying across!
            out.add(makeChicken(210f, 220f, -90f, 220f, 0.4f, 5, baseHp * 1.4f, false, rng));
            out.add(makeChicken(VW - 210f, 260f, VW + 90f, 260f, 1.0f, 5, baseHp * 1.4f, false, rng));
        } else if (pattern == 5) {
            // Rotating Cosmic Egg-Wheel
            int count = Math.min(12, 8 + mission / 3);
            float cx = VW * 0.5f, cy = 345f;
            float rx = 215f, ry = 135f;
            for (int i = 0; i < count; i++) {
                double ang = (Math.PI * 2 * i) / count;
                float hx = cx + (float) Math.cos(ang) * rx;
                float hy = cy + (float) Math.sin(ang) * ry;
                int kind = (i % 4 == 0) ? 1 : (i % 3 == 0 && mission >= 2 ? 2 : 0);
                out.add(makeChicken(hx, hy, cx, -120f, i * 0.05f, kind, baseHp, false, rng));
            }
            out.add(makeChicken(cx, cy, cx, -160f, 0.35f, mission >= 5 ? 4 : 5, baseHp * 2.0f, false, rng));
            out.add(makeChicken(cx - 90f, cy, -90f, cy, 0.45f, 3, baseHp * 1.15f, false, rng));
            out.add(makeChicken(cx + 90f, cy, VW + 90f, cy, 0.45f, 3, baseHp * 1.15f, false, rng));
        } else if (pattern == 6) {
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
                    if (r == 0 && c != 2) continue;
                    if (r == 4 && c != 2) continue;
                    if (r == 3 && (c == 0 || c == 4)) continue;
                    float hx = VW * 0.5f + (c - 2) * 105f;
                    float hy = 185f + r * 84f;
                    int kind = layout[r][c];
                    if (mission < 2 && kind == 4) kind = 1;
                    out.add(makeChicken(hx, hy, hx, -120f, (r + Math.abs(c - 2)) * 0.065f, kind, baseHp, false, rng));
                }
            }
        } else if (pattern == 7) {
            // X-Cross Dive-Bomber Ambush
            float cx = VW * 0.5f, cy = 335f;
            for (int i = -2; i <= 2; i++) {
                float hx1 = cx + i * 96f;
                float hy1 = cy + i * 62f;
                int k = (i == 0) ? 5 : 3;
                out.add(makeChicken(hx1, hy1, hx1, -110f, Math.abs(i) * 0.065f, k, baseHp * 1.05f, false, rng));
                if (i != 0) {
                    float hx2 = cx + i * 96f;
                    float hy2 = cy - i * 62f;
                    int k2 = (Math.abs(i) == 1 && mission >= 3) ? 2 : 1;
                    out.add(makeChicken(hx2, hy2, hx2, -110f, 0.25f + Math.abs(i) * 0.065f, k2, baseHp * 1.05f, false, rng));
                }
            }
            out.add(makeChicken(105f, 225f, -90f, 225f, 0.35f, mission >= 4 ? 4 : 1, baseHp * 1.3f, false, rng));
            out.add(makeChicken(VW - 105f, 225f, VW + 90f, 225f, 0.35f, mission >= 4 ? 4 : 1, baseHp * 1.3f, false, rng));
        } else if (pattern == 8) {
            // Wave 9: Pre-Boss Elite Twin Shield Escorts + Golden Prize
            for (int side = -1; side <= 1; side += 2) {
                float cx = VW * 0.5f + side * 178f;
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        float hx = cx + (c - 1) * 78f;
                        float hy = 205f + r * 84f;
                        int kind = (r == 1 && c == 1) ? 4 : (r == 0 ? 2 : (r == 2 ? 3 : 1));
                        if (mission < 2 && kind == 4) kind = 1;
                        out.add(makeChicken(hx, hy, side < 0 ? -90f : VW + 90f, hy, (r * 3 + c) * 0.05f, kind, baseHp * 1.15f, false, rng));
                    }
                }
            }
            out.add(makeChicken(VW * 0.5f, 285f, VW * 0.5f, -150f, 0.45f, 5, baseHp * 1.85f, true, rng));
        }
    }

    public static Boss createBoss(int mission, float diffHpMult) {
        Boss b = new Boss();
        int idx = Math.max(0, Math.min(MISSION_BOSS.length - 1, mission - 1));
        b.x = VW * 0.5f;
        b.y = -180f;
        b.entryY = 235f;
        b.type = MISSION_BOSS[idx];
        b.maxHp = (850f + mission * 580f) * diffHpMult;
        b.hp = b.maxHp;
        if (b.type == 0) {
            b.shellMax = (340f + mission * 240f) * diffHpMult;
            b.shellHp = b.shellMax;
            b.name = "إمبراطور البيضة العملاقة";
        } else if (b.type == 1) {
            b.shellMax = 0f;
            b.shellHp = 0f;
            b.name = "الديك السايبورج القاتل";
        } else if (b.type == 2) {
            b.shellMax = (220f + mission * 160f) * diffHpMult;
            b.shellHp = b.shellMax;
            b.name = "ملكة الدرع الجليدي";
        } else {
            b.shellMax = (420f + mission * 300f) * diffHpMult;
            b.shellHp = b.shellMax;
            b.name = "الديك الذهبي الأسطوري";
        }
        b.dir = 1f;
        b.attackTimer = 1.3f;
        b.laserCycle = 0f;
        b.shieldTimer = 0f;
        b.spawnedAdds = false;
        return b;
    }

    /** Spawn parachute reinforcement chicks when a Boss becomes enraged! */
    public static void spawnBossReinforcements(ArrayList<Chicken> out, int mission, float diffHpMult, Random rng) {
        float hp = (25f + mission * 16f) * diffHpMult;
        for (int i = 0; i < 4; i++) {
            float hx = 140f + i * 146f;
            float hy = 385f;
            int kind = (i == 1 || i == 2) ? 3 : 0;
            out.add(makeChicken(hx, hy, hx, -130f - i * 40f, i * 0.15f, kind, hp, true, rng));
        }
    }

    private static int pickKind(int row, int col, int mission, Random rng) {
        if (row == 0 && mission >= 2) {
            if (mission >= 5 && col % 2 == 0) return 4;
            return 1;
        }
        if (row == 1 && mission >= 3 && rng.nextInt(3) == 0) return 2;
        if (row == 2 && mission >= 4 && rng.nextInt(4) == 0) return 3;
        if (rng.nextInt(15) == 0) return 5;
        return 0;
    }

    private static Chicken makeChicken(float hx, float hy, float sx, float sy,
                                       float delay, int kind, float baseHp,
                                       boolean parachute, Random rng) {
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
        ch.parachute = parachute;
        float mult = 1f;
        if (kind == 1) mult = 1.65f;
        else if (kind == 2) mult = 1.45f;
        else if (kind == 3) mult = 1.15f;
        else if (kind == 4) mult = 2.4f;
        else if (kind == 5) mult = 1.35f;
        ch.maxHp = baseHp * mult;
        ch.hp = ch.maxHp;
        ch.shielded = (kind == 2);
        ch.shieldTimer = rng.nextFloat() * 3f;
        ch.diveCooldown = 3.2f + rng.nextFloat() * 4.5f;
        return ch;
    }
}
