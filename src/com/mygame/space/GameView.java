package com.mygame.space;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/**
 * Chicken Invaders style 60 FPS arcade engine:
 * 12 named Star-System Missions x 10 waves each, 3 difficulty tiers,
 * parachute drops, egg splats, whole roast pickups, atomic powerups,
 * safe respawn shockwaves, overheat steam puffs, 3D spatial hit squawks,
 * and end-of-mission 3-medal debrief.
 */
public class GameView extends View {
    public static final float VW = WaveFactory.VW; // 720
    public static final float VH = WaveFactory.VH; // 1280

    private static final int STATE_MENU = 0;
    private static final int STATE_PLAYING = 1;
    private static final int STATE_SHOP = 2;
    private static final int STATE_MISSIONS = 3;
    private static final int STATE_PAUSED = 4;
    private static final int STATE_WIN = 5;
    private static final int STATE_OVER = 6;

    private static final String RELEASES_URL =
            "https://github.com/amrabdalslamahmedabdalslam-ai/HarbElFarakh/releases/latest";

    private final SaveData save;
    private final SoundManager sound;
    private final GameAssets assets;
    private final Random rng = new Random();

    // Virtual-to-screen transform
    private float viewScale = 1f;
    private float offsetX = 0f;
    private float offsetY = 0f;
    private float bgScrollY = 0f;

    // Loop timing
    private long lastNano = 0L;
    private float time = 0f;
    private boolean running = true;

    // Screen state
    private int state = STATE_MENU;
    private int missionPage = 0;  // 0..1 (6 missions per page)
    private int shopTab = 0;      // 0=ships, 1=weapons, 2=gear
    private int shopSubPage = 0;  // 0..1

    // Current Mission Run State
    private int curMission = 1;   // 1..12
    private int curWave = 0;      // 0..9 (10 waves per mission!)
    private int score = 0;
    private int nextExtraLifeScore = 25000;
    private int runCoins = 0;
    private int runKills = 0;
    private int runFood = 0;
    private int maxCombo = 0;
    private int lives = 3;
    private int hitsTaken = 0;
    private int combo = 0;
    private float comboTimer = 0f;
    private float shieldTimer = 0f;
    private float playerHitFlash = 0f;
    private float dmgVignette = 0f;
    private float nukeFlash = 0f;
    private float shakeMag = 0f;
    private float warpTimer = 0f;
    private float bannerTimer = 0f;
    private String bannerLine1 = "";
    private String bannerLine2 = "";
    private String bannerLine3 = "";
    private boolean bannerDanger = false;
    private float waveClearDelay = 0f;
    private float resultAnim = 0f;
    private int earnedMedals = 0;
    private boolean medalClear = false, medalFood = false, medalFlawless = false;
    private boolean newHighScore = false;
    private int rocksRemaining = 0;
    private float steamTimer = 0f;

    // Player state
    private float px = VW * 0.5f, py = VH - 205f;
    private float targetPx = VW * 0.5f, targetPy = VH - 205f;
    private float bankAngle = 0f;
    private float fireTimer = 0f;
    private float heat = 0f;
    private boolean overheated = false;
    private float bossLaserHitCd = 0f;
    private float eggSpawnTimer = 1.5f;
    private float rockSpawnTimer = 0.8f;
    private float satFireTimer = 0f;
    private int draggingPointerId = -1;
    private float dragStartX = 0f, dragStartY = 0f;
    private float dragShipStartX = 0f, dragShipStartY = 0f;

    // Active entities
    private static class Bullet {
        float x, y, vx, vy, dmg, rot;
        int wep, pierceLeft;
        boolean fromSat;
    }
    private static class Egg {
        float x, y, vx, vy;
        boolean red;
    }
    private static class EggSplat {
        float x, y, life, maxLife;
    }
    private static class Pickup {
        float x, y, vx, vy, rot;
        int kind;    // 0=drumstick, 1=weapon gift, 2=shield, 3=nuke, 4=key, 5=whole roast, 6=atom +1 lvl
        int wepIdx;
    }
    private static class Rock {
        float x, y, vx, vy, radius, rot, rotSpeed, hp;
    }
    private static class Particle {
        float x, y, vx, vy, life, maxLife, size, rot, rotSpd;
        int color, kind; // 0=spark, 1=feather, 2=ring, 3=steam
    }
    private static class LightningArc {
        float x1, y1, x2, y2, life;
        int color;
    }
    private static class FloatingText {
        float x, y, vy, life, maxLife, size;
        int color;
        String text;
    }
    private static class Star {
        float x, y, z, prevX, prevY;
    }

    private final ArrayList<WaveFactory.Chicken> chickens = new ArrayList<>();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Egg> eggs = new ArrayList<>();
    private final ArrayList<EggSplat> splats = new ArrayList<>();
    private final ArrayList<Pickup> pickups = new ArrayList<>();
    private final ArrayList<Rock> rocks = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<LightningArc> arcs = new ArrayList<>();
    private final ArrayList<FloatingText> texts = new ArrayList<>();
    private final ArrayList<Star> stars = new ArrayList<>();
    private WaveFactory.Boss boss = null;

    // Reusable drawing primitives
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private final LinearGradient goldBtnGrad, greenBtnGrad, blueBtnGrad, redBtnGrad, panelGrad;

    public GameView(Context ctx, SaveData save, SoundManager sound) {
        super(ctx);
        this.save = save;
        this.sound = sound;
        this.assets = new GameAssets(ctx);
        setLayerType(LAYER_TYPE_HARDWARE, null);

        goldBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFFFFE066, 0xFFFF9800, Shader.TileMode.CLAMP);
        greenBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFF00E676, 0xFF00A152, Shader.TileMode.CLAMP);
        blueBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFF40C4FF, 0xFF0277BD, Shader.TileMode.CLAMP);
        redBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFFFF5252, 0xFFC62828, Shader.TileMode.CLAMP);
        panelGrad = new LinearGradient(0, 0, 0, 560, 0xE6111C3D, 0xE60A1026, Shader.TileMode.CLAMP);

        for (int i = 0; i < 85; i++) {
            Star s = new Star();
            resetStar(s, true);
            stars.add(s);
        }
        missionPage = (save.getHighestUnlockedMission() - 1) / 6;
        sound.playMenuMusic();
        lastNano = System.nanoTime();
        postOnAnimation(frameTick);
    }

    private final Runnable frameTick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long now = System.nanoTime();
            float dt = (now - lastNano) / 1_000_000_000f;
            lastNano = now;
            if (dt < 0f) dt = 0.016f;
            if (dt > 0.05f) dt = 0.05f;
            update(dt);
            invalidate();
            postOnAnimation(this);
        }
    };

    public void pauseLoop() {
        running = false;
        removeCallbacks(frameTick);
        if (state == STATE_PLAYING) state = STATE_PAUSED;
    }

    public void resumeLoop() {
        if (!running) {
            running = true;
            lastNano = System.nanoTime();
            postOnAnimation(frameTick);
        }
    }

    private void resetStar(Star s, boolean randomZ) {
        s.x = (rng.nextFloat() - 0.5f) * 1600f;
        s.y = (rng.nextFloat() - 0.5f) * 2400f;
        s.z = randomZ ? (rng.nextFloat() * 980f + 20f) : 1000f;
        s.prevX = VW * 0.5f + (s.x / s.z) * 420f;
        s.prevY = VH * 0.5f + (s.y / s.z) * 420f;
    }

    private int getPlanePower(int idx) {
        return GameAssets.PLANE_PWR[idx] + (save.planeUpgrades[idx] - 1) * (16 + idx * 6);
    }

    private void startMission(int mission) {
        curMission = Math.max(1, Math.min(SaveData.NUM_MISSIONS, mission));
        curWave = 0;
        score = 0;
        nextExtraLifeScore = 25000;
        runCoins = 0;
        runKills = 0;
        runFood = 0;
        maxCombo = 0;
        hitsTaken = 0;
        combo = 0;
        comboTimer = 0f;
        lives = GameAssets.PLANE_LIVES[save.selPlane];
        shieldTimer = 2.6f;
        playerHitFlash = 0f;
        dmgVignette = 0f;
        nukeFlash = 0f;
        shakeMag = 0f;
        heat = 0f;
        overheated = false;
        fireTimer = 0f;
        satFireTimer = 0f;
        bossLaserHitCd = 0f;
        eggSpawnTimer = 1.6f;
        rockSpawnTimer = 0.7f;
        newHighScore = false;

        px = VW * 0.5f;
        py = VH - 205f;
        targetPx = px;
        targetPy = py;
        bankAngle = 0f;
        draggingPointerId = -1;

        bullets.clear();
        eggs.clear();
        splats.clear();
        pickups.clear();
        rocks.clear();
        particles.clear();
        arcs.clear();
        texts.clear();
        chickens.clear();
        boss = null;

        state = STATE_PLAYING;
        beginWave(0);
    }

    private void beginWave(int waveIdx) {
        curWave = waveIdx;
        if (waveIdx + 1 > save.missionBestWave[curMission]) {
            save.missionBestWave[curMission] = waveIdx + 1;
            save.save();
        }
        warpTimer = 0.9f;
        waveClearDelay = 0f;
        boolean isBoss = WaveFactory.isBossWave(waveIdx);
        boolean isRocks = WaveFactory.isAsteroidWave(waveIdx);
        bannerDanger = isBoss || isRocks;
        bannerLine1 = "المهمة " + curMission + ": " + WaveFactory.getMissionName(curMission);
        bannerLine2 = isBoss ? "الموجة 10 / 10" : ("الموجة " + (waveIdx + 1) + " / 10");
        bannerLine3 = WaveFactory.getWaveNickname(curMission, waveIdx);
        bannerTimer = isBoss ? 2.6f : 1.95f;
        eggs.clear();
        rocks.clear();

        float diffHp = save.getDifficultyHpMult();
        if (isRocks) {
            rocksRemaining = WaveFactory.getAsteroidQuota(curMission, save.difficulty);
            rockSpawnTimer = 0.7f;
            WaveFactory.populateWave(chickens, curMission, waveIdx, diffHp, rng);
            boss = null;
            sound.playLevelMusic(curMission, false);
        } else if (isBoss) {
            rocksRemaining = 0;
            chickens.clear();
            boss = WaveFactory.createBoss(curMission, diffHp);
            sound.playLevelMusic(curMission, true);
            sound.vibrate(120);
            sound.playCluck3D(VW * 0.5f, 200f, 2.8f);
        } else {
            rocksRemaining = 0;
            boss = null;
            WaveFactory.populateWave(chickens, curMission, waveIdx, diffHp, rng);
            sound.playLevelMusic(curMission, false);
        }
    }

    private void triggerNuke() {
        if (state != STATE_PLAYING || save.nukes <= 0) return;
        save.nukes--;
        save.save();
        nukeFlash = 1.0f;
        shakeMag = 32f;
        sound.playNuke();
        spawnRing(px, py, 0xFFFFFFFF, 560f, 0.55f);
        spawnRing(VW * 0.5f, VH * 0.45f, 0xFFFFD740, 480f, 0.65f);

        eggs.clear();
        rocks.clear();
        if (WaveFactory.isAsteroidWave(curWave)) {
            rocksRemaining = 0;
        }
        for (WaveFactory.Chicken ch : chickens) {
            killChickenRewards(ch, false);
            spawnExplosion(ch.x, ch.y, 0xFFFFD54F, 8, ch.kind == 1 ? 0xFFF44336 : Color.WHITE);
        }
        chickens.clear();

        if (boss != null) {
            float dmg = getPlanePower(save.selPlane) * 26f + 480f;
            if (boss.shellHp > 0f) {
                boss.shellHp = 0f;
                spawnExplosion(boss.x, boss.y, 0xFFFFF8E1, 28, Color.WHITE);
                spawnText(boss.x, boss.y - 60f, "انكسرت القشرة!", 0xFFFFD740, 34f);
            } else {
                boss.hp -= dmg;
                boss.hitFlash = 0.25f;
                boss.squawkTimer = 0.35f;
                spawnExplosion(boss.x, boss.y, 0xFFFF5252, 34, 0xFFFFD54F);
            }
            if (boss.hp <= 0f) handleBossDefeated();
        }
    }

    private void update(float dt) {
        time += dt;
        float starSpeed = (state == STATE_PLAYING ? 290f : 130f) + (warpTimer > 0f ? 1150f : 0f);
        bgScrollY += (state == STATE_PLAYING ? 52f : 26f) * dt + (warpTimer > 0f ? 220f * dt : 0f);

        for (Star s : stars) {
            s.prevX = VW * 0.5f + (s.x / s.z) * 420f;
            s.prevY = VH * 0.5f + (s.y / s.z) * 420f;
            s.z -= starSpeed * dt;
            if (s.z <= 12f) resetStar(s, false);
        }

        if (warpTimer > 0f) warpTimer = Math.max(0f, warpTimer - dt);
        if (bannerTimer > 0f) bannerTimer = Math.max(0f, bannerTimer - dt);
        if (nukeFlash > 0f) nukeFlash = Math.max(0f, nukeFlash - dt * 1.65f);
        if (dmgVignette > 0f) dmgVignette = Math.max(0f, dmgVignette - dt * 1.8f);
        if (shakeMag > 0f) {
            shakeMag *= (float) Math.pow(0.04, dt);
            if (shakeMag < 0.8f) shakeMag = 0f;
        }

        if (state == STATE_MENU) {
            px = VW * 0.5f + (float) Math.sin(time * 0.9f) * 145f;
            py = VH - 255f + (float) Math.cos(time * 1.4f) * 18f;
            bankAngle = (float) Math.cos(time * 0.9f) * 18f;
            return;
        }
        if (state == STATE_WIN || state == STATE_OVER) {
            resultAnim = Math.min(2.6f, resultAnim + dt * 2.2f);
            updateParticles(dt);
            updateTexts(dt);
            return;
        }
        if (state != STATE_PLAYING) return;

        // Smooth ship movement & 3D banking roll
        float prevX = px;
        float lerp = 1f - (float) Math.exp(-22f * dt);
        px += (targetPx - px) * lerp;
        py += (targetPy - py) * lerp;
        px = Math.max(52f, Math.min(VW - 52f, px));
        py = Math.max(360f, Math.min(VH - 95f, py));
        float velX = (px - prevX) / Math.max(0.001f, dt);
        float desiredBank = Math.max(-28f, Math.min(28f, velX * 0.045f));
        bankAngle += (desiredBank - bankAngle) * (1f - (float) Math.exp(-14f * dt));

        if (shieldTimer > 0f) shieldTimer = Math.max(0f, shieldTimer - dt);
        if (playerHitFlash > 0f) playerHitFlash = Math.max(0f, playerHitFlash - dt);
        if (bossLaserHitCd > 0f) bossLaserHitCd = Math.max(0f, bossLaserHitCd - dt);
        if (comboTimer > 0f) {
            comboTimer -= dt;
            if (comboTimer <= 0f) combo = 0;
        }

        // Overheat gauge + steam puffs warning!
        int wep = save.activeWeapon;
        int wepLvl = save.weaponLevels[wep];
        float coolRate = overheated ? 34f : 13.5f;
        heat = Math.max(0f, heat - coolRate * dt);
        if (overheated && heat <= 18f) {
            overheated = false;
            spawnText(px, py - 84f, "جاهز!", 0xFF00E676, 26f);
        }
        if (heat > 74f || overheated) {
            steamTimer -= dt;
            if (steamTimer <= 0f && particles.size() < 260) {
                steamTimer = overheated ? 0.06f : 0.14f;
                Particle st = new Particle();
                st.x = px + (rng.nextBoolean() ? -28f : 28f);
                st.y = py - 8f;
                st.vx = (rng.nextFloat() - 0.5f) * 60f;
                st.vy = -80f - rng.nextFloat() * 55f;
                st.maxLife = 0.45f; st.life = st.maxLife;
                st.size = overheated ? 10f : 6.5f;
                st.color = overheated ? 0xFFFFCDD2 : 0xFFE3F2FD;
                st.kind = 3;
                particles.add(st);
            }
        }

        fireTimer -= dt;
        if (!overheated && fireTimer <= 0f && bannerTimer < 1.35f) {
            fireWeapon(wep, wepLvl);
            fireTimer = WeaponSystem.getFireInterval(wep, wepLvl, save.selPlane);
            heat += WeaponSystem.getHeatGain(wep, wepLvl, save.planeUpgrades[save.selPlane]);
            if (heat >= 100f) {
                heat = 100f;
                overheated = true;
                spawnText(px, py - 88f, "سخونة زائدة!", 0xFFFF5252, 28f);
                sound.playEgg3D(px, py);
            }
        }

        // Orbiting satellite wingmen fire
        if (save.satellites > 0) {
            satFireTimer -= dt;
            if (satFireTimer <= 0f && !overheated) {
                satFireTimer = 0.28f;
                for (int s = 0; s < save.satellites; s++) {
                    float[] sp = getSatPos(s);
                    Bullet sb = new Bullet();
                    sb.x = sp[0]; sb.y = sp[1] - 10f;
                    sb.vx = 0f; sb.vy = -1250f;
                    sb.dmg = getPlanePower(save.selPlane) * 0.52f;
                    sb.wep = wep;
                    sb.fromSat = true;
                    bullets.add(sb);
                }
            }
        }

        updateBullets(dt);
        updateRocks(dt);
        updateChickens(dt);
        updateBoss(dt);
        updateEggs(dt);
        updateSplats(dt);
        updatePickups(dt);
        updateParticles(dt);
        updateArcs(dt);
        updateTexts(dt);

        // Score-milestone extra life (classic Chicken Invaders!)
        if (score >= nextExtraLifeScore) {
            nextExtraLifeScore += 25000;
            if (lives < 9) {
                lives++;
                spawnText(px, py - 105f, "♥ حياة إضافية!", 0xFF00E676, 32f);
                spawnRing(px, py, 0xFF00E676, 130f, 0.5f);
                sound.playWin();
            } else {
                addCoins(120);
                spawnText(px, py - 105f, "+120$ مكافأة!", 0xFFFFD740, 30f);
            }
        }

        // Wave completion check
        boolean isRockWave = WaveFactory.isAsteroidWave(curWave);
        boolean waveCleared = isRockWave
                ? (rocksRemaining <= 0 && rocks.isEmpty() && chickens.isEmpty())
                : (boss == null && chickens.isEmpty());

        if (waveCleared && state == STATE_PLAYING) {
            waveClearDelay += dt;
            if (waveClearDelay >= 0.85f) {
                if (curWave + 1 < WaveFactory.WAVES_PER_MISSION) {
                    beginWave(curWave + 1);
                } else {
                    finishMissionVictory();
                }
            }
        }
    }

    private float[] getSatPos(int idx) {
        float ang = time * 2.4f + idx * (float) (Math.PI * 2.0 / Math.max(1, save.satellites));
        float rx = 74f + (idx >= 2 ? 18f : 0f);
        return new float[]{px + (float) Math.cos(ang) * rx, py + 8f + (float) Math.sin(ang) * 22f};
    }

    private void fireWeapon(int wep, int wepLvl) {
        int count = WeaponSystem.getBulletCount(wep, wepLvl, GameAssets.PLANE_SHOTS[save.selPlane]);
        float dmg = WeaponSystem.getDamage(wep, wepLvl, getPlanePower(save.selPlane)) / (1f + (count - 1) * 0.14f);
        float speed = WeaponSystem.SPEED[wep];
        boolean pierce = WeaponSystem.isPiercing(wep);

        for (int i = 0; i < count; i++) {
            float spread = i - (count - 1) * 0.5f;
            Bullet b = new Bullet();
            float spreadPx = (wep == 7) ? 14f : (wep == 8 ? 22f : 18f);
            b.x = px + spread * spreadPx;
            b.y = py - 56f + Math.abs(spread) * 6f;
            if (wep == 0 || wep == 7) b.vx = spread * (wep == 7 ? 110f : 65f);
            else if (wep == 5) b.vx = spread * 95f;
            else if (wep == 6) b.vx = spread * 35f;
            else b.vx = spread * 28f;
            b.vy = -speed;
            b.dmg = dmg;
            b.wep = wep;
            b.pierceLeft = pierce ? 2 : 0;
            b.rot = (wep == 9) ? rng.nextFloat() * 360f : 0f;
            bullets.add(b);
        }
        sound.playLaser3D(wep, px);
    }

    private void updateBullets(float dt) {
        for (Iterator<Bullet> it = bullets.iterator(); it.hasNext(); ) {
            Bullet b = it.next();
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.wep == 5) b.x += (float) Math.sin(time * 22f + b.y * 0.03f) * 90f * dt;
            if (b.wep == 9) b.rot += 540f * dt;
            if (b.y < -80f || b.x < -60f || b.x > VW + 60f) {
                it.remove();
                continue;
            }

            boolean consumed = false;
            for (Iterator<WaveFactory.Chicken> ci = chickens.iterator(); ci.hasNext(); ) {
                WaveFactory.Chicken ch = ci.next();
                if (Math.abs(b.x - ch.x) < 38f && Math.abs(b.y - ch.y) < 36f) {
                    damageChicken(ch, ci, b.dmg, b.wep, b.x, b.y);
                    if (b.pierceLeft > 0) b.pierceLeft--;
                    else { consumed = true; break; }
                }
            }
            if (consumed) { it.remove(); continue; }

            if (boss != null && boss.y > 40f) {
                float hitR = boss.shellHp > 0f ? 112f : 96f;
                if (Math.abs(b.x - boss.x) < hitR && Math.abs(b.y - boss.y) < hitR) {
                    damageBoss(b.dmg, b.x, b.y);
                    it.remove();
                    continue;
                }
            }

            for (Iterator<Rock> ri = rocks.iterator(); ri.hasNext(); ) {
                Rock rk = ri.next();
                float dx = b.x - rk.x, dy = b.y - rk.y;
                if (dx * dx + dy * dy < (rk.radius + 12f) * (rk.radius + 12f)) {
                    rk.hp -= b.dmg;
                    spawnSpark(b.x, b.y, 0xFFFFAB70, 3);
                    if (rk.hp <= 0f) {
                        spawnExplosion(rk.x, rk.y, 0xFFFF8A65, 12, 0xFF8D6E63);
                        addCoins(Math.round(14 * save.getDifficultyRewardMult()));
                        score += Math.round(90 * save.getDifficultyRewardMult());
                        if (rng.nextInt(5) == 0) spawnPickup(rk.x, rk.y, rng.nextInt(3) == 0 ? 6 : 0);
                        sound.playBoom3D(rk.x, rk.y, 0.85f);
                        ri.remove();
                    }
                    it.remove();
                    break;
                }
            }
        }
    }

    private void damageChicken(WaveFactory.Chicken ch, Iterator<WaveFactory.Chicken> ci,
                               float dmg, int wep, float hx, float hy) {
        if (ch.shielded) {
            dmg *= 0.42f;
            spawnSpark(hx, hy, 0xFF80D8FF, 3);
        } else {
            spawnSpark(hx, hy, WeaponSystem.COLORS[wep], 3);
        }
        ch.hp -= dmg;
        ch.hitFlash = 0.08f;
        ch.squawkTimer = 0.24f;
        ch.recoilY = -10f;
        ch.recoilTilt = (rng.nextBoolean() ? 1f : -1f) * 16f;
        if (ch.hp > 0f) {
            sound.playChickenHit3D(ch.x, ch.y, ch.kind);
            if (rng.nextInt(3) == 0 && particles.size() < 260) {
                Particle ft = new Particle();
                ft.x = hx; ft.y = hy;
                ft.vx = (rng.nextFloat() - 0.5f) * 190f;
                ft.vy = -70f - rng.nextFloat() * 110f;
                ft.maxLife = 0.6f; ft.life = ft.maxLife;
                ft.rot = rng.nextFloat() * 360f;
                ft.rotSpd = (rng.nextFloat() - 0.5f) * 380f;
                ft.color = ch.kind == 1 ? 0xFFFF8A80 : (ch.kind == 2 ? 0xFFB3E5FC : (ch.kind == 5 ? 0xFFFFF59D : Color.WHITE));
                ft.kind = 1;
                particles.add(ft);
            }
        }

        if (WeaponSystem.isChainLightning(wep) && !chickens.isEmpty()) {
            WaveFactory.Chicken best = null;
            float bestD2 = 180f * 180f;
            for (WaveFactory.Chicken other : chickens) {
                if (other == ch) continue;
                float d2 = (other.x - ch.x) * (other.x - ch.x) + (other.y - ch.y) * (other.y - ch.y);
                if (d2 < bestD2) { bestD2 = d2; best = other; }
            }
            if (best != null) {
                best.hp -= dmg * 0.45f;
                best.hitFlash = 0.06f;
                best.squawkTimer = 0.16f;
                LightningArc arc = new LightningArc();
                arc.x1 = ch.x; arc.y1 = ch.y; arc.x2 = best.x; arc.y2 = best.y;
                arc.life = 0.14f; arc.color = 0xFF40E8FF;
                arcs.add(arc);
            }
        }

        if (WeaponSystem.isSplash(wep)) {
            spawnRing(hx, hy, 0xFFEA4CFF, 68f, 0.22f);
            for (WaveFactory.Chicken other : chickens) {
                if (other == ch) continue;
                float dx = other.x - hx, dy = other.y - hy;
                if (dx * dx + dy * dy < 82f * 82f) {
                    other.hp -= dmg * 0.4f;
                    other.hitFlash = 0.06f;
                }
            }
        }

        if (ch.hp <= 0f) {
            killChickenRewards(ch, true);
            int fCol = ch.kind == 1 ? 0xFFFF8A80 : (ch.kind == 2 ? 0xFFB3E5FC :
                    (ch.kind == 3 ? 0xFFB9F6CA : (ch.kind == 5 ? 0xFFFFF59D : Color.WHITE)));
            spawnExplosion(ch.x, ch.y, 0xFFFFD740, 10, fCol);
            ci.remove();
        }
    }

    private void killChickenRewards(WaveFactory.Chicken ch, boolean dropLoot) {
        save.totalKills++;
        runKills++;
        combo++;
        if (combo > maxCombo) maxCombo = combo;
        comboTimer = 2.4f;
        int mult = Math.min(8, 1 + combo / 4);
        float diffR = save.getDifficultyRewardMult();
        int baseCoin = (ch.kind == 5 ? 45 : (ch.kind == 4 ? 22 : (ch.kind == 1 ? 16 : 10))) + curMission * 3;
        int earned = Math.round(baseCoin * Math.min(3, 1 + (mult - 1) / 3) * diffR);
        addCoins(earned);
        score += Math.round((ch.kind == 5 ? 400 : 140) * mult * diffR);

        if (combo >= 6 && combo % 4 == 0) {
            spawnText(ch.x, ch.y - 36f, "كومبو x" + mult + "!", 0xFFFFEA00, 26f);
        } else {
            spawnText(ch.x, ch.y - 20f, "+" + earned + "$", 0xFFFFE066, 20f);
        }

        if (dropLoot) {
            sound.playCluck3D(ch.x, ch.y, ch.kind == 4 ? 1.3f : 1.0f);
            sound.playBoom3D(ch.x, ch.y, ch.kind == 4 ? 1.1f : 0.7f);
            shakeMag = Math.max(shakeMag, ch.kind >= 4 ? 9f : 4.5f);

            int roll = rng.nextInt(100);
            if (ch.kind == 5) {
                spawnPickup(ch.x, ch.y, roll < 40 ? 6 : (roll < 75 ? 1 : 5));
            } else if (ch.kind == 4 || ch.kind == 1) {
                if (roll < 28) spawnPickup(ch.x, ch.y, 5); // Big Whole Roast Chicken!
                else if (roll < 42) spawnPickup(ch.x, ch.y, 1);
                else if (roll < 50) spawnPickup(ch.x, ch.y, 6); // Atomic powerup!
                else if (roll < 72) spawnPickup(ch.x, ch.y, 0);
            } else {
                if (roll < 11) spawnPickup(ch.x, ch.y, 1);
                else if (roll < 17) spawnPickup(ch.x, ch.y, 6); // Atom +1!
                else if (roll < 21) spawnPickup(ch.x, ch.y, 2); // Shield
                else if (roll < 24) spawnPickup(ch.x, ch.y, 3); // Nuke
                else if (roll < 64) spawnPickup(ch.x, ch.y, 0); // Drumstick
            }
        }
    }

    private void damageBoss(float dmg, float hx, float hy) {
        if (boss == null) return;
        boss.hitFlash = 0.06f;
        boss.squawkTimer = 0.22f;
        boss.recoilY = -8f;
        boss.recoilTilt = (rng.nextBoolean() ? 1f : -1f) * 11f;
        sound.playChickenHit3D(boss.x, boss.y, 99);

        if (boss.shellHp > 0f) {
            boss.shellHp -= dmg;
            shakeMag = Math.max(shakeMag, 4f);
            spawnSpark(hx, hy, 0xFFFFF8E1, 4);
            if (boss.shellHp <= 0f) {
                boss.shellHp = 0f;
                shakeMag = 24f;
                sound.playBoom3D(boss.x, boss.y, 1.8f);
                sound.playCluck3D(boss.x, boss.y, 2.8f);
                spawnRing(boss.x, boss.y, 0xFFFFF3C4, 240f, 0.5f);
                spawnExplosion(boss.x, boss.y, 0xFFFFF8E1, 30, Color.WHITE);
                spawnText(boss.x, boss.y - 60f, "تحطمت القشرة!", 0xFFFFD740, 34f);
            }
            return;
        }
        if (boss.shielded) {
            spawnSpark(hx, hy, 0xFF00E5FF, 4);
            return;
        }
        boss.hp -= dmg;
        spawnSpark(hx, hy, 0xFFFF9800, 4);
        if (!boss.enraged && boss.hp < boss.maxHp * 0.45f) {
            boss.enraged = true;
            shakeMag = 20f;
            sound.playCluck3D(boss.x, boss.y, 2.9f);
            spawnText(boss.x, boss.y - 95f, "غضب الزعيم!", 0xFFFF1744, 34f);
            if (!boss.spawnedAdds) {
                boss.spawnedAdds = true;
                WaveFactory.spawnBossReinforcements(chickens, curMission, save.getDifficultyHpMult(), rng);
            }
        }
        if (boss.hp <= 0f) handleBossDefeated();
    }

    private void handleBossDefeated() {
        if (boss == null) return;
        float bx = boss.x, by = boss.y;
        boss = null;
        float diffR = save.getDifficultyRewardMult();
        int reward = Math.round((240 + curMission * 110) * diffR);
        addCoins(reward);
        score += Math.round((4500 + curMission * 900) * diffR);
        save.totalKills += 8;
        runKills += 1;
        shakeMag = 36f;
        nukeFlash = 0.8f;
        sound.playNuke();
        spawnRing(bx, by, 0xFFFFD740, 420f, 0.7f);
        spawnExplosion(bx, by, 0xFFFF9800, 52, Color.WHITE);
        for (int i = 0; i < 8; i++) {
            float ox = (rng.nextFloat() - 0.5f) * 140f;
            float oy = (rng.nextFloat() - 0.5f) * 70f;
            spawnPickup(bx + ox, by + oy, i == 0 ? 4 : (i <= 2 ? 5 : 0));
        }
        eggs.clear();
        rocks.clear();
        chickens.clear();
        waveClearDelay = 0f;
    }

    private void updateChickens(float dt) {
        if (chickens.isEmpty()) return;
        int pattern = WaveFactory.getWavePattern(curMission, curWave);
        float swayX = (float) Math.sin(time * (1.25f + curMission * 0.08f)) * 42f;
        float bob = (float) Math.sin(time * 2.1f) * 16f;

        for (Iterator<WaveFactory.Chicken> it = chickens.iterator(); it.hasNext(); ) {
            WaveFactory.Chicken ch = it.next();
            if (ch.hp <= 0f) {
                killChickenRewards(ch, true);
                spawnExplosion(ch.x, ch.y, 0xFFFFD740, 9, Color.WHITE);
                it.remove();
            }
        }
        if (chickens.isEmpty()) return;

        for (WaveFactory.Chicken ch : chickens) {
            ch.phase += dt * 1.15f;
            if (ch.hitFlash > 0f) ch.hitFlash -= dt;
            if (ch.squawkTimer > 0f) ch.squawkTimer = Math.max(0f, ch.squawkTimer - dt);
            ch.recoilY *= (float) Math.pow(0.002, dt);
            ch.recoilTilt *= (float) Math.pow(0.002, dt);

            if (ch.kind == 2) {
                ch.shieldTimer += dt;
                ch.shielded = (ch.shieldTimer % 5.5f) < 1.85f;
            }

            // Telegraph right before laying egg or diving
            if (ch.telegraphTimer > 0f) {
                ch.telegraphTimer -= dt;
                if (ch.telegraphTimer <= 0f) {
                    if (ch.pendingEgg) {
                        ch.pendingEgg = false;
                        boolean red = (ch.kind == 1 && rng.nextInt(3) == 0);
                        float spd = (215f + curMission * 14f) * (0.9f + save.difficulty * 0.14f);
                        spawnEgg(ch.x, ch.y + 30f, 0f, spd, red);
                    } else if (ch.pendingDive) {
                        ch.pendingDive = false;
                        ch.diving = true;
                        float dx = px - ch.x, dy = py - ch.y;
                        float len = Math.max(1f, (float) Math.hypot(dx, dy));
                        float spd = (285f + curMission * 16f) * (0.95f + save.difficulty * 0.14f);
                        ch.diveVx = (dx / len) * spd * 0.65f;
                        ch.diveVy = 195f + curMission * 12f;
                    }
                }
            }

            if (ch.enterT < 1f) {
                if (ch.enterDelay > 0f) ch.enterDelay -= dt;
                else ch.enterT = Math.min(1f, ch.enterT + dt * (ch.parachute ? 0.72f : 1.55f));
                float ease = 1f - (1f - ch.enterT) * (1f - ch.enterT) * (1f - ch.enterT);
                ch.x = ch.startX + (ch.homeX + swayX - ch.startX) * ease + (ch.parachute ? (float) Math.sin(ch.phase * 4.5f) * 18f * (1f - ease) : 0f);
                ch.y = ch.startY + (ch.homeY - ch.startY) * ease;
                if (ch.enterT >= 1f) ch.parachute = false;
                continue;
            }

            if (ch.diving) {
                ch.x += ch.diveVx * dt;
                ch.y += ch.diveVy * dt;
                ch.diveVy += 260f * dt;
                if (ch.y > VH + 70f) {
                    ch.diving = false;
                    ch.y = -70f;
                    ch.enterT = 0.1f;
                    ch.startX = ch.homeX;
                    ch.startY = -80f;
                }
            } else {
                float tx = ch.homeX + swayX;
                float ty = ch.homeY;
                if (pattern == 2) ty += (float) Math.sin(time * 2.8f + ch.homeX * 0.02f) * 32f;
                else if (pattern == 5) {
                    float dx = ch.homeX - VW * 0.5f, dy = ch.homeY - 345f;
                    double ang = time * 0.58f;
                    float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
                    tx = VW * 0.5f + dx * cos - dy * sin * 0.45f;
                    ty = 345f + dx * sin * 0.35f + dy * cos;
                } else {
                    ty += bob * 0.6f + (float) Math.sin(ch.phase * 1.7f) * 6f;
                }
                ch.x = Math.max(48f, Math.min(VW - 48f, tx));
                ch.y = ty;

                if (ch.kind == 3 && !ch.pendingDive && !ch.pendingEgg) {
                    ch.diveCooldown -= dt;
                    if (ch.diveCooldown <= 0f) {
                        ch.diveCooldown = Math.max(3.2f, 6.2f - save.difficulty * 0.8f) + rng.nextFloat() * 3.5f;
                        ch.pendingDive = true;
                        ch.telegraphTimer = 0.48f;
                    }
                }
            }

            if (Math.abs(ch.x - px) < 48f && Math.abs(ch.y - py) < 48f) {
                hurtPlayer();
                ch.diving = false;
                ch.y = -90f;
                ch.enterT = 0.05f;
            }
        }

        eggSpawnTimer -= dt;
        if (eggSpawnTimer <= 0f) {
            float rate = Math.max(0.38f, (1.42f - curMission * 0.065f) / (1f + save.difficulty * 0.22f));
            eggSpawnTimer = rate;
            WaveFactory.Chicken shooter = chickens.get(rng.nextInt(chickens.size()));
            if (shooter.enterT >= 0.9f && shooter.y > 40f && shooter.y < VH - 320f && !shooter.pendingDive) {
                shooter.pendingEgg = true;
                shooter.telegraphTimer = 0.32f;
            }
        }
    }

    private void updateBoss(float dt) {
        if (boss == null) return;
        boss.phase += dt * 1.4f;
        if (boss.hitFlash > 0f) boss.hitFlash -= dt;
        if (boss.squawkTimer > 0f) boss.squawkTimer = Math.max(0f, boss.squawkTimer - dt);
        boss.recoilY *= (float) Math.pow(0.003, dt);
        boss.recoilTilt *= (float) Math.pow(0.003, dt);

        if (boss.y < boss.entryY) {
            boss.y += 220f * dt;
            if (boss.y >= boss.entryY) boss.y = boss.entryY;
            return;
        }

        float speed = (boss.enraged ? 185f : 125f) + curMission * 7f + save.difficulty * 18f;
        boss.x += boss.dir * speed * dt;
        if (boss.x > VW - 135f) { boss.x = VW - 135f; boss.dir = -1f; }
        else if (boss.x < 135f) { boss.x = 135f; boss.dir = 1f; }
        boss.y = boss.entryY + (float) Math.sin(time * 1.8f) * 20f;

        if (boss.type == 2 || (boss.type == 3 && boss.enraged)) {
            boss.shieldTimer += dt;
            boss.shielded = (boss.shieldTimer % 6.2f) < 1.65f;
        } else boss.shielded = false;

        if (boss.type == 1 || boss.type == 3) {
            boss.laserCycle = (boss.laserCycle + dt) % 5.0f;
            if (boss.laserCycle > 3.3f && boss.laserCycle < 4.7f && Math.abs(px - boss.x) < 42f && bossLaserHitCd <= 0f) {
                hurtPlayer();
                bossLaserHitCd = 0.7f;
            }
        }

        boss.attackTimer -= dt;
        if (boss.attackTimer <= 0f) {
            boss.attackTimer = Math.max(0.5f, (boss.enraged ? 0.68f : 1.05f) - save.difficulty * 0.08f);
            int shots = boss.enraged ? 4 : 2;
            for (int i = 0; i < shots; i++) {
                float off = (i - (shots - 1) * 0.5f) * 58f;
                float vx = (i - (shots - 1) * 0.5f) * (boss.enraged ? 68f : 28f);
                boolean red = (boss.type == 0 || boss.type == 3) && (i == 0 || i == shots - 1);
                spawnEgg(boss.x + off, boss.y + 82f, vx, 240f + curMission * 12f + save.difficulty * 30f, red);
            }
        }
    }

    private void updateRocks(float dt) {
        if (WaveFactory.isAsteroidWave(curWave) && rocksRemaining > 0) {
            rockSpawnTimer -= dt;
            if (rockSpawnTimer <= 0f) {
                rockSpawnTimer = Math.max(0.38f, 0.78f - curMission * 0.025f - save.difficulty * 0.07f);
                rocksRemaining--;
                Rock rk = new Rock();
                rk.x = 55f + rng.nextFloat() * (VW - 110f);
                rk.y = -60f;
                rk.vx = (rng.nextFloat() - 0.5f) * 75f;
                rk.vy = 285f + rng.nextFloat() * 145f + curMission * 12f + save.difficulty * 35f;
                rk.radius = 28f + rng.nextFloat() * 24f;
                rk.rot = rng.nextFloat() * 360f;
                rk.rotSpeed = (rng.nextFloat() - 0.5f) * 160f;
                rk.hp = (55f + curMission * 35f) * save.getDifficultyHpMult();
                rocks.add(rk);
            }
        }
        for (Iterator<Rock> it = rocks.iterator(); it.hasNext(); ) {
            Rock rk = it.next();
            rk.x += rk.vx * dt; rk.y += rk.vy * dt; rk.rot += rk.rotSpeed * dt;
            float dx = rk.x - px, dy = rk.y - py;
            if (dx * dx + dy * dy < (rk.radius + 30f) * (rk.radius + 30f)) {
                spawnExplosion(rk.x, rk.y, 0xFFFF8A65, 14, 0xFF8D6E63);
                hurtPlayer();
                it.remove();
            } else if (rk.y > VH + 80f) {
                it.remove();
            }
        }
    }

    private void spawnEgg(float x, float y, float vx, float vy, boolean red) {
        Egg e = new Egg();
        e.x = x; e.y = y; e.vx = vx; e.vy = vy; e.red = red;
        eggs.add(e);
        sound.playEgg3D(x, y);
    }

    private void updateEggs(float dt) {
        for (Iterator<Egg> it = eggs.iterator(); it.hasNext(); ) {
            Egg e = it.next();
            e.vy += 320f * dt; e.x += e.vx * dt; e.y += e.vy * dt;
            if (Math.abs(e.x - px) < 38f && Math.abs(e.y - py) < 42f) {
                spawnExplosion(e.x, e.y, e.red ? 0xFFFF3D3D : 0xFFFFF8E1, 10, Color.WHITE);
                hurtPlayer();
                it.remove();
                continue;
            }
            if (e.y > VH - 28f) {
                if (e.red) {
                    spawnRing(e.x, VH - 28f, 0xFFFF3D3D, 115f, 0.35f);
                    if (Math.abs(e.x - px) < 110f && py > VH - 280f) hurtPlayer();
                } else {
                    EggSplat sp = new EggSplat();
                    sp.x = e.x; sp.y = VH - 24f;
                    sp.maxLife = 2.4f; sp.life = sp.maxLife;
                    if (splats.size() < 12) splats.add(sp);
                }
                it.remove();
            }
        }
    }

    private void updateSplats(float dt) {
        for (Iterator<EggSplat> it = splats.iterator(); it.hasNext(); ) {
            EggSplat sp = it.next();
            sp.life -= dt;
            if (sp.life <= 0f) it.remove();
        }
    }

    private void spawnPickup(float x, float y, int kind) {
        Pickup pk = new Pickup();
        pk.x = x; pk.y = y;
        pk.vx = (rng.nextFloat() - 0.5f) * 190f;
        pk.vy = -215f - rng.nextFloat() * 90f;
        pk.rot = rng.nextFloat() * 360f;
        pk.kind = kind;
        pk.wepIdx = (kind == 1) ? rng.nextInt(WeaponSystem.COUNT) : 0;
        pickups.add(pk);
    }

    private void updatePickups(float dt) {
        for (Iterator<Pickup> it = pickups.iterator(); it.hasNext(); ) {
            Pickup pk = it.next();
            pk.vy = Math.min(275f, pk.vy + 455f * dt);
            pk.x += pk.vx * dt; pk.y += pk.vy * dt; pk.rot += pk.vx * 1.1f * dt;
            if (pk.x < 32f) { pk.x = 32f; pk.vx = Math.abs(pk.vx) * 0.7f; }
            if (pk.x > VW - 32f) { pk.x = VW - 32f; pk.vx = -Math.abs(pk.vx) * 0.7f; }

            float dx = px - pk.x, dy = py - pk.y;
            float dist = (float) Math.hypot(dx, dy);
            if (dist < 145f && dist > 1f) {
                float pull = (1f - dist / 145f) * 440f;
                pk.x += (dx / dist) * pull * dt;
                pk.y += (dy / dist) * pull * dt;
            }
            if (dist < 56f) {
                collectPickup(pk);
                it.remove();
            } else if (pk.y > VH + 60f) {
                it.remove();
            }
        }
    }

    private void collectPickup(Pickup pk) {
        sound.playPowerup3D(pk.x, pk.y);
        if (pk.kind == 0) { // Drumstick
            addFood(1, 15, 100, pk.x, pk.y, "+15$");
        } else if (pk.kind == 5) { // Whole Roast Chicken! (5x Food!)
            addFood(5, 50, 450, pk.x, pk.y, "مشوي كامل +50$");
        } else if (pk.kind == 6) { // Atomic Powerup! (+1 weapon level directly!)
            int w = save.activeWeapon;
            if (save.weaponLevels[w] < 12) {
                save.weaponLevels[w]++;
                spawnText(px, py - 95f, "⚛ تطوير سلاح Lv." + save.weaponLevels[w] + "!", 0xFF00E5FF, 30f);
            } else {
                addCoins(50);
                score += 1200;
                spawnText(px, py - 95f, "⚛ طاقة قصوى +1200!", 0xFF00E5FF, 30f);
            }
            spawnRing(px, py, 0xFF00E5FF, 110f, 0.4f);
        } else if (pk.kind == 1) { // Weapon Gift Box
            int w = pk.wepIdx;
            save.unlockWeapon(w);
            if (save.activeWeapon == w) {
                if (save.weaponLevels[w] < 12) save.weaponLevels[w]++;
                spawnText(px, py - 92f, WeaponSystem.NAMES[w] + " Lv." + save.weaponLevels[w] + "!", WeaponSystem.COLORS[w], 30f);
            } else {
                save.activeWeapon = w;
                spawnText(px, py - 92f, "سلاح: " + WeaponSystem.NAMES[w] + "!", WeaponSystem.COLORS[w], 30f);
            }
            score += 240;
            spawnRing(px, py, WeaponSystem.COLORS[w], 95f, 0.35f);
        } else if (pk.kind == 2) { // Shield
            shieldTimer = Math.max(shieldTimer, 5.5f);
            spawnText(px, py - 92f, "درع حماية!", 0xFF00E5FF, 30f);
        } else if (pk.kind == 3) { // Missile
            save.nukes++;
            spawnText(px, py - 92f, "صاروخ نووي +1", 0xFFFF5252, 30f);
        } else if (pk.kind == 4) { // Golden Key
            save.keys++;
            addCoins(60);
            spawnText(px, py - 92f, "مفتاح ذهبي +1", 0xFFFFD740, 30f);
        }
        save.save();
    }

    private void addFood(int amount, int coinBonus, int scoreBonus, float x, float y, String label) {
        save.food += amount;
        runFood += amount;
        addCoins(coinBonus);
        score += scoreBonus;
        spawnText(x, y - 22f, label, 0xFFFFCC70, amount > 1 ? 26f : 22f);
        while (save.food >= 25) {
            save.food -= 25;
            save.keys++;
            save.nukes++;
            spawnText(px, py - 102f, "🚀 صاروخ + 🔑 مفتاح!", 0xFFFFD740, 32f);
            spawnRing(px, py, 0xFFFFD740, 125f, 0.45f);
        }
    }

    private void hurtPlayer() {
        if (shieldTimer > 0f || state != STATE_PLAYING) return;
        lives--;
        hitsTaken++;
        combo = 0;
        shieldTimer = 2.6f;
        playerHitFlash = 0.25f;
        dmgVignette = 0.85f;
        shakeMag = 28f;
        sound.playHit();
        // Safe respawn shockwave clears nearby eggs & rocks (fair Chicken Invaders style!)
        spawnRing(px, py, 0xFF00E5FF, 220f, 0.45f);
        spawnExplosion(px, py, 0xFFFF5252, 18, 0xFFFFD54F);
        for (Iterator<Egg> it = eggs.iterator(); it.hasNext(); ) {
            Egg eg = it.next();
            if (Math.hypot(eg.x - px, eg.y - py) < 210f) it.remove();
        }
        for (Iterator<Rock> it = rocks.iterator(); it.hasNext(); ) {
            Rock rk = it.next();
            if (Math.hypot(rk.x - px, rk.y - py) < 185f) {
                spawnExplosion(rk.x, rk.y, 0xFFFF8A65, 8, 0xFF8D6E63);
                it.remove();
            }
        }
        if (lives <= 0) finishGameOver();
    }

    private void addCoins(int amount) {
        save.coins += amount;
        runCoins += amount;
    }

    private void finishMissionVictory() {
        float diffR = save.getDifficultyRewardMult();
        int bonus = Math.round((200 + curMission * 90) * diffR);
        addCoins(bonus);
        score += Math.round((2000 + (hitsTaken == 0 ? 3000 : 0)) * diffR);
        medalClear = true;
        medalFood = (runFood >= 12);
        medalFlawless = (hitsTaken <= 1);
        earnedMedals = (medalClear ? 1 : 0) + (medalFood ? 1 : 0) + (medalFlawless ? 1 : 0);
        if (earnedMedals > save.missionMedals[curMission]) save.missionMedals[curMission] = earnedMedals;
        save.missionBestWave[curMission] = WaveFactory.WAVES_PER_MISSION;
        if (score > save.missionBestScore[curMission]) save.missionBestScore[curMission] = score;
        if (score > save.highScore) { save.highScore = score; newHighScore = true; }
        save.save();
        resultAnim = 0f;
        state = STATE_WIN;
        sound.playWin();
        spawnRing(px, py, 0xFFFFD740, 290f, 0.75f);
    }

    private void finishGameOver() {
        if (score > save.missionBestScore[curMission]) save.missionBestScore[curMission] = score;
        if (score > save.highScore) { save.highScore = score; newHighScore = true; }
        save.save();
        resultAnim = 0f;
        state = STATE_OVER;
    }

    private void spawnSpark(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            if (particles.size() > 270) break;
            Particle pt = new Particle();
            pt.x = x; pt.y = y;
            float ang = rng.nextFloat() * 6.283f, spd = 80f + rng.nextFloat() * 240f;
            pt.vx = (float) Math.cos(ang) * spd; pt.vy = (float) Math.sin(ang) * spd;
            pt.maxLife = 0.22f + rng.nextFloat() * 0.22f; pt.life = pt.maxLife;
            pt.size = 3f + rng.nextFloat() * 4f; pt.color = color; pt.kind = 0;
            particles.add(pt);
        }
    }

    private void spawnExplosion(float x, float y, int sparkCol, int count, int featherCol) {
        spawnRing(x, y, sparkCol, 56f + count * 1.4f, 0.28f);
        spawnSpark(x, y, sparkCol, count);
        int feathers = Math.min(8, Math.max(2, count / 2));
        for (int i = 0; i < feathers; i++) {
            if (particles.size() > 280) break;
            Particle pt = new Particle();
            pt.x = x; pt.y = y;
            pt.vx = (rng.nextFloat() - 0.5f) * 280f; pt.vy = -80f - rng.nextFloat() * 160f;
            pt.maxLife = 0.75f + rng.nextFloat() * 0.55f; pt.life = pt.maxLife;
            pt.rot = rng.nextFloat() * 360f; pt.rotSpd = (rng.nextFloat() - 0.5f) * 420f;
            pt.color = featherCol; pt.kind = 1;
            particles.add(pt);
        }
    }

    private void spawnRing(float x, float y, int color, float targetR, float duration) {
        Particle pt = new Particle();
        pt.x = x; pt.y = y; pt.size = targetR;
        pt.maxLife = duration; pt.life = duration; pt.color = color; pt.kind = 2;
        particles.add(pt);
    }

    private void spawnText(float x, float y, String text, int color, float size) {
        if (texts.size() > 28) texts.remove(0);
        FloatingText ft = new FloatingText();
        ft.x = Math.max(95f, Math.min(VW - 95f, x)); ft.y = Math.max(125f, y);
        ft.vy = -78f; ft.maxLife = 0.88f; ft.life = ft.maxLife;
        ft.color = color; ft.size = size; ft.text = text;
        texts.add(ft);
    }

    private void updateParticles(float dt) {
        for (Iterator<Particle> it = particles.iterator(); it.hasNext(); ) {
            Particle pt = it.next();
            pt.life -= dt;
            if (pt.life <= 0f) { it.remove(); continue; }
            if (pt.kind == 0) {
                pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.vx *= 0.94f; pt.vy *= 0.94f;
            } else if (pt.kind == 1) {
                pt.x += pt.vx * dt + (float) Math.sin(time * 9f + pt.rot) * 45f * dt;
                pt.y += pt.vy * dt; pt.vy += 260f * dt; pt.vx *= 0.96f; pt.rot += pt.rotSpd * dt;
            } else if (pt.kind == 3) {
                pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.size += 16f * dt;
            }
        }
    }

    private void updateArcs(float dt) {
        for (Iterator<LightningArc> it = arcs.iterator(); it.hasNext(); ) {
            LightningArc a = it.next();
            a.life -= dt;
            if (a.life <= 0f) it.remove();
        }
    }

    private void updateTexts(float dt) {
        for (Iterator<FloatingText> it = texts.iterator(); it.hasNext(); ) {
            FloatingText ft = it.next();
            ft.life -= dt; ft.y += ft.vy * dt; ft.vy *= 0.95f;
            if (ft.life <= 0f) it.remove();
        }
    }

    // ==================== RENDERING ====================

    @Override
    protected void onDraw(Canvas c) {
        int sw = getWidth(), sh = getHeight();
        if (sw <= 0 || sh <= 0) return;

        viewScale = Math.min(sw / VW, sh / VH);
        offsetX = (sw - VW * viewScale) * 0.5f;
        offsetY = (sh - VH * viewScale) * 0.5f;

        int bgIdx = (state == STATE_MENU) ? 0 :
                (state == STATE_MISSIONS ? missionPage * 2 : WaveFactory.getBackgroundIndex(curMission));
        c.drawColor(0xFF040718);
        c.save();
        float coverScale = Math.max(sw / VW, sh / VH);
        c.translate((sw - VW * coverScale) * 0.5f, (sh - VH * coverScale) * 0.5f);
        c.scale(coverScale, coverScale);
        assets.drawBackground(c, bgIdx, VW, VH, bgScrollY);
        c.restore();

        c.save();
        c.translate(offsetX, offsetY);
        c.scale(viewScale, viewScale);

        if (shakeMag > 0f && state == STATE_PLAYING) {
            c.translate((rng.nextFloat() - 0.5f) * shakeMag, (rng.nextFloat() - 0.5f) * shakeMag);
        }

        drawStars(c);

        if (state == STATE_MENU) drawMenuScreen(c);
        else if (state == STATE_MISSIONS) drawMissionsScreen(c);
        else if (state == STATE_SHOP) drawShopScreen(c);
        else {
            drawGameplayWorld(c);
            drawHUD(c);
            if (state == STATE_PAUSED) drawPauseOverlay(c);
            else if (state == STATE_WIN) drawResultOverlay(c, true);
            else if (state == STATE_OVER) drawResultOverlay(c, false);
        }
        c.restore();
    }

    private void drawStars(Canvas c) {
        boolean warp = warpTimer > 0f;
        for (Star s : stars) {
            float sx = VW * 0.5f + (s.x / s.z) * 420f;
            float sy = VH * 0.5f + (s.y / s.z) * 420f;
            float depth = 1f - s.z / 1000f;
            if (depth <= 0f) continue;
            int alpha = Math.min(255, (int) (depth * 240f));
            if (warp) {
                p.setColor(Color.argb(alpha, 190, 235, 255));
                p.setStrokeWidth(1.5f + depth * 3.2f);
                c.drawLine(s.prevX, s.prevY, sx, sy, p);
            } else {
                p.setColor(Color.argb(alpha, 220, 240, 255));
                c.drawCircle(sx, sy, 1.2f + depth * 3.2f, p);
            }
        }
    }

    private void drawGameplayWorld(Canvas c) {
        int wepCol = WeaponSystem.COLORS[save.activeWeapon];

        // Cracked fried-egg splats along bottom edge (iconic Chicken Invaders!)
        for (EggSplat sp : splats) {
            assets.drawEggSplat(c, sp.x, sp.y, Math.min(1f, sp.life / 0.8f));
        }

        // Boss laser beam
        if (boss != null && (boss.type == 1 || boss.type == 3) && boss.laserCycle > 2.3f && boss.laserCycle < 4.7f) {
            if (boss.laserCycle <= 3.3f) {
                float a = 0.35f + 0.45f * (float) Math.sin(time * 36f);
                p.setColor(Color.argb((int) (a * 255), 255, 60, 80));
                p.setStrokeWidth(4f);
                c.drawLine(boss.x, boss.y + 60f, boss.x, VH, p);
            } else {
                p.setColor(0x55FF0044); c.drawRect(boss.x - 42f, boss.y + 60f, boss.x + 42f, VH, p);
                p.setColor(0xCCFF3D68); c.drawRect(boss.x - 22f, boss.y + 60f, boss.x + 22f, VH, p);
                p.setColor(0xFFFFFFFF); c.drawRect(boss.x - 9f, boss.y + 60f, boss.x + 9f, VH, p);
            }
        }

        for (Bullet b : bullets) drawBullet(c, b);

        for (LightningArc arc : arcs) {
            float alpha = Math.max(0f, arc.life / 0.14f);
            p.setColor(arc.color); p.setAlpha((int) (alpha * 255)); p.setStrokeWidth(5f);
            path.reset(); path.moveTo(arc.x1, arc.y1);
            path.lineTo((arc.x1 + arc.x2) * 0.5f + (rng.nextFloat() - 0.5f) * 38f,
                    (arc.y1 + arc.y2) * 0.5f + (rng.nextFloat() - 0.5f) * 38f);
            path.lineTo(arc.x2, arc.y2);
            p.setStyle(Paint.Style.STROKE); c.drawPath(path, p);
            p.setColor(Color.WHITE); p.setStrokeWidth(2f); c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL); p.setAlpha(255);
        }

        for (Rock rk : rocks) assets.drawAsteroid(c, rk.x, rk.y, rk.radius, rk.rot);

        for (WaveFactory.Chicken ch : chickens) {
            if (ch.parachute) {
                int pCol = ch.kind == 5 ? 0xFFFFD740 : (ch.kind == 1 ? 0xFFE53935 : 0xFF29B6F6);
                assets.drawParachute(c, ch.x, ch.y, ch.phase, pCol);
            }
            if (ch.telegraphTimer > 0f) {
                assets.drawGlow(c, ch.pendingDive ? assets.glowRed : assets.glowGold, ch.x, ch.y, 46f, 145);
            }
            float hpRatio = ch.maxHp > 0f ? Math.max(0f, ch.hp / ch.maxHp) : 1f;
            float sq = Math.min(1f, ch.squawkTimer / 0.24f);
            assets.drawChicken(c, ch.x, ch.y + ch.recoilY, 1.04f, ch.kind, ch.phase, hpRatio,
                    ch.shielded, ch.hitFlash > 0f, sq, ch.recoilTilt, ch.diving);
        }

        if (boss != null) {
            float shellRatio = boss.shellMax > 0f ? Math.max(0f, boss.shellHp / boss.shellMax) : 0f;
            float chargeRatio = (boss.laserCycle > 2.3f && boss.laserCycle <= 3.3f) ? (boss.laserCycle - 2.3f) :
                    (boss.laserCycle > 3.3f && boss.laserCycle < 4.7f ? 1f : 0f);
            float bsq = Math.min(1f, boss.squawkTimer / 0.22f);
            assets.drawBoss(c, boss.x, boss.y + boss.recoilY, boss.type, boss.phase, shellRatio,
                    boss.shielded, boss.hitFlash > 0f, chargeRatio, bsq, boss.recoilTilt);
        }

        for (Egg e : eggs) assets.drawEgg(c, e.x, e.y, e.red, time);

        for (Pickup pk : pickups) {
            if (pk.kind == 0) assets.drawDrumstick(c, pk.x, pk.y, pk.rot, 1.06f);
            else if (pk.kind == 5) assets.drawWholeRoast(c, pk.x, pk.y, pk.rot, 1.05f);
            else if (pk.kind == 6) assets.drawAtomPowerup(c, pk.x, pk.y, time);
            else if (pk.kind == 1) assets.drawGiftBox(c, pk.x, pk.y, WeaponSystem.COLORS[pk.wepIdx], time, WeaponSystem.BADGES[pk.wepIdx]);
            else assets.drawPowerOrb(c, pk.x, pk.y, pk.kind - 2, time);
        }

        for (int s = 0; s < save.satellites; s++) {
            float[] sp = getSatPos(s);
            assets.drawSatellite(c, sp[0], sp[1], wepCol, time);
        }

        // Subtle curved heat arc right beneath player ship when firing heavily
        if (heat > 35f || overheated) {
            float ratio = Math.min(1f, heat / 100f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5f);
            p.setColor(0x66000000);
            rf.set(px - 44f, py + 48f, px + 44f, py + 66f);
            c.drawArc(rf, 15, 150, false, p);
            p.setColor(overheated ? 0xFFFF1744 : (ratio > 0.72f ? 0xFFFF9100 : 0xFFFFEA00));
            c.drawArc(rf, 15, 150f * ratio, false, p);
            p.setStyle(Paint.Style.FILL);
        }

        boolean blinkSkip = shieldTimer > 0f && playerHitFlash <= 0f && ((int) (time * 18f) % 2 == 0) && shieldTimer < 2.2f;
        if (!blinkSkip) {
            assets.drawShip(c, px, py, save.selPlane, bankAngle, 1.05f, time, shieldTimer > 0f, wepCol, playerHitFlash > 0f);
        }

        for (Particle pt : particles) {
            float t = pt.life / pt.maxLife;
            if (pt.kind == 0) {
                p.setColor(pt.color); p.setAlpha((int) (t * 255)); c.drawCircle(pt.x, pt.y, pt.size * t, p); p.setAlpha(255);
            } else if (pt.kind == 1) {
                assets.drawFeather(c, pt.x, pt.y, pt.rot, t, pt.color);
            } else if (pt.kind == 2) {
                float rad = pt.size * (1f - t * 0.85f);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, 8f * t));
                p.setColor(pt.color); p.setAlpha((int) (t * 220)); c.drawCircle(pt.x, pt.y, rad, p);
                p.setStyle(Paint.Style.FILL); p.setAlpha(255);
            } else if (pt.kind == 3) { // Steam puff
                p.setColor(pt.color); p.setAlpha((int) (t * 170)); c.drawCircle(pt.x, pt.y, pt.size, p); p.setAlpha(255);
            }
        }

        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        for (FloatingText ft : texts) {
            float t = ft.life / ft.maxLife;
            p.setTextSize(ft.size);
            p.setColor(Color.BLACK); p.setAlpha((int) (t * 180)); c.drawText(ft.text, ft.x + 2, ft.y + 2, p);
            p.setColor(ft.color); p.setAlpha((int) (t * 255)); c.drawText(ft.text, ft.x, ft.y, p);
        }
        p.setAlpha(255); p.setFakeBoldText(false);

        if (nukeFlash > 0f) c.drawColor(Color.argb((int) (nukeFlash * 220f), 255, 250, 230));
        if (dmgVignette > 0f) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(42f);
            p.setColor(Color.argb((int) (dmgVignette * 190f), 255, 25, 45));
            c.drawRect(0, 0, VW, VH, p); p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawBullet(Canvas c, Bullet b) {
        int col = WeaponSystem.COLORS[b.wep];
        float sc = b.fromSat ? 0.72f : 1f;
        Bitmap glow = (b.wep == 1 || b.wep == 4) ? assets.glowGreen :
                (b.wep == 3 || b.wep == 6 ? assets.glowCyan :
                        (b.wep == 5 || b.wep == 7 ? assets.glowGold :
                                (b.wep == 8 ? assets.glowMagenta :
                                        (b.wep == 9 ? assets.glowWhite : assets.glowRed))));
        assets.drawGlow(c, glow, b.x, b.y, 18f * sc, 130);
        c.save(); c.translate(b.x, b.y); c.scale(sc, sc);
        if (b.wep == 0) {
            p.setColor(col); rf.set(-6, -20, 6, 18); c.drawRoundRect(rf, 6, 6, p);
            p.setColor(Color.WHITE); rf.set(-2.5f, -15, 2.5f, 10); c.drawRoundRect(rf, 3, 3, p);
        } else if (b.wep == 1) {
            p.setColor(col); path.reset();
            path.moveTo(0, -24); path.lineTo(9, 0); path.lineTo(0, 18); path.lineTo(-9, 0); path.close();
            c.drawPath(path, p); p.setColor(Color.WHITE); c.drawCircle(0, -4, 4f, p);
        } else if (b.wep == 2) {
            p.setColor(col); c.drawRect(-5, -34, 5, 28, p);
            p.setColor(Color.WHITE); c.drawRect(-2, -32, 2, 24, p);
        } else if (b.wep == 3) {
            p.setColor(col); p.setStrokeWidth(4.5f); path.reset();
            path.moveTo(0, -24); path.lineTo(6, -6); path.lineTo(-6, 6); path.lineTo(2, 22);
            p.setStyle(Paint.Style.STROKE); c.drawPath(path, p);
            p.setColor(Color.WHITE); p.setStrokeWidth(2f); c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
        } else if (b.wep == 4) {
            p.setColor(col); rf.set(-8, -28, 8, 22); c.drawRoundRect(rf, 7, 7, p);
            p.setColor(Color.WHITE); rf.set(-3.5f, -22, 3.5f, 14); c.drawRoundRect(rf, 3, 3, p);
        } else if (b.wep == 5) {
            p.setColor(col); rf.set(-14, -10, 14, 12); c.drawArc(rf, 180, 180, false, p);
            p.setColor(Color.WHITE); c.drawOval(-6, -12, 6, 4, p);
        } else if (b.wep == 6) {
            p.setColor(col); c.drawOval(-6, -26, 6, 16, p);
            p.setColor(Color.WHITE); c.drawOval(-3, -20, 3, 10, p);
        } else if (b.wep == 7) {
            p.setColor(col); rf.set(-4.5f, -18, 4.5f, 14); c.drawRoundRect(rf, 4, 4, p);
            p.setColor(Color.WHITE); c.drawCircle(0, -10, 3.2f, p);
        } else if (b.wep == 8) {
            p.setColor(col); c.drawCircle(0, 0, 13.5f, p);
            p.setColor(Color.WHITE); c.drawCircle(0, 0, 6.5f, p);
        } else {
            c.rotate(b.rot);
            p.setColor(0xFFE0E6EE);
            c.drawRect(-2.5f, -6, 2.5f, 18, p); c.drawRect(-8, -10, 8, -4, p);
            c.drawRect(-8, -22, -5.5f, -9, p); c.drawRect(-1.2f, -24, 1.2f, -9, p); c.drawRect(5.5f, -22, 8, -9, p);
        }
        c.restore();
    }

    private void drawHUD(Canvas c) {
        p.setColor(0x99081128);
        c.drawRoundRect(14, 14, VW - 14, 124, 24, 24, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x6640C4FF);
        c.drawRoundRect(14, 14, VW - 14, 124, 24, 24, p); p.setStyle(Paint.Style.FILL);

        // Mini-ship lives (top-left)
        for (int i = 0; i < Math.min(9, lives); i++) {
            float lx = 40f + i * 24f, ly = 44f;
            p.setColor(0xFFFF3D5E);
            path.reset(); path.moveTo(lx, ly - 9); path.lineTo(lx - 8, ly + 7);
            path.lineTo(lx, ly + 3); path.lineTo(lx + 8, ly + 7); path.close(); c.drawPath(path, p);
        }

        // Heat bar
        float hbX = 32f, hbY = 64f, hbW = 205f, hbH = 13f;
        p.setColor(0xAA0A1633); c.drawRoundRect(hbX, hbY, hbX + hbW, hbY + hbH, 6, 6, p);
        float hRatio = Math.min(1f, heat / 100f);
        int hCol = overheated ? (((int) (time * 14f) % 2 == 0) ? 0xFFFF1744 : 0xFFFF8A80)
                : (hRatio > 0.72f ? 0xFFFF9100 : (hRatio > 0.45f ? 0xFFFFEA00 : 0xFF00E676));
        p.setColor(hCol); c.drawRoundRect(hbX, hbY, hbX + hbW * hRatio, hbY + hbH, 6, 6, p);

        int wep = save.activeWeapon;
        p.setTextAlign(Paint.Align.LEFT); p.setTextSize(19f); p.setFakeBoldText(true);
        p.setColor(WeaponSystem.COLORS[wep]);
        c.drawText(WeaponSystem.NAMES[wep] + " Lv." + save.weaponLevels[wep], 32f, 102f, p);

        // Center Score + 10-Wave Mission Strip!
        p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(28f);
        c.drawText(String.valueOf(score), VW * 0.5f, 44f, p);
        p.setColor(0xFF80D8FF); p.setTextSize(18f);
        String waveTag = WaveFactory.isAsteroidWave(curWave)
                ? ("☄ كويكبات متبقية: " + Math.max(0, rocksRemaining + rocks.size()))
                : ("مهمة " + curMission + " • موجة " + (curWave + 1) + "/10");
        c.drawText(waveTag, VW * 0.5f, 68f, p);

        // 10-wave Chicken Invaders progress dots
        for (int i = 0; i < 10; i++) {
            float dx = VW * 0.5f + (i - 4.5f) * 18f, dy = 86f;
            if (i < curWave) { p.setColor(0xFF00E676); c.drawCircle(dx, dy, 5f, p); }
            else if (i == curWave) { p.setColor(0xFFFFEA00); c.drawCircle(dx, dy, 6.8f, p); }
            else if (i == 9) { p.setColor(0xFFFF5252); c.drawCircle(dx, dy, 5.5f, p); }
            else if (i == 4) { p.setColor(0xFFFF9100); c.drawCircle(dx, dy, 4.5f, p); }
            else { p.setColor(0x6678909C); c.drawCircle(dx, dy, 4f, p); }
        }

        if (combo >= 4) {
            p.setColor(0xFFFFD740); p.setTextSize(19f);
            c.drawText("🔥 كومبو x" + Math.min(8, 1 + combo / 4), VW * 0.5f, 113f, p);
        } else {
            p.setColor(0xFFFFE066); p.setTextSize(18f);
            c.drawText(save.getDifficultyName() + " • " + save.coins + "$", VW * 0.5f, 113f, p);
        }

        drawIconButton(c, VW - 118f, 68f, 34f, save.muteMusic && save.muteSfx ? "🔇" : "🔊", 0xAA1C2E57);
        drawIconButton(c, VW - 56f, 68f, 34f, "⏸", 0xAA1C2E57);
        p.setFakeBoldText(false);

        if (boss != null) {
            float bx = 90f, by = 142f, bw = VW - 180f, bh = 22f;
            p.setColor(0xCC0D1633); c.drawRoundRect(bx - 4, by - 4, bx + bw + 4, by + bh + 4, 13, 13, p);
            float ratio = boss.shellHp > 0f ? (boss.shellHp / boss.shellMax) : Math.max(0f, boss.hp / boss.maxHp);
            p.setColor(boss.shellHp > 0f ? 0xFFFFF8E1 : (boss.shielded ? 0xFF40C4FF : (boss.enraged ? 0xFFFF1744 : 0xFF00E676)));
            c.drawRoundRect(bx, by, bx + bw * ratio, by + bh, 10, 10, p);
            p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(20f); p.setFakeBoldText(true);
            c.drawText(boss.name + (boss.shellHp > 0f ? " (القشرة)" : ""), VW * 0.5f, by + bh + 24f, p);
            p.setFakeBoldText(false);
        }

        // Authentic 3-line Chicken Invaders Wave Banner
        if (bannerTimer > 0f) {
            float alpha = Math.min(1f, bannerTimer * 1.5f);
            p.setColor(bannerDanger ? Color.argb((int) (alpha * 205), 160, 10, 28) : Color.argb((int) (alpha * 185), 10, 24, 72));
            c.drawRoundRect(60f, VH * 0.34f, VW - 60f, VH * 0.34f + 138f, 30, 30, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f);
            p.setColor(bannerDanger ? 0xFFFFD740 : 0xFF40C4FF); p.setAlpha((int) (alpha * 255));
            c.drawRoundRect(60f, VH * 0.34f, VW - 60f, VH * 0.34f + 138f, 30, 30, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
            p.setTextSize(22f); p.setColor(0xFF80F5FF); p.setAlpha((int) (alpha * 255));
            c.drawText(bannerLine1, VW * 0.5f, VH * 0.34f + 36f, p);
            p.setTextSize(42f); p.setColor(bannerDanger ? 0xFFFFEA00 : Color.WHITE); p.setAlpha((int) (alpha * 255));
            c.drawText(bannerLine2, VW * 0.5f, VH * 0.34f + 82f, p);
            p.setTextSize(26f); p.setColor(0xFFFFD54F); p.setAlpha((int) (alpha * 255));
            c.drawText(bannerLine3, VW * 0.5f, VH * 0.34f + 120f, p);
            p.setAlpha(255); p.setFakeBoldText(false);
        }

        // Pulsing Missile button
        if (save.nukes > 0) {
            float nx = 82f, ny = VH - 92f;
            float pulse = 1f + 0.05f * (float) Math.sin(time * 7f);
            assets.drawGlow(c, assets.glowRed, nx, ny, 70f * pulse, 120);
            p.setColor(0xEEB71C1C); c.drawCircle(nx, ny, 52f * pulse, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4f); p.setColor(0xFFFFD54F);
            c.drawCircle(nx, ny, 50f * pulse, p); p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setFakeBoldText(true);
            p.setTextSize(28f); c.drawText("🚀", nx, ny - 2f, p);
            p.setTextSize(20f); c.drawText("نووي " + save.nukes, nx, ny + 26f, p);
            p.setFakeBoldText(false);
        }

        // Food bar / keys / satellites pill
        p.setColor(0xAA081128); c.drawRoundRect(VW - 236f, VH - 94f, VW - 18f, VH - 24f, 20, 20, p);
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(19f); p.setFakeBoldText(true);
        p.setColor(0xFFFFD54F); c.drawText("🍗 " + save.food + "/25  🔑 " + save.keys, VW - 127f, VH - 64f, p);
        float fRatio = Math.min(1f, save.food / 25f);
        p.setColor(0x880A1633); c.drawRoundRect(VW - 216f, VH - 52f, VW - 38f, VH - 42f, 5, 5, p);
        p.setColor(0xFFFFB300); c.drawRoundRect(VW - 216f, VH - 52f, VW - 216f + 178f * fRatio, VH - 42f, 5, 5, p);
        p.setColor(0xFF80D8FF); c.drawText("🛰️ " + save.satellites + "/4 • " + save.coins + "$", VW - 127f, VH - 29f, p);
        p.setFakeBoldText(false);
    }

    private void drawMenuScreen(Canvas c) {
        for (int i = 0; i < 4; i++) {
            float ang = time * 0.7f + i * 1.57f;
            float cx = VW * 0.5f + (float) Math.cos(ang) * 230f;
            float cy = 240f + (float) Math.sin(ang) * 48f;
            assets.drawChicken(c, cx, cy, 0.85f, i % 3, time + i, 1f, false, false);
        }
        assets.drawShip(c, px, py, save.selPlane, bankAngle, 1.25f, time, false,
                WeaponSystem.COLORS[save.activeWeapon], false);

        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        assets.drawGlow(c, assets.glowGold, VW * 0.5f, 155f, 175f, 75);
        p.setTextSize(78f); p.setColor(0xFF3E1800); c.drawText("حرب الفراخ", VW * 0.5f + 4, 175f, p);
        p.setColor(0xFFFFEA00); c.drawText("حرب الفراخ", VW * 0.5f, 170f, p);
        p.setTextSize(26f); p.setColor(0xFF80F5FF);
        c.drawText("مهمات Chicken Invaders الكاملة v14.0", VW * 0.5f, 218f, p);

        p.setColor(0xAA0A1635); c.drawRoundRect(52f, 322f, VW - 52f, 418f, 28, 28, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x8840C4FF);
        c.drawRoundRect(52f, 322f, VW - 52f, 418f, 28, 28, p); p.setStyle(Paint.Style.FILL);
        p.setTextSize(24f); p.setColor(0xFFFFD740);
        c.drawText("🏅 " + save.getTotalMedals() + "/36   •   " + save.coins + "$   •   🚀 " + save.nukes, VW * 0.5f, 360f, p);
        p.setColor(0xFFE0F7FA); p.setTextSize(21f);
        c.drawText(save.getRankTitle() + "  |  الصعوبة: " + save.getDifficultyName() + "  |  " + save.highScore, VW * 0.5f, 396f, p);

        int nextM = save.getHighestUnlockedMission();
        drawGlossyButton(c, 92f, 480f, VW - 92f, 592f, "العب: " + WaveFactory.getMissionName(nextM) + " ▶", greenBtnGrad, 32f);
        drawGlossyButton(c, 92f, 620f, VW - 92f, 720f, "خريطة المهمات (12 نظام نجمي)", blueBtnGrad, 32f);
        drawGlossyButton(c, 92f, 748f, VW - 92f, 848f, "المتجر والأسلحة والترقية", goldBtnGrad, 33f);

        drawMiniPill(c, 65f, VH - 108f, 225f, VH - 46f, save.muteMusic ? "موسيقى: إيقاف" : "موسيقى: تشغيل", save.muteMusic ? 0xAA37474F : 0xCC0277BD);
        drawMiniPill(c, 245f, VH - 108f, 405f, VH - 46f, save.muteSfx ? "أصوات: إيقاف" : "أصوات: تشغيل", save.muteSfx ? 0xAA37474F : 0xCC00897B);
        drawMiniPill(c, 425f, VH - 108f, 560f, VH - 46f, save.vibrate ? "اهتزاز ✓" : "اهتزاز ✕", save.vibrate ? 0xCC6A1B9A : 0xAA37474F);
        drawMiniPill(c, 580f, VH - 108f, VW - 35f, VH - 46f, "تحديث 🔄", 0xCC1565C0);
        p.setFakeBoldText(false);
    }

    private void drawMissionsScreen(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00); p.setTextSize(42f); c.drawText("مهمات المجرة", VW * 0.5f, 68f, p);
        p.setColor(0xFFE0F7FA); p.setTextSize(22f);
        c.drawText("الميداليات: " + save.getTotalMedals() + "/36  •  صفحة " + (missionPage + 1) + "/2  •  " + save.coins + "$", VW * 0.5f, 106f, p);

        // Difficulty selector pills (Chicken Invaders Rookie / Veteran / Superstar!)
        drawTabButton(c, 50f, 126f, 250f, 182f, "مبتدئ 1x", save.difficulty == 0);
        drawTabButton(c, 260f, 126f, 460f, 182f, "محترف 1.5x", save.difficulty == 1);
        drawTabButton(c, 470f, 126f, VW - 50f, 182f, "أسطوري 2.2x", save.difficulty == 2);

        for (int idx = 0; idx < 6; idx++) {
            int m = missionPage * 6 + idx + 1;
            float by = 266f + idx * 130f;
            boolean open = save.isMissionOpen(m);
            int bgTheme = WaveFactory.getBackgroundIndex(m);
            int accent = GameAssets.CHAPTER_ACCENTS[bgTheme];

            rf.set(40f, by - 56f, VW - 40f, by + 56f);
            p.setColor(open ? 0xDD11224A : 0xBB191E2D);
            c.drawRoundRect(rf, 26, 26, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(open ? 3f : 1.8f);
            p.setColor(open ? accent : 0x55546E7A);
            c.drawRoundRect(rf, 26, 26, p); p.setStyle(Paint.Style.FILL);

            // Mission badge circle
            p.setColor(open ? accent : 0xFF37474F);
            c.drawCircle(98f, by, 34f, p);
            p.setColor(0xFF061022); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(30f);
            c.drawText(open ? String.valueOf(m) : "🔒", 98f, by + 11f, p);

            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(open ? Color.WHITE : 0xFF90A4AE); p.setTextSize(28f);
            c.drawText(WaveFactory.getMissionName(m), 150f, by - 14f, p);
            p.setColor(open ? 0xFF80F5FF : 0xFF607D8B); p.setTextSize(20f);
            String sub = open ? (WaveFactory.getMissionSubtitle(m) + " • 10 موجات") : "أكمل المهمة " + (m - 1) + " لفتحها";
            c.drawText(sub, 150f, by + 16f, p);
            if (open && save.missionBestWave[m] > 0) {
                p.setColor(0xFFFFD54F); p.setTextSize(17f);
                c.drawText("أفضل موجة: " + save.missionBestWave[m] + "/10", 150f, by + 40f, p);
            }

            // 3 earned medals on right
            if (open) {
                int med = save.missionMedals[m];
                for (int s = 0; s < 3; s++) {
                    assets.drawStar(c, VW - 165f + s * 44f, by, 17f, 8f,
                            (s < med) ? 0xFFFFEA00 : 0x5578909C, s < med);
                }
            }
        }

        drawGlossyButton(c, 55f, VH - 216f, VW * 0.5f - 18f, VH - 140f, "< الأنظمة 1-6", blueBtnGrad, 28f);
        drawGlossyButton(c, VW * 0.5f + 18f, VH - 216f, VW - 55f, VH - 140f, "الأنظمة 7-12 >", blueBtnGrad, 28f);
        drawGlossyButton(c, 160f, VH - 116f, VW - 160f, VH - 36f, "رجوع للرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawShopScreen(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00); p.setTextSize(42f); c.drawText("المتجر والترقية", VW * 0.5f, 68f, p);
        p.setColor(0xFF80F5FF); p.setTextSize(24f);
        c.drawText(save.coins + "$  |  🚀 نووي: " + save.nukes + "  |  🔑 مفاتيح: " + save.keys + "  |  🛰️ " + save.satellites + "/4", VW * 0.5f, 108f, p);
        drawTabButton(c, 36f, 130f, 248f, 190f, "الطائرات", shopTab == 0);
        drawTabButton(c, 258f, 130f, 462f, 190f, "الأسلحة", shopTab == 1);
        drawTabButton(c, 472f, 130f, VW - 36f, 190f, "التجهيزات", shopTab == 2);
        if (shopTab == 0) drawShipsShop(c);
        else if (shopTab == 1) drawWeaponsShop(c);
        else drawGearShop(c);
        drawGlossyButton(c, 160f, VH - 112f, VW - 160f, VH - 34f, "رجوع للرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawShipsShop(Canvas c) {
        for (int idx = 0; idx < 5; idx++) {
            int i = shopSubPage * 5 + idx;
            float by = 285f + idx * 150f;
            boolean owned = save.isPlaneUnlocked(i), eq = (save.selPlane == i);
            rf.set(34f, by - 66f, VW - 34f, by + 66f);
            p.setColor(eq ? 0xDD0B4230 : 0xDD111E44); c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(eq ? 3.5f : 2f);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0x8840C4FF : 0x5578909C)); c.drawRoundRect(rf, 24, 24, p); p.setStyle(Paint.Style.FILL);
            assets.drawShip(c, 108f, by + 4f, i, (float) Math.sin(time * 2.2f + i) * 8f, 0.72f, time, false, WeaponSystem.COLORS[save.activeWeapon], false);
            p.setTextAlign(Paint.Align.LEFT); p.setColor(Color.WHITE); p.setTextSize(28f);
            c.drawText((i + 1) + ". " + GameAssets.PLANE_NAMES[i] + "  [Lv." + save.planeUpgrades[i] + "]", 180f, by - 22f, p);
            p.setColor(0xFFB3E5FC); p.setTextSize(20f);
            c.drawText("قوة: " + getPlanePower(i) + " • قلوب: " + GameAssets.PLANE_LIVES[i] + " • طلقات: +" + (GameAssets.PLANE_SHOTS[i] - 1), 180f, by + 8f, p);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0xFF80D8FF : 0xFFFFD740)); p.setTextSize(22f);
            c.drawText(eq ? "✔ مجهزة حالياً" : (owned ? "اضغط للاختيار" : "شراء بـ " + GameAssets.PLANE_PRICES[i] + "$"), 180f, by + 42f, p);
            if (owned && save.planeUpgrades[i] < 10) {
                int cost = save.planeUpgrades[i] * 180;
                drawMiniPill(c, VW - 210f, by - 34f, VW - 52f, by + 34f, "ترقية " + cost + "$", save.coins >= cost ? 0xEEFF8F00 : 0xAA455A64);
            }
        }
        drawGlossyButton(c, 140f, VH - 212f, VW - 140f, VH - 138f, shopSubPage == 0 ? "الطائرات (6-10) >" : "< الطائرات (1-5)", blueBtnGrad, 28f);
    }

    private void drawWeaponsShop(Canvas c) {
        for (int idx = 0; idx < 5; idx++) {
            int i = shopSubPage * 5 + idx;
            float by = 285f + idx * 150f;
            boolean owned = save.isWeaponUnlocked(i), eq = (save.activeWeapon == i);
            int col = WeaponSystem.COLORS[i];
            rf.set(34f, by - 66f, VW - 34f, by + 66f);
            p.setColor(eq ? 0xDD1A2D4F : 0xDD101A3B); c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(eq ? 3.5f : 2f);
            p.setColor(eq ? col : 0x6640C4FF); c.drawRoundRect(rf, 24, 24, p); p.setStyle(Paint.Style.FILL);
            assets.drawGiftBox(c, 102f, by, col, time + i * 0.5f, WeaponSystem.BADGES[i]);
            p.setTextAlign(Paint.Align.LEFT); p.setColor(col); p.setTextSize(28f);
            c.drawText(WeaponSystem.NAMES[i] + "  [Lv." + save.weaponLevels[i] + "/12]", 168f, by - 22f, p);
            p.setColor(0xFFE0F7FA); p.setTextSize(19f);
            String trait = WeaponSystem.isPiercing(i) ? "خارق للدروع" :
                    (WeaponSystem.isChainLightning(i) ? "برق متسلسل بين الفراخ" :
                            (WeaponSystem.isSplash(i) ? "انفجار واسع" : "نيران سريعة متطورة"));
            c.drawText(trait, 168f, by + 8f, p);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0xFF80D8FF : 0xFFFFD740)); p.setTextSize(22f);
            c.drawText(eq ? "✔ السلاح النشط" : (owned ? "اضغط للتجهيز" : "فتح بـ " + WeaponSystem.UNLOCK_COST[i] + "$"), 168f, by + 42f, p);
            if (owned && save.weaponLevels[i] < 12) {
                int cost = 120 + save.weaponLevels[i] * 95;
                drawMiniPill(c, VW - 210f, by - 34f, VW - 52f, by + 34f, "تطوير " + cost + "$", save.coins >= cost ? 0xEE00ACC1 : 0xAA455A64);
            }
        }
        drawGlossyButton(c, 140f, VH - 212f, VW - 140f, VH - 138f, shopSubPage == 0 ? "الأسلحة (6-10) >" : "< الأسلحة (1-5)", blueBtnGrad, 28f);
    }

    private void drawGearShop(Canvas c) {
        drawGearCard(c, 310f, "🚀 صاروخ نووي (+1)", "يمسح الشاشة بالكامل ويدمر قشرة الزعيم!", "شراء 180$", save.coins >= 180, 0xFFFF5252);
        drawGearCard(c, 505f, "🛰️ قمر صناعي مرافق", "يطلق نيران متزامنة مع سلاحك (" + save.satellites + "/4)",
                save.satellites >= 4 ? "مكتمل" : "شراء " + (450 + save.satellites * 400) + "$",
                save.satellites < 4 && save.coins >= (450 + save.satellites * 400), 0xFF00E5FF);
        drawGearCard(c, 700f, "🔑 صندوق المفاتيح (1 مفتاح)", "احصل على +120$ و +1 صاروخ نووي فوراً!",
                save.keys >= 1 ? "استبدال" : "تحتاج مفتاح", save.keys >= 1, 0xFFFFD740);
    }

    private void drawGearCard(Canvas c, float by, String title, String desc, String btn, boolean canBuy, int col) {
        rf.set(42f, by - 78f, VW - 42f, by + 78f);
        p.setColor(0xDD111E44); c.drawRoundRect(rf, 26, 26, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(col); c.drawRoundRect(rf, 26, 26, p); p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(col); p.setTextSize(32f); c.drawText(title, VW * 0.5f, by - 26f, p);
        p.setColor(0xFFE0F7FA); p.setTextSize(22f); c.drawText(desc, VW * 0.5f, by + 10f, p);
        drawMiniPill(c, VW * 0.5f - 135f, by + 28f, VW * 0.5f + 135f, by + 68f, btn, canBuy ? 0xEE00A152 : 0xAA455A64);
    }

    private void drawPauseOverlay(Canvas c) {
        c.drawColor(0xAA040818);
        c.save(); c.translate(0, 340f);
        rf.set(95f, 0, VW - 95f, 560f);
        p.setShader(panelGrad); c.drawRoundRect(rf, 36, 36, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f); p.setColor(0xFF40C4FF); c.drawRoundRect(rf, 36, 36, p); p.setStyle(Paint.Style.FILL);
        c.restore();
        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00); p.setTextSize(46f); c.drawText("إيقاف مؤقت", VW * 0.5f, 428f, p);
        p.setColor(0xFF80D8FF); p.setTextSize(22f);
        c.drawText(WaveFactory.getMissionName(curMission) + " • موجة " + (curWave + 1) + "/10", VW * 0.5f, 466f, p);
        drawGlossyButton(c, 155f, 505f, VW - 155f, 595f, "متابعة المهمة ▶", greenBtnGrad, 34f);
        drawGlossyButton(c, 155f, 620f, VW - 155f, 710f, "إعادة المهمة ↻", blueBtnGrad, 32f);
        drawGlossyButton(c, 155f, 735f, VW - 155f, 825f, "القائمة الرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawResultOverlay(Canvas c, boolean isWin) {
        c.drawColor(0xBC040818);
        c.save(); c.translate(0, 225f);
        rf.set(66f, 0, VW - 66f, 825f);
        p.setShader(panelGrad); c.drawRoundRect(rf, 36, 36, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4f);
        p.setColor(isWin ? 0xFF00E676 : 0xFFFF5252); c.drawRoundRect(rf, 36, 36, p); p.setStyle(Paint.Style.FILL);
        c.restore();

        p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        p.setColor(isWin ? 0xFF00E676 : 0xFFFF5252); p.setTextSize(48f);
        c.drawText(isWin ? "اكتملت المهمة!" : "فشلت المهمة!", VW * 0.5f, 305f, p);
        p.setColor(0xFF80F5FF); p.setTextSize(26f);
        c.drawText(WaveFactory.getMissionName(curMission) + " (" + save.getDifficultyName() + ")", VW * 0.5f, 348f, p);

        if (isWin) {
            String[] labels = {"إكمال المهمة", "صائد الطعام", "طيار أسطوري"};
            boolean[] got = {medalClear, medalFood, medalFlawless};
            for (int s = 0; s < 3; s++) {
                float pop = Math.max(0.01f, Math.min(1f, (resultAnim - s * 0.35f) * 2.2f));
                float mx = VW * 0.5f + (s - 1) * 165f;
                assets.drawStar(c, mx, 425f, 36f * pop, 16f * pop, got[s] ? 0xFFFFEA00 : 0x5578909C, got[s]);
                p.setColor(got[s] ? 0xFFFFE066 : 0xFF78909C); p.setTextSize(19f);
                c.drawText(labels[s], mx, 480f, p);
            }
        }

        // Chicken Invaders Debrief stats card
        p.setColor(0x88060E24); c.drawRoundRect(102f, 508f, VW - 102f, 706f, 22, 22, p);
        p.setColor(Color.WHITE); p.setTextSize(26f);
        c.drawText("الموجات: " + (isWin ? 10 : curWave + 1) + " / 10", VW * 0.5f, 550f, p);
        c.drawText("الفراخ المصادة: " + runKills + "   •   الطعام: " + runFood, VW * 0.5f, 594f, p);
        p.setColor(0xFFFFD740);
        c.drawText("أعلى كومبو: " + maxCombo + "   •   المكافأة: +" + runCoins + "$", VW * 0.5f, 638f, p);
        p.setColor(newHighScore ? 0xFF00E676 : 0xFF80D8FF);
        c.drawText("النتيجة: " + score + (newHighScore ? " 🏆 جديد!" : ""), VW * 0.5f, 682f, p);

        if (isWin && curMission < SaveData.NUM_MISSIONS) {
            drawGlossyButton(c, 130f, 735f, VW - 130f, 825f, "المهمة التالية ▶", greenBtnGrad, 34f);
        }
        drawGlossyButton(c, 130f, 845f, VW - 130f, 925f, "إعادة المهمة ↻", blueBtnGrad, 30f);
        drawGlossyButton(c, 130f, 945f, VW - 130f, 1020f, "خريطة المهمات", redBtnGrad, 28f);
        p.setFakeBoldText(false);
    }

    private void drawGlossyButton(Canvas c, float l, float t, float r, float b, String label, LinearGradient grad, float textSize) {
        rf.set(l, t + 5, r, b + 5); p.setColor(0x66000000); c.drawRoundRect(rf, 34, 34, p);
        c.save(); c.translate(0, t); rf.set(l, 0, r, b - t);
        p.setShader(grad); c.drawRoundRect(rf, 34, 34, p); p.setShader(null);
        p.setColor(0x44FFFFFF); rf.set(l + 14, 6, r - 14, (b - t) * 0.44f); c.drawRoundRect(rf, 24, 24, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0x88FFFFFF);
        rf.set(l, 0, r, b - t); c.drawRoundRect(rf, 34, 34, p); p.setStyle(Paint.Style.FILL);
        c.restore();
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(textSize);
        p.setColor(0x66000000); c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + textSize * 0.36f + 2, p);
        p.setColor(Color.WHITE); c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + textSize * 0.36f, p);
    }

    private void drawMiniPill(Canvas c, float l, float t, float r, float b, String label, int col) {
        rf.set(l, t, r, b); p.setColor(col); c.drawRoundRect(rf, 22, 22, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setColor(0x77FFFFFF);
        c.drawRoundRect(rf, 22, 22, p); p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(19f);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 7f, p);
    }

    private void drawTabButton(Canvas c, float l, float t, float r, float b, String label, boolean active) {
        rf.set(l, t, r, b); p.setColor(active ? 0xEE00B0FF : 0xAA162447); c.drawRoundRect(rf, 20, 20, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(active ? 3f : 1.5f);
        p.setColor(active ? Color.WHITE : 0x6640C4FF); c.drawRoundRect(rf, 20, 20, p); p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(23f);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 8f, p);
    }

    private void drawIconButton(Canvas c, float cx, float cy, float rad, String symbol, int bg) {
        p.setColor(bg); c.drawCircle(cx, cy, rad, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x77FFFFFF);
        c.drawCircle(cx, cy, rad, p); p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(26f);
        c.drawText(symbol, cx, cy + 9f, p);
    }

    // ==================== INPUT ====================

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), idx = e.getActionIndex();
        float tx = (e.getX(idx) - offsetX) / viewScale;
        float ty = (e.getY(idx) - offsetY) / viewScale;

        if (action == MotionEvent.ACTION_DOWN) {
            if (state == STATE_MENU) { handleMenuTap(tx, ty); return true; }
            if (state == STATE_MISSIONS) { handleMissionsTap(tx, ty); return true; }
            if (state == STATE_SHOP) { handleShopTap(tx, ty); return true; }
            if (state == STATE_PAUSED) { handlePauseTap(tx, ty); return true; }
            if (state == STATE_WIN || state == STATE_OVER) { handleResultTap(tx, ty, state == STATE_WIN); return true; }
            if (state == STATE_PLAYING) {
                if (Math.hypot(tx - (VW - 118f), ty - 68f) < 42f) {
                    boolean nextMute = !(save.muteMusic && save.muteSfx);
                    save.muteMusic = nextMute; save.muteSfx = nextMute; save.save();
                    sound.applyMuteState(); return true;
                }
                if (Math.hypot(tx - (VW - 56f), ty - 68f) < 42f) {
                    state = STATE_PAUSED; sound.playClick(); return true;
                }
                if (save.nukes > 0 && Math.hypot(tx - 82f, ty - (VH - 92f)) < 72f) {
                    triggerNuke(); return true;
                }
                draggingPointerId = e.getPointerId(idx);
                dragStartX = tx; dragStartY = ty;
                dragShipStartX = px; dragShipStartY = py;
                return true;
            }
        } else if (action == MotionEvent.ACTION_MOVE && state == STATE_PLAYING) {
            int pIdx = e.findPointerIndex(draggingPointerId);
            if (pIdx >= 0) {
                float curX = (e.getX(pIdx) - offsetX) / viewScale;
                float curY = (e.getY(pIdx) - offsetY) / viewScale;
                targetPx = Math.max(52f, Math.min(VW - 52f, dragShipStartX + (curX - dragStartX) * 1.1f));
                targetPy = Math.max(360f, Math.min(VH - 95f, dragShipStartY + (curY - dragStartY) * 1.1f));
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            if (e.getPointerId(idx) == draggingPointerId) draggingPointerId = -1;
            return true;
        }
        return true;
    }

    private void handleMenuTap(float tx, float ty) {
        if (inRect(tx, ty, 92f, 480f, VW - 92f, 592f)) { sound.playClick(); startMission(save.getHighestUnlockedMission()); }
        else if (inRect(tx, ty, 92f, 620f, VW - 92f, 720f)) { sound.playClick(); missionPage = (save.getHighestUnlockedMission() - 1) / 6; state = STATE_MISSIONS; }
        else if (inRect(tx, ty, 92f, 748f, VW - 92f, 848f)) { sound.playClick(); shopTab = 0; shopSubPage = 0; state = STATE_SHOP; }
        else if (inRect(tx, ty, 65f, VH - 108f, 225f, VH - 46f)) { save.muteMusic = !save.muteMusic; save.save(); sound.applyMuteState(); sound.playClick(); }
        else if (inRect(tx, ty, 245f, VH - 108f, 405f, VH - 46f)) { save.muteSfx = !save.muteSfx; save.save(); sound.playClick(); }
        else if (inRect(tx, ty, 425f, VH - 108f, 560f, VH - 46f)) { save.vibrate = !save.vibrate; save.save(); sound.playClick(); }
        else if (inRect(tx, ty, 580f, VH - 108f, VW - 35f, VH - 46f)) {
            sound.playClick();
            try { getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL))); } catch (Exception ignored) {}
        }
    }

    private void handleMissionsTap(float tx, float ty) {
        if (inRect(tx, ty, 160f, VH - 116f, VW - 160f, VH - 36f)) { sound.playClick(); state = STATE_MENU; return; }
        if (inRect(tx, ty, 55f, VH - 216f, VW * 0.5f - 18f, VH - 140f)) { missionPage = 0; sound.playClick(); return; }
        if (inRect(tx, ty, VW * 0.5f + 18f, VH - 216f, VW - 55f, VH - 140f)) { missionPage = 1; sound.playClick(); return; }
        if (inRect(tx, ty, 50f, 126f, 250f, 182f)) { save.difficulty = 0; save.save(); sound.playClick(); return; }
        if (inRect(tx, ty, 260f, 126f, 460f, 182f)) { save.difficulty = 1; save.save(); sound.playClick(); return; }
        if (inRect(tx, ty, 470f, 126f, VW - 50f, 182f)) { save.difficulty = 2; save.save(); sound.playClick(); return; }
        for (int idx = 0; idx < 6; idx++) {
            int m = missionPage * 6 + idx + 1;
            float by = 266f + idx * 130f;
            if (Math.abs(ty - by) < 58f && tx >= 40f && tx <= VW - 40f) {
                if (save.isMissionOpen(m)) { sound.playClick(); startMission(m); }
                return;
            }
        }
    }

    private void handleShopTap(float tx, float ty) {
        if (inRect(tx, ty, 160f, VH - 112f, VW - 160f, VH - 34f)) { sound.playClick(); state = STATE_MENU; return; }
        if (inRect(tx, ty, 36f, 130f, 248f, 190f)) { shopTab = 0; shopSubPage = 0; sound.playClick(); return; }
        if (inRect(tx, ty, 258f, 130f, 462f, 190f)) { shopTab = 1; shopSubPage = 0; sound.playClick(); return; }
        if (inRect(tx, ty, 472f, 130f, VW - 36f, 190f)) { shopTab = 2; sound.playClick(); return; }
        if (shopTab == 0) {
            if (inRect(tx, ty, 140f, VH - 212f, VW - 140f, VH - 138f)) { shopSubPage = 1 - shopSubPage; sound.playClick(); return; }
            for (int idx = 0; idx < 5; idx++) {
                int i = shopSubPage * 5 + idx; float by = 285f + idx * 150f;
                if (Math.abs(ty - by) < 66f) {
                    boolean owned = save.isPlaneUnlocked(i);
                    if (owned && tx > VW - 220f && save.planeUpgrades[i] < 10) {
                        int cost = save.planeUpgrades[i] * 180;
                        if (save.coins >= cost) { save.coins -= cost; save.planeUpgrades[i]++; save.save(); sound.playPowerup(); }
                    } else if (owned) { save.selPlane = i; save.save(); sound.playClick(); }
                    else if (save.coins >= GameAssets.PLANE_PRICES[i]) { save.coins -= GameAssets.PLANE_PRICES[i]; save.unlockPlane(i); save.selPlane = i; save.save(); sound.playPowerup(); }
                    return;
                }
            }
        } else if (shopTab == 1) {
            if (inRect(tx, ty, 140f, VH - 212f, VW - 140f, VH - 138f)) { shopSubPage = 1 - shopSubPage; sound.playClick(); return; }
            for (int idx = 0; idx < 5; idx++) {
                int i = shopSubPage * 5 + idx; float by = 285f + idx * 150f;
                if (Math.abs(ty - by) < 66f) {
                    boolean owned = save.isWeaponUnlocked(i);
                    if (owned && tx > VW - 220f && save.weaponLevels[i] < 12) {
                        int cost = 120 + save.weaponLevels[i] * 95;
                        if (save.coins >= cost) { save.coins -= cost; save.weaponLevels[i]++; save.save(); sound.playPowerup(); }
                    } else if (owned) { save.activeWeapon = i; save.save(); sound.playClick(); }
                    else if (save.coins >= WeaponSystem.UNLOCK_COST[i]) { save.coins -= WeaponSystem.UNLOCK_COST[i]; save.unlockWeapon(i); save.activeWeapon = i; save.save(); sound.playPowerup(); }
                    return;
                }
            }
        } else {
            if (Math.abs(ty - 310f) < 78f && save.coins >= 180) { save.coins -= 180; save.nukes++; save.save(); sound.playPowerup(); }
            else if (Math.abs(ty - 505f) < 78f && save.satellites < 4) {
                int cost = 450 + save.satellites * 400;
                if (save.coins >= cost) { save.coins -= cost; save.satellites++; save.save(); sound.playPowerup(); }
            } else if (Math.abs(ty - 700f) < 78f && save.keys >= 1) {
                save.keys--; save.coins += 120; save.nukes++; save.save(); sound.playPowerup();
            }
        }
    }

    private void handlePauseTap(float tx, float ty) {
        if (inRect(tx, ty, 155f, 505f, VW - 155f, 595f)) { sound.playClick(); state = STATE_PLAYING; }
        else if (inRect(tx, ty, 155f, 620f, VW - 155f, 710f)) { sound.playClick(); startMission(curMission); }
        else if (inRect(tx, ty, 155f, 735f, VW - 155f, 825f)) { sound.playClick(); state = STATE_MENU; sound.playMenuMusic(); }
    }

    private void handleResultTap(float tx, float ty, boolean isWin) {
        if (isWin && curMission < SaveData.NUM_MISSIONS && inRect(tx, ty, 130f, 735f, VW - 130f, 825f)) { sound.playClick(); startMission(curMission + 1); }
        else if (inRect(tx, ty, 130f, 845f, VW - 130f, 925f)) { sound.playClick(); startMission(curMission); }
        else if (inRect(tx, ty, 130f, 945f, VW - 130f, 1020f)) { sound.playClick(); missionPage = (curMission - 1) / 6; state = STATE_MISSIONS; sound.playMenuMusic(); }
    }

    public boolean handleBack() {
        if (state == STATE_PLAYING) { state = STATE_PAUSED; sound.playClick(); return true; }
        if (state == STATE_PAUSED) { state = STATE_PLAYING; sound.playClick(); return true; }
        if (state == STATE_SHOP || state == STATE_MISSIONS || state == STATE_WIN || state == STATE_OVER) {
            state = STATE_MENU; sound.playMenuMusic(); sound.playClick(); return true;
        }
        return false;
    }

    private static boolean inRect(float x, float y, float l, float t, float r, float b) {
        return x >= l && x <= r && y >= t && y <= b;
    }
}
