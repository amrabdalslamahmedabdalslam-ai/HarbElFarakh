package com.mygame.space;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/**
 * High-polish 60 FPS Chicken Invaders arcade engine using a virtual 720x1280
 * coordinate space, delta-time physics, layered glow VFX, and crisp Arabic UI.
 */
public class GameView extends View {
    static {
        System.loadLibrary("native-lib");
    }
    public native float nativeStep(float dt);
    public native void nativeCreate();
    public native void nativeDestroy();
    public native void nativeSpawnExplosion(float x, float y, int color, int particleCount, int kind);
    public native void nativeSpawnText(float x, float y, String text, int color, float size);
    public native void nativeClearEntities();
    public native void nativeAddBullet(float x, float y, float vx, float vy, float dmg, int wep, int pierceLeft, boolean fromSat);
    public native void nativeAddEgg(float x, float y, float vx, float vy, boolean red);
    public native void nativeAddPickup(float x, float y, float vx, float vy, int kind, int wepIdx);
    public native void nativeAddRock(float x, float y, float vx, float vy, float radius, float rot, float rotSpeed, float hp);
    public native void nativeAddParticle(float x, float y, float vx, float vy, float life, float maxLife, float size, int color, int kind);
    public native void nativeAddLightningArc(float x1, float y1, float x2, float y2, float life, int color);
    public native void nativeAddFloatingText(float x, float y, float vy, float life, float maxLife, float size, int color, String text);
    public native void nativeAddStar(float x, float y, float z, float prevX, float prevY);
    public native void nativeAddChicken(float x, float y, float vx, float vy, float hp, int kind, boolean shielded, float hitFlash, float squawkTimer, float recoilY, float recoilTilt, boolean diving, float diveVx, float diveVy, float diveCooldown);
    public native void nativeFireWeapon(int wep, int wepLvl, float px, float py, float planeBonusPower);
    public native void nativeSyncChickens(Object[] chickenArray);
    public static final float VW = WaveFactory.VW; // 720
    public static final float VH = WaveFactory.VH; // 1280

    private static final int STATE_MENU = 0;
    private static final int STATE_PLAYING = 1;
    private static final int STATE_SHOP = 2;
    private static final int STATE_LEVELS = 3;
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
    private int lvlPage = 0;      // 0..9
    private int shopTab = 0;      // 0=ships, 1=weapons, 2=gear
    private int shopSubPage = 0;  // 0..1

    // Current run state
    private int curLvl = 1;
    private int curWave = 0;
    private int totalWaves = 2;
    private int score = 0;
    private int runCoins = 0;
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
    private String bannerText = "";
    private boolean bannerDanger = false;
    private float waveClearDelay = 0f;
    private float resultAnim = 0f;
    private int earnedStars = 0;
    private boolean newHighScore = false;

    // Player state
    private float px = VW * 0.5f, py = VH - 200f;
    private float targetPx = VW * 0.5f, targetPy = VH - 200f;
    private float bankAngle = 0f;
    private float fireTimer = 0f;
    private float heat = 0f;
    private boolean overheated = false;
    private float bossLaserHitCd = 0f;
    private float eggSpawnTimer = 1.5f;
    private float rockSpawnTimer = 2.0f;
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
    private static class Pickup {
        float x, y, vx, vy, rot;
        int kind;    // 0=drumstick, 1=weapon gift, 2=shield, 3=nuke, 4=key
        int wepIdx;  // if kind==1
    }
    private static class Rock {
        float x, y, vx, vy, radius, rot, rotSpeed, hp;
    }
    private static class Particle {
        float x, y, vx, vy, life, maxLife, size, rot, rotSpd;
        int color, kind; // 0=spark, 1=feather, 2=ring, 3=smoke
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
    private final ArrayList<Pickup> pickups = new ArrayList<>();
    private final ArrayList<Rock> rocks = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<LightningArc> arcs = new ArrayList<>();
    private final ArrayList<FloatingText> texts = new ArrayList<>();
    private final ArrayList<Star> stars = new ArrayList<>();
    private WaveFactory.Boss boss = null;

    // Reusable drawing primitives
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint addP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private LinearGradient goldBtnGrad, greenBtnGrad, blueBtnGrad, redBtnGrad, panelGrad;

    public GameView(Context ctx, SaveData save, SoundManager sound) {
        super(ctx);
        this.save = save;
        this.sound = sound;
        this.assets = new GameAssets(ctx);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        addP.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));

        goldBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFFFFE066, 0xFFFF9800, Shader.TileMode.CLAMP);
        greenBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFF00E676, 0xFF00A152, Shader.TileMode.CLAMP);
        blueBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFF40C4FF, 0xFF0277BD, Shader.TileMode.CLAMP);
        redBtnGrad = new LinearGradient(0, 0, 0, 80, 0xFFFF5252, 0xFFC62828, Shader.TileMode.CLAMP);
        panelGrad = new LinearGradient(0, 0, 0, 260, 0xDD111C3D, 0xDD0A1026, Shader.TileMode.CLAMP);
        nativeCreate();

        for (int i = 0; i < 85; i++) {
            Star s = new Star();
            resetStar(s, true);
            stars.add(s);
        }
        lvlPage = Math.max(0, Math.min(9, (save.getHighestUnlockedLevel() - 1) / 10));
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
            nativeStep(dt);
            update(dt);
            invalidate();
            postOnAnimation(this);
        }
    };

    public void pauseLoop() {
        running = false;
        removeCallbacks(frameTick);
        if (state == STATE_PLAYING) {
            state = STATE_PAUSED;
        }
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

    private void startLevel(int lvl) {
        curLvl = Math.max(1, Math.min(100, lvl));
        curWave = 0;
        totalWaves = WaveFactory.getWavesInLevel(curLvl);
        score = 0;
        runCoins = 0;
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
        rockSpawnTimer = 1.8f;
        newHighScore = false;

        px = VW * 0.5f;
        py = VH - 205f;
        targetPx = px;
        targetPy = py;
        bankAngle = 0f;
        draggingPointerId = -1;

        bullets.clear();
        eggs.clear();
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
        warpTimer = 0.85f;
        waveClearDelay = 0f;
        bannerText = WaveFactory.getWaveBanner(curLvl, waveIdx);
        bannerDanger = WaveFactory.isBossWave(curLvl, waveIdx);
        bannerTimer = bannerDanger ? 2.4f : 1.75f;
        eggs.clear();
        rocks.clear();
        nativeClearEntities();

        if (bannerDanger) {
            boss = WaveFactory.createBoss(curLvl);
            sound.playLevelMusic(curLvl, true);
            sound.vibrate(110);
            sound.playCluck();
        } else {
            boss = null;
            WaveFactory.populateWave(chickens, curLvl, waveIdx, rng);
            // Sync chickens to C++ for authoritative state
            for (int i = 0; i < chickens.size(); i++) {
                WaveFactory.Chicken ch = chickens.get(i);
                nativeAddChicken(
                    ch.x, ch.y,
                    ch.vx, ch.vy,
                    ch.hp, ch.kind,
                    ch.shielded,
                    ch.hitFlash,
                    ch.squawkTimer,
                    ch.recoilY,
                    ch.recoilTilt,
                    ch.diving,
                    ch.diveVx, ch.diveVy,
                    ch.diveCooldown
                );
            }
            sound.playLevelMusic(curLvl, false);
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
        for (WaveFactory.Chicken ch : chickens) {
            killChickenRewards(ch, false);
            spawnExplosion(ch.x, ch.y, 0xFFFFD54F, 8, ch.kind == 1 ? 0xFFF44336 : Color.WHITE);
        }
        chickens.clear();

        if (boss != null) {
            float dmg = getPlanePower(save.selPlane) * 26f + 450f;
            if (boss.shellHp > 0f) {
                boss.shellHp = 0f;
                spawnExplosion(boss.x, boss.y, 0xFFFFF8E1, 28, Color.WHITE);
                spawnText(boss.x, boss.y - 60f, "انكسرت القشرة!", 0xFFFFD740, 34f);
            } else {
                boss.hp -= dmg;
                boss.hitFlash = 0.25f;
                spawnExplosion(boss.x, boss.y, 0xFFFF5252, 34, 0xFFFFD54F);
            }
            if (boss.hp <= 0f) {
                handleBossDefeated();
            }
        }
    }

    private void update(float dt) {
        time += dt;
        float starSpeed = (state == STATE_PLAYING ? 290f : 130f) + (warpTimer > 0 ? 1150f : 0f);
        bgScrollY += (state == STATE_PLAYING ? 52f : 26f) * dt + (warpTimer > 0 ? 220f * dt : 0f);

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
            resultAnim = Math.min(2.5f, resultAnim + dt * 2.2f);
            updateParticles(dt);
            updateTexts(dt);
            return;
        }
        if (state != STATE_PLAYING) return;

        // Smooth ship movement & bank roll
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

        // Heat & Auto-fire weapons
        int wep = save.activeWeapon;
        int wepLvl = save.weaponLevels[wep];
        float coolRate = overheated ? 34f : 13.5f;
        heat = Math.max(0f, heat - coolRate * dt);
        if (overheated && heat <= 18f) {
            overheated = false;
            spawnText(px, py - 82f, "جاهز!", 0xFF00E676, 26f);
        }

        fireTimer -= dt;
        if (!overheated && fireTimer <= 0f && bannerTimer < 1.3f) {
            fireWeapon(wep, wepLvl);
            fireTimer = WeaponSystem.getFireInterval(wep, wepLvl, save.selPlane);
            heat += WeaponSystem.getHeatGain(wep, wepLvl, save.planeUpgrades[save.selPlane]);
            if (heat >= 100f) {
                heat = 100f;
                overheated = true;
                spawnText(px, py - 84f, "سخونة زائدة!", 0xFFFF5252, 28f);
                sound.playEgg();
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
                    sb.x = sp[0];
                    sb.y = sp[1] - 10f;
                    sb.vx = 0f;
                    sb.vy = -1250f;
                    sb.dmg = getPlanePower(save.selPlane) * 0.52f;
                    sb.wep = wep;
                    sb.pierceLeft = 0;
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
        updatePickups(dt);
        updateParticles(dt);
        updateArcs(dt);
        updateTexts(dt);

        // Check wave completion
        if (boss == null && chickens.isEmpty() && state == STATE_PLAYING) {
            waveClearDelay += dt;
            if (waveClearDelay >= 0.75f) {
                if (curWave + 1 < totalWaves) {
                    beginWave(curWave + 1);
                } else {
                    finishVictory();
                }
            }
        }
    }

    private float[] getSatPos(int idx) {
        float ang = time * 2.4f + idx * (float) (Math.PI * 2.0 / Math.max(1, save.satellites));
        float rx = 74f + (idx >= 2 ? 18f : 0f);
        float ry = 22f;
        return new float[]{px + (float) Math.cos(ang) * rx, py + 8f + (float) Math.sin(ang) * ry};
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
            if (wep == 0 || wep == 7) {
                b.vx = spread * (wep == 7 ? 110f : 65f);
            } else if (wep == 5) {
                b.vx = spread * 95f;
            } else if (wep == 6) {
                b.vx = spread * 35f;
            } else {
                b.vx = spread * 28f;
            }
            b.vy = -speed;
            b.dmg = dmg;
            b.wep = wep;
            b.pierceLeft = pierce ? 2 : 0;
            b.rot = (wep == 9) ? rng.nextFloat() * 360f : 0f;
            bullets.add(b);
            nativeAddBullet(b.x, b.y, b.vx, b.vy, b.dmg, b.wep, b.pierceLeft, b.fromSat);
        }
        sound.playLaser3D(wep, px);
    }

    private void updateBullets(float dt) {
        for (Iterator<Bullet> it = bullets.iterator(); it.hasNext(); ) {
            Bullet b = it.next();
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.wep == 5) { // Photon gentle flutter
                b.x += (float) Math.sin(time * 22f + b.y * 0.03f) * 90f * dt;
            }
            if (b.wep == 9) { // Spinning forks
                b.rot += 540f * dt;
            }
            if (b.y < -80f || b.x < -60f || b.x > VW + 60f) {
                it.remove();
                continue;
            }

            boolean consumed = false;
            // Check chickens
            for (Iterator<WaveFactory.Chicken> ci = chickens.iterator(); ci.hasNext(); ) {
                WaveFactory.Chicken ch = ci.next();
                if (Math.abs(b.x - ch.x) < 38f && Math.abs(b.y - ch.y) < 36f) {
                    damageChicken(ch, ci, b.dmg, b.wep, b.x, b.y);
                    if (b.pierceLeft > 0) {
                        b.pierceLeft--;
                    } else {
                        consumed = true;
                        break;
                    }
                }
            }
            if (consumed) {
                it.remove();
                continue;
            }

            // Check boss
            if (boss != null && boss.y > 40f) {
                float hitR = boss.shellHp > 0f ? 112f : 96f;
                if (Math.abs(b.x - boss.x) < hitR && Math.abs(b.y - boss.y) < hitR) {
                    damageBoss(b.dmg, b.x, b.y);
                    it.remove();
                    continue;
                }
            }

            // Check asteroids (destructible for bonus coins!)
            for (Iterator<Rock> ri = rocks.iterator(); ri.hasNext(); ) {
                Rock rk = ri.next();
                float dx = b.x - rk.x, dy = b.y - rk.y;
                if (dx * dx + dy * dy < (rk.radius + 12f) * (rk.radius + 12f)) {
                    rk.hp -= b.dmg;
                    spawnSpark(b.x, b.y, 0xFFFFAB70, 3);
                    if (rk.hp <= 0f) {
                        spawnExplosion(rk.x, rk.y, 0xFFFF8A65, 12, 0xFF8D6E63);
                        addCoins(12);
                        score += 60;
                        sound.playBoom3D(rk.x, rk.y, 0.8f);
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
            dmg *= 0.45f;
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
                ft.color = (ch.kind == 1) ? 0xFFFF8A80 : (ch.kind == 2 ? 0xFFB3E5FC : (ch.kind == 5 ? 0xFFFFF59D : Color.WHITE));
                ft.kind = 1;
                particles.add(ft);
            }
        }

        // Chain lightning arcs to nearest neighbor!
        if (WeaponSystem.isChainLightning(wep) && !chickens.isEmpty()) {
            WaveFactory.Chicken best = null;
            float bestD2 = 175f * 175f;
            for (WaveFactory.Chicken other : chickens) {
                if (other == ch) continue;
                float d2 = (other.x - ch.x) * (other.x - ch.x) + (other.y - ch.y) * (other.y - ch.y);
                if (d2 < bestD2) {
                    bestD2 = d2;
                    best = other;
                }
            }
            if (best != null) {
                best.hp -= dmg * 0.45f;
                best.hitFlash = 0.06f;
                LightningArc arc = new LightningArc();
                arc.x1 = ch.x; arc.y1 = ch.y;
                arc.x2 = best.x; arc.y2 = best.y;
                arc.life = 0.14f;
                arc.color = 0xFF40E8FF;
                arcs.add(arc);
            }
        }

        // Plasma splash damage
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
        combo++;
        comboTimer = 2.4f;
        int mult = Math.min(8, 1 + combo / 4);
        int baseCoin = (ch.kind == 5 ? 45 : (ch.kind == 4 ? 22 : (ch.kind == 1 ? 16 : 10))) + curLvl;
        int earned = baseCoin * Math.min(3, 1 + (mult - 1) / 3);
        addCoins(earned);
        score += (ch.kind == 5 ? 350 : 120) * mult;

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
                // Golden chicken guarantees weapon gift or nuke or key!
                spawnPickup(ch.x, ch.y, roll < 55 ? 1 : (roll < 82 ? 4 : 3));
            } else if (roll < 16) {
                spawnPickup(ch.x, ch.y, 1); // Weapon gift!
            } else if (roll < 21) {
                spawnPickup(ch.x, ch.y, 2); // Shield orb
            } else if (roll < 24) {
                spawnPickup(ch.x, ch.y, 3); // Nuke pickup
            } else if (roll < 62) {
                spawnPickup(ch.x, ch.y, 0); // Delicious drumstick!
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
            shakeMag = 18f;
            sound.playCluck3D(boss.x, boss.y, 2.9f);
            spawnText(boss.x, boss.y - 95f, "غضب الزعيم!", 0xFFFF1744, 34f);
        }
        if (boss.hp <= 0f) {
            handleBossDefeated();
        }
    }

    private void handleBossDefeated() {
        if (boss == null) return;
        float bx = boss.x, by = boss.y;
        boss = null;
        int reward = 110 + curLvl * 24;
        addCoins(reward);
        score += 2500 + curLvl * 250;
        save.totalKills += 5;
        shakeMag = 36f;
        nukeFlash = 0.7f;
        sound.playNuke();
        spawnRing(bx, by, 0xFFFFD740, 380f, 0.65f);
        spawnExplosion(bx, by, 0xFFFF9800, 48, Color.WHITE);
        for (int i = 0; i < 6; i++) {
            spawnPickup(bx + (rng.nextFloat() - 0.5f) * 120f, by + (rng.nextFloat() - 0.5f) * 60f, i == 0 ? 4 : 0);
        }
        eggs.clear();
        rocks.clear();
        waveClearDelay = 0f;
    }

    private void updateChickens(float dt) {
        if (chickens.isEmpty()) return;
        int pattern = WaveFactory.pickPattern(curLvl, curWave);
        float swayX = (float) Math.sin(time * (1.2f + curLvl * 0.015f)) * 42f;
        float bob = (float) Math.sin(time * 2.1f) * 16f;

        // Clear any stray dead chickens killed by splash/lightning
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

            // Frost shield cycle
            if (ch.kind == 2) {
                ch.shieldTimer += dt;
                ch.shielded = (ch.shieldTimer % 5.5f) < 1.9f;
            }

            if (ch.enterT < 1f) {
                if (ch.enterDelay > 0f) {
                    ch.enterDelay -= dt;
                } else {
                    ch.enterT = Math.min(1f, ch.enterT + dt * 1.55f);
                }
                float ease = 1f - (1f - ch.enterT) * (1f - ch.enterT) * (1f - ch.enterT);
                ch.x = ch.startX + (ch.homeX + swayX - ch.startX) * ease;
                ch.y = ch.startY + (ch.homeY - ch.startY) * ease;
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
                if (pattern == 2) { // Sine wave serpent
                    ty += (float) Math.sin(time * 2.8f + ch.homeX * 0.02f) * 32f;
                } else if (pattern == 3) { // Gentle orbital breathing
                    float dx = ch.homeX - VW * 0.5f, dy = ch.homeY - 340f;
                    double ang = time * 0.55f;
                    float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
                    tx = VW * 0.5f + dx * cos - dy * sin * 0.45f;
                    ty = 340f + dx * sin * 0.35f + dy * cos;
                } else {
                    ty += bob * 0.6f + (float) Math.sin(ch.phase * 1.7f) * 6f;
                }
                ch.x = Math.max(48f, Math.min(VW - 48f, tx));
                ch.y = ty;

                // Green diver chickens occasionally swoop at player!
                if (ch.kind == 3 && curLvl >= 3) {
                    ch.diveCooldown -= dt;
                    if (ch.diveCooldown <= 0f) {
                        ch.diving = true;
                        ch.diveCooldown = 5.5f + rng.nextFloat() * 4.5f;
                        float dx = px - ch.x, dy = py - ch.y;
                        float len = Math.max(1f, (float) Math.hypot(dx, dy));
                        float spd = 290f + curLvl * 2.5f;
                        ch.diveVx = (dx / len) * spd * 0.65f;
                        ch.diveVy = 190f + curLvl * 2f;
                    }
                }
            }

            // Collide diving chicken with player
            if (Math.abs(ch.x - px) < 48f && Math.abs(ch.y - py) < 48f) {
                hurtPlayer();
                ch.diving = false;
                ch.y = -90f;
                ch.enterT = 0.05f;
            }
        }

        // Egg laying cadence
        eggSpawnTimer -= dt;
        if (eggSpawnTimer <= 0f) {
            float rate = Math.max(0.45f, 1.48f - curLvl * 0.011f);
            eggSpawnTimer = rate;
            WaveFactory.Chicken shooter = chickens.get(rng.nextInt(chickens.size()));
            if (shooter.enterT >= 0.9f && shooter.y > 40f && shooter.y < VH - 300f) {
                boolean red = (shooter.kind == 1 && rng.nextInt(3) == 0);
                spawnEgg(shooter.x, shooter.y + 30f, 0f, 220f + curLvl * 2.2f, red);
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

        // Smooth entrance glide
        if (boss.y < boss.entryY) {
            boss.y += 220f * dt;
            if (boss.y >= boss.entryY) boss.y = boss.entryY;
            return;
        }

        float speed = (boss.enraged ? 185f : 125f) + Math.min(80f, curLvl * 0.8f);
        boss.x += boss.dir * speed * dt;
        if (boss.x > VW - 135f) {
            boss.x = VW - 135f;
            boss.dir = -1f;
        } else if (boss.x < 135f) {
            boss.x = 135f;
            boss.dir = 1f;
        }
        boss.y = boss.entryY + (float) Math.sin(time * 1.8f) * 20f;

        // Frost shield cycle for Boss type 2 & 3
        if (boss.type == 2 || (boss.type == 3 && boss.enraged)) {
            boss.shieldTimer += dt;
            boss.shielded = (boss.shieldTimer % 6.2f) < 1.65f;
        } else {
            boss.shielded = false;
        }

        // Laser beam cycle for Cyborg & Golden Boss
        if (boss.type == 1 || boss.type == 3) {
            boss.laserCycle = (boss.laserCycle + dt) % 5.0f;
            if (boss.laserCycle > 3.3f && boss.laserCycle < 4.7f) {
                if (Math.abs(px - boss.x) < 42f && bossLaserHitCd <= 0f) {
                    hurtPlayer();
                    bossLaserHitCd = 0.7f;
                }
            }
        }

        // Spread egg volleys
        boss.attackTimer -= dt;
        if (boss.attackTimer <= 0f) {
            boss.attackTimer = boss.enraged ? 0.68f : 1.05f;
            int shots = boss.enraged ? 4 : 2;
            for (int i = 0; i < shots; i++) {
                float off = (i - (shots - 1) * 0.5f) * 58f;
                float vx = (i - (shots - 1) * 0.5f) * (boss.enraged ? 62f : 25f);
                boolean red = (boss.type == 0 || boss.type == 3) && (i == 0 || i == shots - 1);
                spawnEgg(boss.x + off, boss.y + 82f, vx, 250f + curLvl * 2f, red);
            }
        }
    }

    private void updateRocks(float dt) {
        int pattern = WaveFactory.pickPattern(curLvl, curWave);
        if (pattern == 6 && boss == null && !chickens.isEmpty()) {
            rockSpawnTimer -= dt;
            if (rockSpawnTimer <= 0f) {
                rockSpawnTimer = Math.max(0.65f, 1.35f - curLvl * 0.008f);
                Rock rk = new Rock();
                rk.x = 60f + rng.nextFloat() * (VW - 120f);
                rk.y = -60f;
                rk.vx = (rng.nextFloat() - 0.5f) * 65f;
                rk.vy = 260f + rng.nextFloat() * 140f + curLvl * 2f;
                rk.radius = 28f + rng.nextFloat() * 22f;
                rk.rot = rng.nextFloat() * 360f;
                rk.rotSpeed = (rng.nextFloat() - 0.5f) * 140f;
                rk.hp = 60f + curLvl * 10f;
                rocks.add(rk);
            }
        }
        for (Iterator<Rock> it = rocks.iterator(); it.hasNext(); ) {
            Rock rk = it.next();
            rk.x += rk.vx * dt;
            rk.y += rk.vy * dt;
            rk.rot += rk.rotSpeed * dt;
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
            e.vy += 320f * dt;
            e.x += e.vx * dt;
            e.y += e.vy * dt;
            if (Math.abs(e.x - px) < 38f && Math.abs(e.y - py) < 42f) {
                spawnExplosion(e.x, e.y, e.red ? 0xFFFF3D3D : 0xFFFFF8E1, 10, Color.WHITE);
                hurtPlayer();
                it.remove();
                continue;
            }
            if (e.y > VH + 20f) {
                if (e.red && Math.abs(e.x - px) < 110f && py > VH - 280f) {
                    spawnRing(e.x, VH - 25f, 0xFFFF3D3D, 110f, 0.35f);
                    hurtPlayer();
                }
                it.remove();
            }
        }
    }

    private void spawnPickup(float x, float y, int kind) {
        Pickup pk = new Pickup();
        pk.x = x;
        pk.y = y;
        pk.vx = (rng.nextFloat() - 0.5f) * 190f;
        pk.vy = -210f - rng.nextFloat() * 90f;
        pk.rot = rng.nextFloat() * 360f;
        pk.kind = kind;
        pk.wepIdx = (kind == 1) ? rng.nextInt(WeaponSystem.COUNT) : 0;
        pickups.add(pk);
    }

    private void updatePickups(float dt) {
        for (Iterator<Pickup> it = pickups.iterator(); it.hasNext(); ) {
            Pickup pk = it.next();
            pk.vy = Math.min(280f, pk.vy + 460f * dt);
            pk.x += pk.vx * dt;
            pk.y += pk.vy * dt;
            pk.rot += pk.vx * 1.1f * dt;
            if (pk.x < 32f) { pk.x = 32f; pk.vx = Math.abs(pk.vx) * 0.7f; }
            if (pk.x > VW - 32f) { pk.x = VW - 32f; pk.vx = -Math.abs(pk.vx) * 0.7f; }

            // Gentle magnet pull when close to player
            float dx = px - pk.x, dy = py - pk.y;
            float dist = (float) Math.hypot(dx, dy);
            if (dist < 140f && dist > 1f) {
                float pull = (1f - dist / 140f) * 420f;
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
        if (pk.kind == 0) { // Drumstick!
            save.food++;
            addCoins(14);
            score += 90;
            spawnText(pk.x, pk.y - 20f, "+15$", 0xFFFFCC70, 24f);
            if (save.food >= 25) {
                save.food -= 25;
                save.keys++;
                save.nukes++;
                spawnText(px, py - 90f, "مفتاح + نووي!", 0xFFFFD740, 32f);
                spawnRing(px, py, 0xFFFFD740, 120f, 0.45f);
            }
        } else if (pk.kind == 1) { // Weapon Gift Box!
            int w = pk.wepIdx;
            save.unlockWeapon(w);
            if (save.activeWeapon == w) {
                if (save.weaponLevels[w] < 12) save.weaponLevels[w]++;
                spawnText(px, py - 90f, WeaponSystem.NAMES[w] + " Lv." + save.weaponLevels[w] + "!", WeaponSystem.COLORS[w], 30f);
            } else {
                save.activeWeapon = w;
                spawnText(px, py - 90f, "سلاح: " + WeaponSystem.NAMES[w] + "!", WeaponSystem.COLORS[w], 30f);
            }
            score += 220;
            spawnRing(px, py, WeaponSystem.COLORS[w], 95f, 0.35f);
        } else if (pk.kind == 2) { // Shield
            shieldTimer = Math.max(shieldTimer, 5.5f);
            spawnText(px, py - 90f, "درع حماية!", 0xFF00E5FF, 30f);
        } else if (pk.kind == 3) { // Nuke
            save.nukes++;
            spawnText(px, py - 90f, "قنبلة نووية +1", 0xFFFF5252, 30f);
        } else if (pk.kind == 4) { // Golden Key
            save.keys++;
            addCoins(50);
            spawnText(px, py - 90f, "مفتاح ذهبي +1", 0xFFFFD740, 30f);
        }
        save.save();
    }

    private void hurtPlayer() {
        if (shieldTimer > 0f || state != STATE_PLAYING) return;
        lives--;
        hitsTaken++;
        combo = 0;
        shieldTimer = 2.2f;
        playerHitFlash = 0.25f;
        dmgVignette = 0.85f;
        shakeMag = 28f;
        sound.playHit();
        spawnRing(px, py, 0xFFFF2A4A, 120f, 0.4f);
        spawnExplosion(px, py, 0xFFFF5252, 18, 0xFFFFD54F);
        if (lives <= 0) {
            finishGameOver();
        }
    }

    private void addCoins(int amount) {
        save.coins += amount;
        runCoins += amount;
    }

    private void finishVictory() {
        int bonus = 40 + curLvl * 12;
        addCoins(bonus);
        score += 500 + (hitsTaken == 0 ? 1000 : 0);
        earnedStars = (hitsTaken == 0) ? 3 : (hitsTaken == 1 ? 2 : 1);
        if (earnedStars > save.starsEarned[curLvl]) {
            save.starsEarned[curLvl] = earnedStars;
        }
        if (score > save.highScore) {
            save.highScore = score;
            newHighScore = true;
        }
        save.save();
        resultAnim = 0f;
        state = STATE_WIN;
        sound.playWin();
        spawnRing(px, py, 0xFFFFD740, 260f, 0.7f);
    }

    private void finishGameOver() {
        if (score > save.highScore) {
            save.highScore = score;
            newHighScore = true;
        }
        save.save();
        resultAnim = 0f;
        state = STATE_OVER;
    }

    private void spawnSpark(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            if (particles.size() > 260) break;
            Particle pt = new Particle();
            pt.x = x; pt.y = y;
            float ang = rng.nextFloat() * 6.283f;
            float spd = 80f + rng.nextFloat() * 240f;
            pt.vx = (float) Math.cos(ang) * spd;
            pt.vy = (float) Math.sin(ang) * spd;
            pt.maxLife = 0.22f + rng.nextFloat() * 0.22f;
            pt.life = pt.maxLife;
            pt.size = 3f + rng.nextFloat() * 4f;
            pt.color = color;
            pt.kind = 0;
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
            pt.vx = (rng.nextFloat() - 0.5f) * 280f;
            pt.vy = -80f - rng.nextFloat() * 160f;
            pt.maxLife = 0.75f + rng.nextFloat() * 0.55f;
            pt.life = pt.maxLife;
            pt.rot = rng.nextFloat() * 360f;
            pt.rotSpd = (rng.nextFloat() - 0.5f) * 420f;
            pt.color = featherCol;
            pt.kind = 1;
            particles.add(pt);
        }
    }

    private void spawnRing(float x, float y, int color, float targetR, float duration) {
        Particle pt = new Particle();
        pt.x = x; pt.y = y;
        pt.size = targetR;
        pt.maxLife = duration;
        pt.life = duration;
        pt.color = color;
        pt.kind = 2;
        particles.add(pt);
    }

    private void spawnText(float x, float y, String text, int color, float size) {
        if (texts.size() > 28) texts.remove(0);
        FloatingText ft = new FloatingText();
        ft.x = Math.max(90f, Math.min(VW - 90f, x));
        ft.y = Math.max(120f, y);
        ft.vy = -78f;
        ft.maxLife = 0.85f;
        ft.life = ft.maxLife;
        ft.color = color;
        ft.size = size;
        ft.text = text;
        texts.add(ft);
    }

    private void updateParticles(float dt) {
        for (Iterator<Particle> it = particles.iterator(); it.hasNext(); ) {
            Particle pt = it.next();
            pt.life -= dt;
            if (pt.life <= 0f) { it.remove(); continue; }
            if (pt.kind == 0) {
                pt.x += pt.vx * dt; pt.y += pt.vy * dt;
                pt.vx *= 0.94f; pt.vy *= 0.94f;
            } else if (pt.kind == 1) { // Feather drift & flutter
                pt.x += pt.vx * dt + (float) Math.sin(time * 9f + pt.rot) * 45f * dt;
                pt.y += pt.vy * dt;
                pt.vy += 260f * dt;
                pt.vx *= 0.96f;
                pt.rot += pt.rotSpd * dt;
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
            ft.life -= dt;
            ft.y += ft.vy * dt;
            ft.vy *= 0.95f;
            if (ft.life <= 0f) it.remove();
        }
    }

    // ==================== RENDERING ====================

    @Override
    protected void onDraw(Canvas c) {
        int sw = getWidth(), sh = getHeight();
        if (sw <= 0 || sh <= 0) return;

        // Compute aspect-fit transform for crisp consistent layout on every phone
        viewScale = Math.min(sw / VW, sh / VH);
        offsetX = (sw - VW * viewScale) * 0.5f;
        offsetY = (sh - VH * viewScale) * 0.5f;

        // Paint full-bleed galaxy background across entire screen (no ugly black bars!)
        int bgIdx = (state == STATE_MENU) ? 0 :
                (state == STATE_LEVELS ? (lvlPage / 2) : WaveFactory.getBackgroundIndex(curLvl));
        c.drawColor(0xFF040718);
        c.save();
        float coverScale = Math.max(sw / VW, sh / VH);
        c.translate((sw - VW * coverScale) * 0.5f, (sh - VH * coverScale) * 0.5f);
        c.scale(coverScale, coverScale);
        assets.drawBackground(c, bgIdx, VW, VH, bgScrollY);
        c.restore();

        // Enter virtual 720x1280 space
        c.save();
        c.translate(offsetX, offsetY);
        c.scale(viewScale, viewScale);

        if (shakeMag > 0f && state == STATE_PLAYING) {
            c.translate((rng.nextFloat() - 0.5f) * shakeMag, (rng.nextFloat() - 0.5f) * shakeMag);
        }

        // Dynamic 3D starfield (streaks during hyperspace warp!)
        drawStars(c);

        if (state == STATE_MENU) {
            drawMenuScreen(c);
        } else if (state == STATE_LEVELS) {
            drawLevelsScreen(c);
        } else if (state == STATE_SHOP) {
            drawShopScreen(c);
        } else {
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

        // Boss laser beam warning & firing beam
        if (boss != null && (boss.type == 1 || boss.type == 3) && boss.laserCycle > 2.3f && boss.laserCycle < 4.7f) {
            if (boss.laserCycle <= 3.3f) {
                // Telegraph charging line
                float a = 0.35f + 0.45f * (float) Math.sin(time * 36f);
                p.setColor(Color.argb((int) (a * 255), 255, 60, 80));
                p.setStrokeWidth(4f);
                c.drawLine(boss.x, boss.y + 60f, boss.x, VH, p);
            } else {
                // Full epic laser beam!
                p.setColor(0x55FF0044);
                c.drawRect(boss.x - 42f, boss.y + 60f, boss.x + 42f, VH, p);
                p.setColor(0xCCFF3D68);
                c.drawRect(boss.x - 22f, boss.y + 60f, boss.x + 22f, VH, p);
                p.setColor(0xFFFFFFFF);
                c.drawRect(boss.x - 9f, boss.y + 60f, boss.x + 9f, VH, p);
            }
        }

        // Player bullets with blazing additive glow
        for (Bullet b : bullets) {
            drawBullet(c, b);
        }

        // Chain lightning arcs
        for (LightningArc arc : arcs) {
            float alpha = Math.max(0f, arc.life / 0.14f);
            p.setColor(arc.color);
            p.setAlpha((int) (alpha * 255));
            p.setStrokeWidth(5f);
            path.reset();
            path.moveTo(arc.x1, arc.y1);
            float mx = (arc.x1 + arc.x2) * 0.5f + (rng.nextFloat() - 0.5f) * 38f;
            float my = (arc.y1 + arc.y2) * 0.5f + (rng.nextFloat() - 0.5f) * 38f;
            path.lineTo(mx, my);
            path.lineTo(arc.x2, arc.y2);
            p.setStyle(Paint.Style.STROKE);
            c.drawPath(path, p);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(2f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setAlpha(255);
        }

        // Asteroids
        for (Rock rk : rocks) {
            assets.drawAsteroid(c, rk.x, rk.y, rk.radius, rk.rot);
        }

        // Chickens
        for (WaveFactory.Chicken ch : chickens) {
            float hpRatio = ch.maxHp > 0 ? Math.max(0f, ch.hp / ch.maxHp) : 1f;
            float sq = Math.min(1f, ch.squawkTimer / 0.24f);
            assets.drawChicken(c, ch.x, ch.y + ch.recoilY, 1.04f, ch.kind, ch.phase, hpRatio, ch.shielded, ch.hitFlash > 0f, sq, ch.recoilTilt, ch.diving);
        }

        // Boss
        if (boss != null) {
            float shellRatio = boss.shellMax > 0f ? Math.max(0f, boss.shellHp / boss.shellMax) : 0f;
            float chargeRatio = (boss.laserCycle > 2.3f && boss.laserCycle <= 3.3f) ? (boss.laserCycle - 2.3f) :
                    (boss.laserCycle > 3.3f && boss.laserCycle < 4.7f ? 1f : 0f);
            float bsq = Math.min(1f, boss.squawkTimer / 0.22f);
            assets.drawBoss(c, boss.x, boss.y + boss.recoilY, boss.type, boss.phase, shellRatio, boss.shielded, boss.hitFlash > 0f, chargeRatio, bsq, boss.recoilTilt);
        }

        // Eggs
        for (Egg e : eggs) {
            assets.drawEgg(c, e.x, e.y, e.red, time);
        }

        // Pickups (drumsticks, gifts, orbs)
        for (Pickup pk : pickups) {
            if (pk.kind == 0) assets.drawDrumstick(c, pk.x, pk.y, pk.rot, 1.05f);
            else if (pk.kind == 1) assets.drawGiftBox(c, pk.x, pk.y, WeaponSystem.COLORS[pk.wepIdx], time, WeaponSystem.BADGES[pk.wepIdx]);
            else assets.drawPowerOrb(c, pk.x, pk.y, pk.kind - 2, time);
        }

        // Orbiting satellites behind/beside ship
        for (int s = 0; s < save.satellites; s++) {
            float[] sp = getSatPos(s);
            assets.drawSatellite(c, sp[0], sp[1], wepCol, time);
        }

        // Player ship (slight blink while invincible)
        boolean blinkSkip = shieldTimer > 0f && playerHitFlash <= 0f && ((int) (time * 18f) % 2 == 0) && shieldTimer < 2.2f;
        if (!blinkSkip) {
            assets.drawShip(c, px, py, save.selPlane, bankAngle, 1.05f, time, shieldTimer > 0f, wepCol, playerHitFlash > 0f);
        }

        // Particles & Feathers & Rings
        for (Particle pt : particles) {
            float t = pt.life / pt.maxLife;
            if (pt.kind == 0) {
                p.setColor(pt.color);
                p.setAlpha((int) (t * 255));
                c.drawCircle(pt.x, pt.y, pt.size * t, p);
                p.setAlpha(255);
            } else if (pt.kind == 1) {
                assets.drawFeather(c, pt.x, pt.y, pt.rot, t, pt.color);
            } else if (pt.kind == 2) {
                float rad = pt.size * (1f - t * 0.85f);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.5f, 8f * t));
                p.setColor(pt.color);
                p.setAlpha((int) (t * 220));
                c.drawCircle(pt.x, pt.y, rad, p);
                p.setStyle(Paint.Style.FILL);
                p.setAlpha(255);
            }
        }

        // Floating combat texts
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        for (FloatingText ft : texts) {
            float t = ft.life / ft.maxLife;
            p.setTextSize(ft.size);
            p.setColor(Color.BLACK);
            p.setAlpha((int) (t * 180));
            c.drawText(ft.text, ft.x + 2, ft.y + 2, p);
            p.setColor(ft.color);
            p.setAlpha((int) (t * 255));
            c.drawText(ft.text, ft.x, ft.y, p);
        }
        p.setAlpha(255);
        p.setFakeBoldText(false);

        // Nuke flash & red hit vignette
        if (nukeFlash > 0f) {
            c.drawColor(Color.argb((int) (nukeFlash * 220f), 255, 250, 230));
        }
        if (dmgVignette > 0f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(42f);
            p.setColor(Color.argb((int) (dmgVignette * 190f), 255, 25, 45));
            c.drawRect(0, 0, VW, VH, p);
            p.setStyle(Paint.Style.FILL);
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

        c.save();
        c.translate(b.x, b.y);
        c.scale(sc, sc);
        if (b.wep == 0) { // Ion bolt
            p.setColor(col);
            rf.set(-6, -20, 6, 18);
            c.drawRoundRect(rf, 6, 6, p);
            p.setColor(Color.WHITE);
            rf.set(-2.5f, -15, 2.5f, 10);
            c.drawRoundRect(rf, 3, 3, p);
        } else if (b.wep == 1) { // Neutron diamond
            p.setColor(col);
            path.reset();
            path.moveTo(0, -24); path.lineTo(9, 0); path.lineTo(0, 18); path.lineTo(-9, 0); path.close();
            c.drawPath(path, p);
            p.setColor(Color.WHITE);
            c.drawCircle(0, -4, 4f, p);
        } else if (b.wep == 2) { // Laser lance
            p.setColor(col);
            c.drawRect(-5, -34, 5, 28, p);
            p.setColor(Color.WHITE);
            c.drawRect(-2, -32, 2, 24, p);
        } else if (b.wep == 3) { // Lightning bolt
            p.setColor(col);
            p.setStrokeWidth(4.5f);
            path.reset();
            path.moveTo(0, -24); path.lineTo(6, -6); path.lineTo(-6, 6); path.lineTo(2, 22);
            p.setStyle(Paint.Style.STROKE);
            c.drawPath(path, p);
            p.setColor(Color.WHITE);
            p.setStrokeWidth(2f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        } else if (b.wep == 4) { // Boron rail slug
            p.setColor(col);
            rf.set(-8, -28, 8, 22);
            c.drawRoundRect(rf, 7, 7, p);
            p.setColor(Color.WHITE);
            rf.set(-3.5f, -22, 3.5f, 14);
            c.drawRoundRect(rf, 3, 3, p);
        } else if (b.wep == 5) { // Photon wave
            p.setColor(col);
            rf.set(-14, -10, 14, 12);
            c.drawArc(rf, 180, 180, false, p);
            p.setColor(Color.WHITE);
            c.drawOval(-6, -12, 6, 4, p);
        } else if (b.wep == 6) { // Positron stream
            p.setColor(col);
            c.drawOval(-6, -26, 6, 16, p);
            p.setColor(Color.WHITE);
            c.drawOval(-3, -20, 3, 10, p);
        } else if (b.wep == 7) { // Vulcan tracer
            p.setColor(col);
            rf.set(-4.5f, -18, 4.5f, 14);
            c.drawRoundRect(rf, 4, 4, p);
            p.setColor(Color.WHITE);
            c.drawCircle(0, -10, 3.2f, p);
        } else if (b.wep == 8) { // Plasma orb
            p.setColor(col);
            c.drawCircle(0, 0, 13.5f, p);
            p.setColor(Color.WHITE);
            c.drawCircle(0, 0, 6.5f, p);
        } else { // Utensil Poker fork!
            c.rotate(b.rot);
            p.setColor(0xFFE0E6EE);
            c.drawRect(-2.5f, -6, 2.5f, 18, p);
            c.drawRect(-8, -10, 8, -4, p);
            c.drawRect(-8, -22, -5.5f, -9, p);
            c.drawRect(-1.2f, -24, 1.2f, -9, p);
            c.drawRect(5.5f, -22, 8, -9, p);
        }
        c.restore();
    }

    private void drawHUD(Canvas c) {
        // Top translucent bar
        p.setColor(0x88081128);
        c.drawRoundRect(14, 14, VW - 14, 114, 24, 24, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x5540C4FF);
        c.drawRoundRect(14, 14, VW - 14, 114, 24, 24, p);
        p.setStyle(Paint.Style.FILL);

        // Lives as mini ships (top-left)
        for (int i = 0; i < Math.min(8, lives); i++) {
            float lx = 44f + i * 28f;
            float ly = 45f;
            p.setColor(0xFFFF3D5E);
            path.reset();
            path.moveTo(lx, ly - 10);
            path.lineTo(lx - 9, ly + 8);
            path.lineTo(lx, ly + 4);
            path.lineTo(lx + 9, ly + 8);
            path.close();
            c.drawPath(path, p);
        }

        // Heat bar beneath lives
        float hbX = 32f, hbY = 66f, hbW = 205f, hbH = 14f;
        p.setColor(0xAA0A1633);
        c.drawRoundRect(hbX, hbY, hbX + hbW, hbY + hbH, 7, 7, p);
        float hRatio = Math.min(1f, heat / 100f);
        int hCol = overheated ? (((int) (time * 14f) % 2 == 0) ? 0xFFFF1744 : 0xFFFF8A80)
                : (hRatio > 0.72f ? 0xFFFF9100 : (hRatio > 0.45f ? 0xFFFFEA00 : 0xFF00E676));
        p.setColor(hCol);
        c.drawRoundRect(hbX, hbY, hbX + hbW * hRatio, hbY + hbH, 7, 7, p);

        // Active weapon badge
        int wep = save.activeWeapon;
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(19f);
        p.setColor(WeaponSystem.COLORS[wep]);
        p.setFakeBoldText(true);
        c.drawText(WeaponSystem.NAMES[wep] + " Lv." + save.weaponLevels[wep], 32f, 102f, p);

        // Center Score + Level/Wave + Combo
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(28f);
        c.drawText(String.valueOf(score), VW * 0.5f, 48f, p);
        p.setColor(0xFF80D8FF);
        p.setTextSize(19f);
        c.drawText("مرحلة " + curLvl + " • م " + (curWave + 1) + "/" + totalWaves, VW * 0.5f, 76f, p);
        if (combo >= 4) {
            int mult = Math.min(8, 1 + combo / 4);
            p.setColor(0xFFFFD740);
            p.setTextSize(21f);
            c.drawText("🔥 كومبو x" + mult, VW * 0.5f, 103f, p);
        } else {
            p.setColor(0xFFFFE066);
            p.setTextSize(19f);
            c.drawText(save.coins + "$", VW * 0.5f, 103f, p);
        }

        // Top-right Mute & Pause pill buttons
        drawIconButton(c, VW - 118f, 64f, 34f, save.muteMusic && save.muteSfx ? "🔇" : "🔊", 0xAA1C2E57);
        drawIconButton(c, VW - 56f, 64f, 34f, "⏸", 0xAA1C2E57);
        p.setFakeBoldText(false);

        // Boss HP bar
        if (boss != null) {
            float bx = 90f, by = 132f, bw = VW - 180f, bh = 22f;
            p.setColor(0xCC0D1633);
            c.drawRoundRect(bx - 4, by - 4, bx + bw + 4, by + bh + 4, 13, 13, p);
            float ratio = boss.shellHp > 0f ? (boss.shellHp / boss.shellMax) : Math.max(0f, boss.hp / boss.maxHp);
            p.setColor(boss.shellHp > 0f ? 0xFFFFF8E1 : (boss.shielded ? 0xFF40C4FF : (boss.enraged ? 0xFFFF1744 : 0xFF00E676)));
            c.drawRoundRect(bx, by, bx + bw * ratio, by + bh, 10, 10, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(Color.WHITE);
            p.setTextSize(20f);
            p.setFakeBoldText(true);
            c.drawText(boss.name + (boss.shellHp > 0f ? " (القشرة)" : ""), VW * 0.5f, by + bh + 24f, p);
            p.setFakeBoldText(false);
        }

        // Dramatic Wave / Boss banner
        if (bannerTimer > 0f) {
            float alpha = Math.min(1f, bannerTimer * 1.6f);
            p.setColor(bannerDanger ? Color.argb((int) (alpha * 195), 180, 10, 30) : Color.argb((int) (alpha * 170), 10, 25, 75));
            c.drawRoundRect(70f, VH * 0.36f, VW - 70f, VH * 0.36f + 98f, 28, 28, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(bannerDanger ? 0xFFFFD740 : 0xFF40C4FF);
            p.setAlpha((int) (alpha * 255));
            c.drawRoundRect(70f, VH * 0.36f, VW - 70f, VH * 0.36f + 98f, 28, 28, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(42f);
            p.setFakeBoldText(true);
            p.setColor(bannerDanger ? 0xFFFFEA00 : Color.WHITE);
            p.setAlpha((int) (alpha * 255));
            c.drawText(bannerText, VW * 0.5f, VH * 0.36f + 63f, p);
            p.setAlpha(255);
            p.setFakeBoldText(false);
        }

        // Bottom-left Nuke button with glowing pulse
        if (save.nukes > 0) {
            float nx = 82f, ny = VH - 92f;
            float pulse = 1f + 0.05f * (float) Math.sin(time * 7f);
            assets.drawGlow(c, assets.glowRed, nx, ny, 70f * pulse, 120);
            p.setColor(0xEEB71C1C);
            c.drawCircle(nx, ny, 52f * pulse, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4f);
            p.setColor(0xFFFFD54F);
            c.drawCircle(nx, ny, 50f * pulse, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(Color.WHITE);
            p.setFakeBoldText(true);
            p.setTextSize(28f);
            c.drawText("🚀", nx, ny - 2f, p);
            p.setTextSize(20f);
            c.drawText("نووي " + save.nukes, nx, ny + 26f, p);
            p.setFakeBoldText(false);
        }

        // Bottom-right Food / Keys / Satellites pill
        p.setColor(0x99081128);
        c.drawRoundRect(VW - 220f, VH - 92f, VW - 18f, VH - 26f, 20, 20, p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(20f);
        p.setFakeBoldText(true);
        p.setColor(0xFFFFD54F);
        c.drawText("🍗 " + save.food + "/25  🔑 " + save.keys, VW - 119f, VH - 62f, p);
        p.setColor(0xFF80D8FF);
        c.drawText("🛰️ " + save.satellites + "/4  •  " + save.coins + "$", VW - 119f, VH - 36f, p);
        p.setFakeBoldText(false);
    }

    private void drawMenuScreen(Canvas c) {
        // Decorative orbiting chickens & cruising hero ship
        for (int i = 0; i < 4; i++) {
            float ang = time * 0.7f + i * 1.57f;
            float cx = VW * 0.5f + (float) Math.cos(ang) * 230f;
            float cy = 240f + (float) Math.sin(ang) * 48f;
            assets.drawChicken(c, cx, cy, 0.85f, i % 3, time + i, 1f, false, false);
        }
        assets.drawShip(c, px, py, save.selPlane, bankAngle, 1.25f, time, false,
                WeaponSystem.COLORS[save.activeWeapon], false);

        // Glowing Title Card
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        assets.drawGlow(c, assets.glowGold, VW * 0.5f, 155f, 170f, 70);
        p.setTextSize(78f);
        p.setColor(0xFF3E1800);
        c.drawText("حرب الفراخ", VW * 0.5f + 4, 175f, p);
        p.setColor(0xFFFFEA00);
        c.drawText("حرب الفراخ", VW * 0.5f, 170f, p);

        p.setTextSize(28f);
        p.setColor(0xFF80F5FF);
        c.drawText("إصدار المجرة المطور v13.5 • GeoAMR", VW * 0.5f, 218f, p);

        // Stats pill
        p.setColor(0xAA0A1635);
        c.drawRoundRect(58f, 325f, VW - 58f, 415f, 28, 28, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x8840C4FF);
        c.drawRoundRect(58f, 325f, VW - 58f, 415f, 28, 28, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(24f);
        p.setColor(0xFFFFD740);
        c.drawText("★ " + save.getTotalStars() + "/300   •   " + save.coins + "$   •   🚀 " + save.nukes, VW * 0.5f, 362f, p);
        p.setColor(0xFFE0F7FA);
        p.setTextSize(22f);
        c.drawText("الرتبة: " + save.getRankTitle() + "  |  أعلى نتيجة: " + save.highScore, VW * 0.5f, 396f, p);

        // Main glossy buttons
        int nextLvl = save.getHighestUnlockedLevel();
        drawGlossyButton(c, 110f, 485f, VW - 110f, 595f, "ابدأ المرحلة " + nextLvl + " ▶", greenBtnGrad, 38f);
        drawGlossyButton(c, 110f, 625f, VW - 110f, 725f, "خريطة المراحل (100)", blueBtnGrad, 34f);
        drawGlossyButton(c, 110f, 755f, VW - 110f, 855f, "المتجر والأسلحة والترقية", goldBtnGrad, 34f);

        // Quick settings row at bottom
        drawMiniPill(c, 65f, VH - 108f, 225f, VH - 46f, save.muteMusic ? "موسيقى: إيقاف" : "موسيقى: تشغيل",
                save.muteMusic ? 0xAA37474F : 0xCC0277BD);
        drawMiniPill(c, 245f, VH - 108f, 405f, VH - 46f, save.muteSfx ? "أصوات: إيقاف" : "أصوات: تشغيل",
                save.muteSfx ? 0xAA37474F : 0xCC00897B);
        drawMiniPill(c, 425f, VH - 108f, 560f, VH - 46f, save.vibrate ? "اهتزاز ✓" : "اهتزاز ✕",
                save.vibrate ? 0xCC6A1B9A : 0xAA37474F);
        drawMiniPill(c, 580f, VH - 108f, VW - 35f, VH - 46f, "تحديث 🔄", 0xCC1565C0);

        p.setFakeBoldText(false);
    }

    private void drawLevelsScreen(Canvas c) {
        int chapterIdx = lvlPage / 2;
        int accent = GameAssets.CHAPTER_ACCENTS[chapterIdx];

        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00);
        p.setTextSize(46f);
        c.drawText("خريطة المراحل", VW * 0.5f, 78f, p);
        p.setColor(accent);
        p.setTextSize(26f);
        c.drawText(GameAssets.CHAPTER_NAMES[chapterIdx] + "  •  صفحة " + (lvlPage + 1) + "/10", VW * 0.5f, 122f, p);
        p.setColor(0xFFE0F7FA);
        p.setTextSize(24f);
        c.drawText("النجوم: " + save.getTotalStars() + "/300  |  فلوسك: " + save.coins + "$", VW * 0.5f, 162f, p);

        for (int idx = 0; idx < 10; idx++) {
            int lvl = lvlPage * 10 + idx + 1;
            int col = idx % 2;
            int row = idx / 2;
            float bx = (col == 0) ? 200f : VW - 200f;
            float by = 270f + row * 146f;
            boolean open = save.isLevelOpen(lvl);
            boolean isBoss = (lvl % 5 == 0);

            rf.set(bx - 155f, by - 58f, bx + 155f, by + 58f);
            p.setColor(open ? (isBoss ? 0xDD4A1432 : 0xDD132450) : 0xBB1B2030);
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(isBoss && open ? 3.5f : 2f);
            p.setColor(open ? (isBoss ? 0xFFFFD54F : accent) : 0x55546E7A);
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.FILL);

            p.setTextSize(31f);
            p.setColor(open ? Color.WHITE : 0xFF78909C);
            String title = open ? ((isBoss ? "👑 زعيم " : "مرحلة ") + lvl) : "🔒 مقفول";
            c.drawText(title, bx, by - 8f, p);

            if (open) {
                int st = save.starsEarned[lvl];
                for (int s = 0; s < 3; s++) {
                    assets.drawStar(c, bx + (s - 1) * 38f, by + 26f, 14f, 6.5f,
                            (s < st) ? 0xFFFFEA00 : 0x5578909C, s < st);
                }
            }
        }

        drawGlossyButton(c, 55f, VH - 220f, VW * 0.5f - 18f, VH - 140f, "< السابق", blueBtnGrad, 30f);
        drawGlossyButton(c, VW * 0.5f + 18f, VH - 220f, VW - 55f, VH - 140f, "التالي >", blueBtnGrad, 30f);
        drawGlossyButton(c, 160f, VH - 118f, VW - 160f, VH - 36f, "رجوع للرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawShopScreen(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00);
        p.setTextSize(42f);
        c.drawText("المتجر والترقية", VW * 0.5f, 68f, p);
        p.setColor(0xFF80F5FF);
        p.setTextSize(24f);
        c.drawText(save.coins + "$  |  🚀 نووي: " + save.nukes + "  |  🔑 مفاتيح: " + save.keys + "  |  🛰️ " + save.satellites + "/4", VW * 0.5f, 108f, p);

        // 3 Tabs
        drawTabButton(c, 36f, 130f, 248f, 190f, "الطائرات", shopTab == 0);
        drawTabButton(c, 258f, 130f, 462f, 190f, "الأسلحة", shopTab == 1);
        drawTabButton(c, 472f, 130f, VW - 36f, 190f, "التجهيزات", shopTab == 2);

        if (shopTab == 0) {
            drawShipsShop(c);
        } else if (shopTab == 1) {
            drawWeaponsShop(c);
        } else {
            drawGearShop(c);
        }

        drawGlossyButton(c, 160f, VH - 112f, VW - 160f, VH - 34f, "رجوع للرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawShipsShop(Canvas c) {
        for (int idx = 0; idx < 5; idx++) {
            int i = shopSubPage * 5 + idx;
            float by = 285f + idx * 150f;
            boolean owned = save.isPlaneUnlocked(i);
            boolean eq = (save.selPlane == i);

            rf.set(34f, by - 66f, VW - 34f, by + 66f);
            p.setColor(eq ? 0xDD0B4230 : 0xDD111E44);
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(eq ? 3.5f : 2f);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0x8840C4FF : 0x5578909C));
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.FILL);

            assets.drawShip(c, 108f, by + 4f, i, (float) Math.sin(time * 2.2f + i) * 8f, 0.72f, time, false,
                    WeaponSystem.COLORS[save.activeWeapon], false);

            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(Color.WHITE);
            p.setTextSize(28f);
            c.drawText((i + 1) + ". " + GameAssets.PLANE_NAMES[i] + "  [Lv." + save.planeUpgrades[i] + "]", 180f, by - 22f, p);
            p.setColor(0xFFB3E5FC);
            p.setTextSize(20f);
            c.drawText("قوة: " + getPlanePower(i) + "  •  قلوب: " + GameAssets.PLANE_LIVES[i] + "  •  طلقات: +" + (GameAssets.PLANE_SHOTS[i] - 1), 180f, by + 8f, p);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0xFF80D8FF : 0xFFFFD740));
            p.setTextSize(22f);
            c.drawText(eq ? "✔ مجهزة حالياً" : (owned ? "اضغط للاختيار" : "شراء بـ " + GameAssets.PLANE_PRICES[i] + "$"), 180f, by + 42f, p);

            if (owned && save.planeUpgrades[i] < 10) {
                int cost = save.planeUpgrades[i] * 180;
                drawMiniPill(c, VW - 210f, by - 34f, VW - 52f, by + 34f, "ترقية " + cost + "$",
                        save.coins >= cost ? 0xEEFF8F00 : 0xAA455A64);
            }
        }
        drawGlossyButton(c, 140f, VH - 212f, VW - 140f, VH - 138f,
                shopSubPage == 0 ? "الطائرات (6-10) >" : "< الطائرات (1-5)", blueBtnGrad, 28f);
    }

    private void drawWeaponsShop(Canvas c) {
        for (int idx = 0; idx < 5; idx++) {
            int i = shopSubPage * 5 + idx;
            float by = 285f + idx * 150f;
            boolean owned = save.isWeaponUnlocked(i);
            boolean eq = (save.activeWeapon == i);
            int col = WeaponSystem.COLORS[i];

            rf.set(34f, by - 66f, VW - 34f, by + 66f);
            p.setColor(eq ? 0xDD1A2D4F : 0xDD101A3B);
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(eq ? 3.5f : 2f);
            p.setColor(eq ? col : 0x6640C4FF);
            c.drawRoundRect(rf, 24, 24, p);
            p.setStyle(Paint.Style.FILL);

            assets.drawGiftBox(c, 102f, by, col, time + i * 0.5f, WeaponSystem.BADGES[i]);

            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(col);
            p.setTextSize(28f);
            c.drawText(WeaponSystem.NAMES[i] + "  [Lv." + save.weaponLevels[i] + "/12]", 168f, by - 22f, p);
            p.setColor(0xFFE0F7FA);
            p.setTextSize(19f);
            String trait = WeaponSystem.isPiercing(i) ? "خارق للدروع" :
                    (WeaponSystem.isChainLightning(i) ? "برق متسلسل بين الفراخ" :
                            (WeaponSystem.isSplash(i) ? "انفجار واسع" : "نيران سريعة متطورة"));
            c.drawText(trait, 168f, by + 8f, p);
            p.setColor(eq ? 0xFF00E676 : (owned ? 0xFF80D8FF : 0xFFFFD740));
            p.setTextSize(22f);
            c.drawText(eq ? "✔ السلاح النشط" : (owned ? "اضغط للتجهيز" : "فتح بـ " + WeaponSystem.UNLOCK_COST[i] + "$"), 168f, by + 42f, p);

            if (owned && save.weaponLevels[i] < 12) {
                int cost = 120 + save.weaponLevels[i] * 95;
                drawMiniPill(c, VW - 210f, by - 34f, VW - 52f, by + 34f, "تطوير " + cost + "$",
                        save.coins >= cost ? 0xEE00ACC1 : 0xAA455A64);
            }
        }
        drawGlossyButton(c, 140f, VH - 212f, VW - 140f, VH - 138f,
                shopSubPage == 0 ? "الأسلحة (6-10) >" : "< الأسلحة (1-5)", blueBtnGrad, 28f);
    }

    private void drawGearShop(Canvas c) {
        drawGearCard(c, 310f, "🚀 قنبلة نووية (+1)", "تمسح الشاشة بالكامل وتدمر قشرة الزعيم!", "شراء 180$", save.coins >= 180, 0xFFFF5252);
        drawGearCard(c, 505f, "🛰️ قمر صناعي مرافق", "يطلق نيران متزامنة مع سلاحك (" + save.satellites + "/4)",
                save.satellites >= 4 ? "مكتمل" : "شراء " + (450 + save.satellites * 400) + "$",
                save.satellites < 4 && save.coins >= (450 + save.satellites * 400), 0xFF00E5FF);
        drawGearCard(c, 700f, "🔑 صندوق المفاتيح (1 مفتاح)", "احصل على +120$ و +1 قنبلة نووية فوراً!",
                save.keys >= 1 ? "استبدال" : "تحتاج مفتاح", save.keys >= 1, 0xFFFFD740);
    }

    private void drawGearCard(Canvas c, float by, String title, String desc, String btn, boolean canBuy, int col) {
        rf.set(42f, by - 78f, VW - 42f, by + 78f);
        p.setColor(0xDD111E44);
        c.drawRoundRect(rf, 26, 26, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(col);
        c.drawRoundRect(rf, 26, 26, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(col);
        p.setTextSize(32f);
        c.drawText(title, VW * 0.5f, by - 26f, p);
        p.setColor(0xFFE0F7FA);
        p.setTextSize(22f);
        c.drawText(desc, VW * 0.5f, by + 10f, p);
        drawMiniPill(c, VW * 0.5f - 135f, by + 28f, VW * 0.5f + 135f, by + 68f, btn, canBuy ? 0xEE00A152 : 0xAA455A64);
    }

    private void drawPauseOverlay(Canvas c) {
        c.drawColor(0xAA040818);
        rf.set(100f, 340f, VW - 100f, 920f);
        p.setShader(panelGrad);
        c.drawRoundRect(rf, 36, 36, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFF40C4FF);
        c.drawRoundRect(rf, 36, 36, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setColor(0xFFFFEA00);
        p.setTextSize(50f);
        c.drawText("إيقاف مؤقت", VW * 0.5f, 435f, p);

        drawGlossyButton(c, 160f, 495f, VW - 160f, 585f, "متابعة اللعب ▶", greenBtnGrad, 34f);
        drawGlossyButton(c, 160f, 610f, VW - 160f, 700f, "إعادة المرحلة ↻", blueBtnGrad, 32f);
        drawGlossyButton(c, 160f, 725f, VW - 160f, 815f, "القائمة الرئيسية", redBtnGrad, 32f);
        p.setFakeBoldText(false);
    }

    private void drawResultOverlay(Canvas c, boolean isWin) {
        c.drawColor(0xB8040818);
        rf.set(78f, 290f, VW - 78f, 975f);
        p.setShader(panelGrad);
        c.drawRoundRect(rf, 36, 36, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        p.setColor(isWin ? 0xFF00E676 : 0xFFFF5252);
        c.drawRoundRect(rf, 36, 36, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setColor(isWin ? 0xFF00E676 : 0xFFFF5252);
        p.setTextSize(54f);
        c.drawText(isWin ? "انتصار رائع!" : "انتهت المحاولة!", VW * 0.5f, 388f, p);

        if (isWin) {
            for (int s = 0; s < 3; s++) {
                float pop = Math.max(0.01f, Math.min(1f, (resultAnim - s * 0.35f) * 2.2f));
                assets.drawStar(c, VW * 0.5f + (s - 1) * 98f, 472f, 42f * pop, 19f * pop,
                        (s < earnedStars) ? 0xFFFFEA00 : 0x5578909C, s < earnedStars);
            }
        }

        p.setColor(Color.WHITE);
        p.setTextSize(30f);
        c.drawText("النقاط: " + score + (newHighScore ? "  🏆 رقم قياسي!" : ""), VW * 0.5f, 565f, p);
        p.setColor(0xFFFFD740);
        c.drawText("المكافأة: +" + runCoins + "$", VW * 0.5f, 616f, p);
        p.setColor(0xFF80D8FF);
        p.setTextSize(25f);
        c.drawText("أعلى نتيجة: " + save.highScore, VW * 0.5f, 660f, p);

        if (isWin && curLvl < 100) {
            drawGlossyButton(c, 145f, 705f, VW - 145f, 795f, "المرحلة التالية ▶", greenBtnGrad, 34f);
        }
        drawGlossyButton(c, 145f, 815f, VW - 145f, 895f, "إعادة المرحلة ↻", blueBtnGrad, 30f);
        drawGlossyButton(c, 145f, 910f, VW - 145f, 965f, "الرئيسية", redBtnGrad, 26f);
        p.setFakeBoldText(false);
    }

    private void drawGlossyButton(Canvas c, float l, float t, float r, float b, String label,
                                  LinearGradient grad, float textSize) {
        rf.set(l, t + 5, r, b + 5);
        p.setColor(0x66000000);
        c.drawRoundRect(rf, 34, 34, p);

        rf.set(l, t, r, b);
        c.save();
        c.translate(0, t);
        rf.set(l, 0, r, b - t);
        p.setShader(grad);
        c.drawRoundRect(rf, 34, 34, p);
        p.setShader(null);
        p.setColor(0x44FFFFFF);
        rf.set(l + 14, 6, r - 14, (b - t) * 0.44f);
        c.drawRoundRect(rf, 24, 24, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(0x88FFFFFF);
        rf.set(l, 0, r, b - t);
        c.drawRoundRect(rf, 34, 34, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();

        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(textSize);
        p.setColor(0x66000000);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + textSize * 0.36f + 2, p);
        p.setColor(Color.WHITE);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + textSize * 0.36f, p);
    }

    private void drawMiniPill(Canvas c, float l, float t, float r, float b, String label, int col) {
        rf.set(l, t, r, b);
        p.setColor(col);
        c.drawRoundRect(rf, 22, 22, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(0x77FFFFFF);
        c.drawRoundRect(rf, 22, 22, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.WHITE);
        p.setTextSize(19f);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 7f, p);
    }

    private void drawTabButton(Canvas c, float l, float t, float r, float b, String label, boolean active) {
        rf.set(l, t, r, b);
        p.setColor(active ? 0xEE00B0FF : 0xAA162447);
        c.drawRoundRect(rf, 20, 20, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(active ? 3f : 1.5f);
        p.setColor(active ? Color.WHITE : 0x6640C4FF);
        c.drawRoundRect(rf, 20, 20, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.WHITE);
        p.setTextSize(24f);
        c.drawText(label, (l + r) * 0.5f, (t + b) * 0.5f + 9f, p);
    }

    private void drawIconButton(Canvas c, float cx, float cy, float rad, String symbol, int bg) {
        p.setColor(bg);
        c.drawCircle(cx, cy, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x77FFFFFF);
        c.drawCircle(cx, cy, rad, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.WHITE);
        p.setTextSize(26f);
        c.drawText(symbol, cx, cy + 9f, p);
    }

    // ==================== INPUT HANDLING ====================

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        float tx = (e.getX(idx) - offsetX) / viewScale;
        float ty = (e.getY(idx) - offsetY) / viewScale;

        if (action == MotionEvent.ACTION_DOWN) {
            if (state == STATE_MENU) {
                handleMenuTap(tx, ty);
                return true;
            }
            if (state == STATE_LEVELS) {
                handleLevelsTap(tx, ty);
                return true;
            }
            if (state == STATE_SHOP) {
                handleShopTap(tx, ty);
                return true;
            }
            if (state == STATE_PAUSED) {
                handlePauseTap(tx, ty);
                return true;
            }
            if (state == STATE_WIN || state == STATE_OVER) {
                handleResultTap(tx, ty, state == STATE_WIN);
                return true;
            }
            if (state == STATE_PLAYING) {
                // Mute button
                if (Math.hypot(tx - (VW - 118f), ty - 64f) < 42f) {
                    boolean nextMute = !(save.muteMusic && save.muteSfx);
                    save.muteMusic = nextMute;
                    save.muteSfx = nextMute;
                    save.save();
                    sound.applyMuteState();
                    return true;
                }
                // Pause button
                if (Math.hypot(tx - (VW - 56f), ty - 64f) < 42f) {
                    state = STATE_PAUSED;
                    sound.playClick();
                    return true;
                }
                // Nuke button
                if (save.nukes > 0 && Math.hypot(tx - 82f, ty - (VH - 92f)) < 72f) {
                    triggerNuke();
                    return true;
                }
                // Start smooth relative ship dragging
                draggingPointerId = e.getPointerId(idx);
                dragStartX = tx;
                dragStartY = ty;
                dragShipStartX = px;
                dragShipStartY = py;
                return true;
            }
        } else if (action == MotionEvent.ACTION_MOVE && state == STATE_PLAYING) {
            int pIdx = e.findPointerIndex(draggingPointerId);
            if (pIdx >= 0) {
                float curX = (e.getX(pIdx) - offsetX) / viewScale;
                float curY = (e.getY(pIdx) - offsetY) / viewScale;
                targetPx = Math.max(52f, Math.min(VW - 52f, dragShipStartX + (curX - dragStartX) * 1.08f));
                targetPy = Math.max(360f, Math.min(VH - 95f, dragShipStartY + (curY - dragStartY) * 1.08f));
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (e.getPointerId(idx) == draggingPointerId) {
                draggingPointerId = -1;
            }
            return true;
        }
        return true;
    }

    private void handleMenuTap(float tx, float ty) {
        if (inRect(tx, ty, 110f, 485f, VW - 110f, 595f)) {
            sound.playClick();
            startLevel(save.getHighestUnlockedLevel());
        } else if (inRect(tx, ty, 110f, 625f, VW - 110f, 725f)) {
            sound.playClick();
            lvlPage = Math.max(0, Math.min(9, (save.getHighestUnlockedLevel() - 1) / 10));
            state = STATE_LEVELS;
        } else if (inRect(tx, ty, 110f, 755f, VW - 110f, 855f)) {
            sound.playClick();
            shopTab = 0;
            shopSubPage = 0;
            state = STATE_SHOP;
        } else if (inRect(tx, ty, 65f, VH - 108f, 225f, VH - 46f)) {
            save.muteMusic = !save.muteMusic;
            save.save();
            sound.applyMuteState();
            sound.playClick();
        } else if (inRect(tx, ty, 245f, VH - 108f, 405f, VH - 46f)) {
            save.muteSfx = !save.muteSfx;
            save.save();
            sound.playClick();
        } else if (inRect(tx, ty, 425f, VH - 108f, 560f, VH - 46f)) {
            save.vibrate = !save.vibrate;
            save.save();
            sound.playClick();
        } else if (inRect(tx, ty, 580f, VH - 108f, VW - 35f, VH - 46f)) {
            sound.playClick();
            try {
                getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)));
            } catch (Exception ignored) {}
        }
    }

    private void handleLevelsTap(float tx, float ty) {
        if (inRect(tx, ty, 160f, VH - 118f, VW - 160f, VH - 36f)) {
            sound.playClick();
            state = STATE_MENU;
            return;
        }
        if (inRect(tx, ty, 55f, VH - 220f, VW * 0.5f - 18f, VH - 140f)) {
            if (lvlPage > 0) lvlPage--;
            sound.playClick();
            return;
        }
        if (inRect(tx, ty, VW * 0.5f + 18f, VH - 220f, VW - 55f, VH - 140f)) {
            if (lvlPage < 9) lvlPage++;
            sound.playClick();
            return;
        }
        for (int idx = 0; idx < 10; idx++) {
            int lvl = lvlPage * 10 + idx + 1;
            int col = idx % 2;
            int row = idx / 2;
            float bx = (col == 0) ? 200f : VW - 200f;
            float by = 270f + row * 146f;
            if (Math.abs(tx - bx) < 158f && Math.abs(ty - by) < 60f) {
                if (save.isLevelOpen(lvl)) {
                    sound.playClick();
                    startLevel(lvl);
                }
                return;
            }
        }
    }

    private void handleShopTap(float tx, float ty) {
        if (inRect(tx, ty, 160f, VH - 112f, VW - 160f, VH - 34f)) {
            sound.playClick();
            state = STATE_MENU;
            return;
        }
        if (inRect(tx, ty, 36f, 130f, 248f, 190f)) { shopTab = 0; shopSubPage = 0; sound.playClick(); return; }
        if (inRect(tx, ty, 258f, 130f, 462f, 190f)) { shopTab = 1; shopSubPage = 0; sound.playClick(); return; }
        if (inRect(tx, ty, 472f, 130f, VW - 36f, 190f)) { shopTab = 2; sound.playClick(); return; }

        if (shopTab == 0) {
            if (inRect(tx, ty, 140f, VH - 212f, VW - 140f, VH - 138f)) {
                shopSubPage = 1 - shopSubPage;
                sound.playClick();
                return;
            }
            for (int idx = 0; idx < 5; idx++) {
                int i = shopSubPage * 5 + idx;
                float by = 285f + idx * 150f;
                if (Math.abs(ty - by) < 66f) {
                    boolean owned = save.isPlaneUnlocked(i);
                    if (owned && tx > VW - 220f && save.planeUpgrades[i] < 10) {
                        int cost = save.planeUpgrades[i] * 180;
                        if (save.coins >= cost) {
                            save.coins -= cost;
                            save.planeUpgrades[i]++;
                            save.save();
                            sound.playPowerup();
                        }
                    } else if (owned) {
                        save.selPlane = i;
                        save.save();
                        sound.playClick();
                    } else if (save.coins >= GameAssets.PLANE_PRICES[i]) {
                        save.coins -= GameAssets.PLANE_PRICES[i];
                        save.unlockPlane(i);
                        save.selPlane = i;
                        save.save();
                        sound.playPowerup();
                    }
                    return;
                }
            }
        } else if (shopTab == 1) {
            if (inRect(tx, ty, 140f, VH - 212f, VW - 140f, VH - 138f)) {
                shopSubPage = 1 - shopSubPage;
                sound.playClick();
                return;
            }
            for (int idx = 0; idx < 5; idx++) {
                int i = shopSubPage * 5 + idx;
                float by = 285f + idx * 150f;
                if (Math.abs(ty - by) < 66f) {
                    boolean owned = save.isWeaponUnlocked(i);
                    if (owned && tx > VW - 220f && save.weaponLevels[i] < 12) {
                        int cost = 120 + save.weaponLevels[i] * 95;
                        if (save.coins >= cost) {
                            save.coins -= cost;
                            save.weaponLevels[i]++;
                            save.save();
                            sound.playPowerup();
                        }
                    } else if (owned) {
                        save.activeWeapon = i;
                        save.save();
                        sound.playClick();
                    } else if (save.coins >= WeaponSystem.UNLOCK_COST[i]) {
                        save.coins -= WeaponSystem.UNLOCK_COST[i];
                        save.unlockWeapon(i);
                        save.activeWeapon = i;
                        save.save();
                        sound.playPowerup();
                    }
                    return;
                }
            }
        } else {
            if (Math.abs(ty - 310f) < 78f && save.coins >= 180) {
                save.coins -= 180;
                save.nukes++;
                save.save();
                sound.playPowerup();
            } else if (Math.abs(ty - 505f) < 78f && save.satellites < 4) {
                int cost = 450 + save.satellites * 400;
                if (save.coins >= cost) {
                    save.coins -= cost;
                    save.satellites++;
                    save.save();
                    sound.playPowerup();
                }
            } else if (Math.abs(ty - 700f) < 78f && save.keys >= 1) {
                save.keys--;
                save.coins += 120;
                save.nukes++;
                save.save();
                sound.playPowerup();
            }
        }
    }

    private void handlePauseTap(float tx, float ty) {
        if (inRect(tx, ty, 160f, 495f, VW - 160f, 585f)) {
            sound.playClick();
            state = STATE_PLAYING;
        } else if (inRect(tx, ty, 160f, 610f, VW - 160f, 700f)) {
            sound.playClick();
            startLevel(curLvl);
        } else if (inRect(tx, ty, 160f, 725f, VW - 160f, 815f)) {
            sound.playClick();
            state = STATE_MENU;
            sound.playMenuMusic();
        }
    }

    private void handleResultTap(float tx, float ty, boolean isWin) {
        if (isWin && curLvl < 100 && inRect(tx, ty, 145f, 705f, VW - 145f, 795f)) {
            sound.playClick();
            startLevel(curLvl + 1);
        } else if (inRect(tx, ty, 145f, 815f, VW - 145f, 895f)) {
            sound.playClick();
            startLevel(curLvl);
        } else if (inRect(tx, ty, 145f, 910f, VW - 145f, 965f)) {
            sound.playClick();
            state = STATE_MENU;
            sound.playMenuMusic();
        }
    }

    public boolean handleBack() {
        if (state == STATE_PLAYING) {
            state = STATE_PAUSED;
            sound.playClick();
            return true;
        }
        if (state == STATE_PAUSED) {
            state = STATE_PLAYING;
            sound.playClick();
            return true;
        }
        if (state == STATE_SHOP || state == STATE_LEVELS || state == STATE_WIN || state == STATE_OVER) {
            state = STATE_MENU;
            sound.playMenuMusic();
            sound.playClick();
            return true;
        }
        return false;
    }

    private static boolean inRect(float x, float y, float l, float t, float r, float b) {
        return x >= l && x <= r && y >= t && y <= b;
    }
}
