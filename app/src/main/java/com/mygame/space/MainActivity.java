package com.mygame.space;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.Bundle;
import android.view.*;
import java.util.*;

public class MainActivity extends Activity {
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            android.media.MediaPlayer mp = android.media.MediaPlayer.create(this, R.raw.ci4_theme);
            if (mp != null) { mp.setLooping(true); mp.start(); }
        } catch (Exception ignored) {}
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            }
        } requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(1024, 1024); setContentView(new GameView(this));
    }
    class GameView extends View {
        int vortexT = 0, spawnFlashT = 0, wingmenT = 0; java.util.List<float[]> barriers = new java.util.ArrayList<>(); java.util.List<float[]> feathers = new java.util.ArrayList<>();
        int eggSplatT = 0; float splatX = 0, splatY = 0; String toastMsg = ""; int toastT = 0;
        android.graphics.Camera cam3d = new android.graphics.Camera();
        android.graphics.Matrix mat3d = new android.graphics.Matrix();
        android.media.SoundPool sp = new android.media.SoundPool.Builder().setMaxStreams(6).build();
        int sLaser, sCluck;
        Paint p = new Paint(1); Path path = new Path(); SharedPreferences prefs; ToneGenerator tg; Random r = new Random();
        float px = 400, py = 1200, lastPx = 400, bankAngle = 0, dir = 10.5f, bossX = 400, bossDir = 10f, shake = 0, heat = 0;
        int state = 0, kills = 0, coins = 0, selPlane = 0, unlocked = 1, lvlPage = 0, shopPage = 0, nukes = 2, meatCount = 0;
        int[] prices = {0, 200, 450, 800, 1300, 2000, 3000, 4500, 6500, 10000}, pwr = {15, 25, 38, 52, 70, 95, 125, 165, 215, 290};
        int[] pLives = {3, 3, 4, 4, 5, 5, 6, 6, 7, 8}, pShots = {1, 2, 2, 3, 3, 4, 4, 5, 5, 7}, starsEarned = new int[101], upg = new int[10];
        String[] names = {"1. كلاسيك 3D", "2. المقاتلة", "3. الدبور", "4. الصقر", "5. العنقاء", "6. الجبار", "7. الشبح", "8. النجم", "9. المدمر", "10. الأسطورة"};
        int[] pCol = {Color.rgb(220,40,40), Color.rgb(0,176,255), Color.rgb(0,230,118), Color.rgb(179,136,255), Color.rgb(255,215,0), Color.rgb(255,145,0), Color.rgb(255,61,0), Color.rgb(245,0,87), Color.rgb(213,0,249), Color.WHITE};
        int curLvl = 1, subWave = 1, waveMsgT = 0, lives = 3, weapon = 1, laserType = 0, f = 0, bossHp = 0, bossMax = 100, shellHp = 0, shellMax = 100, hitsTaken = 0, shieldT = 0, nukeFlash = 0, bossType = 0, laserT = 0, waveType = 0;
        boolean over = false, isTouching = false, win = false, boss = false, muted = false, bossShield = false, overheated = false;
        ArrayList<float[]> bul = new ArrayList<>(), chk = new ArrayList<>(), eggs = new ArrayList<>(), gift = new ArrayList<>(), stars3D = new ArrayList<>(), sparks = new ArrayList<>(), rocks = new ArrayList<>();
        Thread musicThread;
        public GameView(Context c) {
            super(c); prefs = c.getSharedPreferences("chicken_pro", 0);
            coins = prefs.getInt("coins", 0); selPlane = prefs.getInt("sel", 0); unlocked = prefs.getInt("unl", 1);
            nukes = prefs.getInt("nukes", 2); muted = prefs.getBoolean("mute", false);
            for(int i=1; i<=100; i++) starsEarned[i] = prefs.getInt("st_"+i, 0);
            for(int i=0; i<10; i++) upg[i] = prefs.getInt("upg_"+i, 1);
            try { tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 65); } catch (Exception ignored) {}
            for(int i=0; i<45; i++) stars3D.add(new float[]{(r.nextFloat()-0.5f)*2000, (r.nextFloat()-0.5f)*2000, r.nextFloat()*1000 + 10});
            // startThemeMusic();
        }
        void startThemeMusic() { if(true) return;
            if (musicThread != null) return;
            musicThread = new Thread(new Runnable() { public void run() {
                int sr = 16000;
                // المقدمة الملحمية الشهيرة (دو - صول - دو العالية - مي/مي بيمول) + اللحن الإيقاعي السريع
                double[] freqs = {
                    261.6, 392.0, 523.3, 659.3, 622.3, 0,
                    261.6, 392.0, 523.3, 622.3, 659.3, 0,
                    329.6, 329.6, 392.0, 493.9, 440.0, 392.0, 329.6, 392.0,
                    440.0, 440.0, 523.3, 659.3, 587.3, 523.3, 493.9, 392.0
                };
                int[] durs = {
                    320, 320, 480, 180, 520, 150,
                    320, 320, 480, 180, 520, 150,
                    150, 150, 150, 220, 150, 150, 220, 150,
                    150, 150, 150, 240, 150, 150, 260, 180
                };
                try {
                    int minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                    AudioTrack at = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minBuf, 4096), AudioTrack.MODE_STREAM);
                    at.play(); int idx = 0;
                    while (true) {
                        if (muted) { Thread.sleep(100); continue; }
                        double freq = freqs[idx % freqs.length];
                        int samples = (sr * durs[idx % durs.length]) / 1000;
                        short[] buf = new short[samples];
                        for (int i = 0; i < samples; i++) {
                            if (freq == 0) { buf[i] = 0; continue; }
                            double env = Math.min(1.0, i / 180.0) * Math.max(0.0, 1.0 - (double)i / samples);
                            // محاكاة آلات النفخ النحاسية والأوركسترا (Brass + Strings)
                            double brass = Math.sin(2.0 * Math.PI * i * freq / sr)
                                         + 0.5 * Math.sin(4.0 * Math.PI * i * freq / sr)
                                         + 0.25 * Math.sin(6.0 * Math.PI * i * freq / sr)
                                         + 0.4 * Math.sin(1.0 * Math.PI * i * freq / sr);
                            buf[i] = (short)(brass * 4800 * env);
                        }
                        at.write(buf, 0, samples); idx++;
                    }
                } catch (Exception ignored) {}
            }});
            musicThread.setDaemon(true); musicThread.start();
        }
        android.graphics.Bitmap[] bgs = new android.graphics.Bitmap[3];
        android.graphics.Bitmap getBg(int idx) {
            if (bgs[idx] == null) {
                int[] ids = {R.drawable.bg_galaxy_1, R.drawable.bg_galaxy_2, R.drawable.bg_galaxy_3};
                bgs[idx] = android.graphics.BitmapFactory.decodeResource(getResources(), ids[idx]);
            }
            return bgs[idx];
        }
        void save() {
            SharedPreferences.Editor e = prefs.edit().putInt("coins", coins).putInt("sel", selPlane).putInt("unl", unlocked).putInt("nukes", nukes).putBoolean("mute", muted);
            for(int i=1; i<=100; i++) e.putInt("st_"+i, starsEarned[i]);
            for(int i=0; i<10; i++) e.putInt("upg_"+i, upg[i]); e.apply();
        }
        void beep(int t, int d) { if(!muted && tg!=null) try { tg.startTone(t, d); } catch (Exception ignored) {} }
        void boom(float x, float y, int col, int cnt) { if (sparks.size() > 40) return; for(int i=0; i<cnt; i++) sparks.add(new float[]{x, y, (r.nextFloat()-0.5f)*25, (r.nextFloat()-0.5f)*25, 18, col}); }
        int getPwr(int i) { return pwr[i] + (upg[i] - 1) * (15 + i * 6); }
        void triggerNuke() {
            if (nukes <= 0) return;
            nukes--; save(); nukeFlash = 22; shake = 45; beep(27, 250); eggs.clear(); rocks.clear();
            for(float[] ch : chk) { coins += 10 + curLvl; boom(ch[0], ch[1], Color.YELLOW, 10); }
            chk.clear();
            if (boss) { if (shellHp > 0) shellHp = 0; else if (!bossShield) bossHp -= getPwr(selPlane) * 18; boom(bossX, 220, Color.RED, 35); }
        }
        void startLevel(int lvl, int w, int h) {
            curLvl = lvl; subWave = 1; waveMsgT = 80; lives = pLives[selPlane]; weapon = 1; hitsTaken = 0; shieldT = 90; laserT = 0; heat = 0; overheated = false;
            px = w / 2f; py = h - 180; lastPx = px; bankAngle = 0;
            over = false; win = false; boss = false; chk.clear(); bul.clear(); eggs.clear(); gift.clear(); rocks.clear();
            spawnSubWave(w, h); state = 1;
    }
    void spawnSubWave(int w, int h) {
        vortexT = 40; spawnFlashT = 50; waveMsgT = 85; barriers.clear();
        waveType = (curLvl + subWave) % 4;
        int rows = Math.min(5, 3 + (subWave / 3)), cols = (subWave % 2 == 0) ? 6 : 5;
        int hp = 18 + (curLvl * 5) + (subWave * 3);
        for (int row = 0; row < rows; row++) for (int col = 0; col < cols; col++) {
            float bx = 85 + col * ((w - 130f) / cols), by = 150 + row * 80;
            chk.add(new float[]{bx, -120 - row * 70, hp, bx, by, (row * cols + col) * 0.45f});
        }
        if (subWave % 3 == 0 && subWave < 10) {
            for (int ri = 0; ri < 3; ri++) {
                float d = (ri % 2 == 0) ? 4.8f : -4.8f;
                for (int k = 0; k < 4; k++) barriers.add(new float[]{k * 260f + 80f, 185f + ri * 80f, d, 8f + curLvl * 0.5f});
            }
        }
    }
    public boolean onTouchEvent(MotionEvent e) {
            float tx = e.getX(), ty = e.getY(); int w = getWidth(), h = getHeight();
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) isTouching = true;
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) isTouching = false;
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                if (tx > w - 130 && ty < 130) { muted = !muted; save(); return true; }
                if (state == 0) {
                    if (tx < 230 && ty < 120) { beep(27, 50); getContext().startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/amrabdalslamahmedabdalslam-ai/HarbElFarakh/releases/latest"))); return true; }
                    if (ty > h - 170) { state = 2; shopPage = 0; beep(27, 50); return true; }
                    if (ty > h - 290 && ty <= h - 170) { if (tx < w/2f && lvlPage > 0) lvlPage--; else if (tx >= w/2f && lvlPage < 9) lvlPage++; beep(24, 40); return true; }
                    for (int idx = 0; idx < 10; idx++) {
                        int lvlNum = lvlPage * 10 + idx + 1, col = idx % 2, row = idx / 2;
                        float bx = w * (0.28f + col * 0.44f), by = 270 + row * 145;
                        if (Math.abs(tx - bx) < 150 && Math.abs(ty - by) < 58) { if (lvlNum == 1 || starsEarned[lvlNum - 1] > 0) { startLevel(lvlNum, w, h); beep(27, 60); } return true; }
                    }
                } else if (state == 2) {
                    if (ty > h - 170) { state = 0; beep(24, 50); return true; }
                    if (ty > h - 290 && ty <= h - 170) { if (tx < w/2f) shopPage = 1 - shopPage; else if (coins >= 150) { coins -= 150; nukes++; save(); beep(25, 80); } return true; }
                    for (int idx = 0; idx < 5; idx++) {
                        int pIdx = shopPage * 5 + idx; float by = 260 + idx * 165;
                        if (Math.abs(ty - by) < 72) {
                            boolean owned = (unlocked & (1 << pIdx)) != 0;
                            if (owned && tx > w - 270) { int uCost = upg[pIdx] * 150; if (coins >= uCost && upg[pIdx] < 10) { coins -= uCost; upg[pIdx]++; save(); beep(25, 90); } }
                            else if (owned) { selPlane = pIdx; save(); beep(27, 60); }
                            else if (coins >= prices[pIdx]) { coins -= prices[pIdx]; unlocked |= (1 << pIdx); selPlane = pIdx; save(); beep(25, 100); }
                            return true;
                        }
                    }
                } else if (over || win) { state = 0; return true; }
                else if (tx < 160 && ty > h - 240) { triggerNuke(); return true; }
            }
            if (state == 1) { px = Math.max(60, Math.min(w - 60, tx)); py = Math.max(350, Math.min(h - 100, ty - 70)); }
            return true;
        }
        void drawPlane3D(Canvas c, float x, float y, int type, float tilt) {
        c.save(); c.translate(x, y);
        cam3d.save(); cam3d.rotateY(tilt * 1.4f); cam3d.rotateX(18f);
        cam3d.getMatrix(mat3d); cam3d.restore();
        c.concat(mat3d); c.rotate(tilt * 0.4f);
        float span = 68 + type * 3.5f;
        int mainCol = (type == 0) ? Color.rgb(225, 25, 35) : pCol[type];
        p.setColor(Color.argb(95, 0, 0, 0)); c.drawOval(-span*0.85f, 14, span*0.85f, 62, p);

        // أجنحة الذيل الخلفية CI4
        p.setColor(mainCol);
        path.reset(); path.moveTo(0, 15); path.lineTo(-span*0.65f, 56); path.lineTo(-span*0.55f, 66);
        path.lineTo(0, 38); path.lineTo(span*0.55f, 66); path.lineTo(span*0.65f, 56); path.close();
        c.drawPath(path, p);

        // الأجنحة الرئيسية بتدرج معدني
        p.setShader(new LinearGradient(-span, 0, span, 0, mainCol, Color.WHITE, Shader.TileMode.MIRROR));
        path.reset(); path.moveTo(0, -18); path.lineTo(-span, 34); path.lineTo(-span+12, 52);
        path.lineTo(0, 22); path.lineTo(span-12, 52); path.lineTo(span, 34); path.close();
        c.drawPath(path, p); p.setShader(null);

        // مدافع الليزر الجانبية (تزيد مع مستوى الطيارة)
        p.setColor(Color.rgb(210, 225, 240));
        c.drawRoundRect(-span+6, 8, -span+15, 46, 4, 4, p);
        c.drawRoundRect(span-15, 8, span-6, 46, 4, 4, p);
        if (type >= 3) {
            c.drawRoundRect(-span*0.55f-4, -4, -span*0.55f+4, 34, 3, 3, p);
            c.drawRoundRect(span*0.55f-4, -4, span*0.55f+4, 34, 3, 3, p);
        }

        // جسم المركبة الأيوني الأبيض
        p.setShader(new LinearGradient(-20, 0, 20, 0, Color.rgb(150, 165, 185), Color.WHITE, Shader.TileMode.MIRROR));
        path.reset(); path.moveTo(0, -86); path.lineTo(-20, 52); path.lineTo(20, 52); path.close();
        c.drawPath(path, p); p.setShader(null);

        // خطوط نيون CI4
        p.setColor(Color.rgb(0, 190, 255));
        c.drawRect(-12, -10, -8, 44, p); c.drawRect(8, -10, 12, 44, p);

        // قمرة القيادة الزجاجية
        p.setShader(new RadialGradient(-3, -28, 20, Color.WHITE, Color.rgb(0, 140, 255), Shader.TileMode.CLAMP));
        c.drawOval(-10, -42, 10, 4, p); p.setShader(null);

        // لهب المحركات المزدوجة
        p.setColor(Color.argb(160, 0, 220, 255));
        c.drawCircle(-11, 56, 13, p); c.drawCircle(11, 56, 13, p);
        p.setColor(f%4<2 ? Color.WHITE : Color.rgb(190, 60, 255));
        c.drawOval(-15, 50, -7, 82+r.nextInt(22), p); c.drawOval(7, 50, 15, 82+r.nextInt(22), p);
        c.restore();
        if (shieldT > 0) {
            p.setShader(new RadialGradient(x, y, 92, Color.TRANSPARENT, Color.argb(165, 0, 230, 255), Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 92, p); p.setShader(null);
        }
    }
    void drawChicken3D(Canvas c, float x, float y, float sc, int type) {
        c.save(); c.translate(x, y); c.scale(sc, sc);
        float flap = (float) Math.sin(f * 0.35f + x * 0.05f) * 22f;
        if (type == 2) {
            p.setColor(Color.WHITE); p.setStrokeWidth(2.5f); c.drawLine(0, -35, 0, -78, p);
            p.setShader(new RadialGradient(-8, -95, 28, Color.rgb(255, 80, 120), Color.rgb(160, 10, 40), Shader.TileMode.CLAMP));
            c.drawOval(-24, -118, 24, -72, p); p.setShader(null);
        }
        p.setColor(Color.argb(85, 0, 0, 0)); c.drawOval(-40, 34, 40, 52, p);
        p.setShader(new LinearGradient(-68, 0, 68, 0, Color.rgb(185, 195, 215), Color.WHITE, Shader.TileMode.MIRROR));
        c.save(); c.rotate(flap, -26, 0); c.drawOval(-70, -14, -20, 18, p); c.restore();
        c.save(); c.rotate(-flap, 26, 0); c.drawOval(20, -14, 70, 18, p); c.restore(); p.setShader(null);
        int c1 = (type == 0) ? Color.rgb(40, 130, 255) : (type == 1 ? Color.rgb(255, 210, 0) : Color.WHITE);
        int c2 = (type == 0) ? Color.rgb(10, 55, 150) : (type == 1 ? Color.rgb(40, 40, 40) : Color.rgb(140, 150, 170));
        p.setShader(new RadialGradient(-10, -8, 48, c1, c2, Shader.TileMode.CLAMP));
        c.drawOval(-35, -30, 35, 42, p); p.setShader(null);
        if (type == 1) { p.setColor(Color.BLACK); c.drawRect(-22, -5, -8, 10, p); c.drawRect(8, -5, 22, 10, p); c.drawRect(-8, 10, 8, 24, p); }
        p.setColor(Color.rgb(255, 180, 0)); c.drawRect(-15, 38, -9, 50, p); c.drawRect(9, 38, 15, 50, p);
        p.setColor(Color.WHITE); c.drawOval(-20, -52, 20, -18, p);
        p.setColor(Color.rgb(235, 20, 30)); c.drawCircle(-8, -54, 7, p); c.drawCircle(0, -58, 9, p); c.drawCircle(8, -54, 7, p);
        if (type == 0) { p.setColor(Color.argb(170, 0, 230, 255)); c.drawRoundRect(-22, -46, 22, -30, 8, 8, p); }
        p.setColor(Color.WHITE); c.drawCircle(-9, -36, 7.5f, p); c.drawCircle(9, -36, 7.5f, p);
        p.setColor(Color.BLACK); c.drawCircle(-8, -35, 3.8f, p); c.drawCircle(8, -35, 3.8f, p);
        p.setColor(Color.rgb(255, 200, 0)); path.reset(); path.moveTo(-9, -27); path.lineTo(9, -27); path.lineTo(0, -13); path.close(); c.drawPath(path, p);
        c.restore();
    }
    void drawPlane3D(Canvas c, float x, float y, int type, float tilt) {
        c.save(); c.translate(x, y);
        cam3d.save(); cam3d.rotateY(tilt * 1.4f); cam3d.rotateX(18f);
        cam3d.getMatrix(mat3d); cam3d.restore();
        c.concat(mat3d); c.rotate(tilt * 0.4f);
        float span = 68 + type * 3.5f;
        int mainCol = (type == 0) ? Color.rgb(225, 25, 35) : pCol[type];
        p.setColor(Color.argb(95, 0, 0, 0)); c.drawOval(-span*0.85f, 14, span*0.85f, 62, p);

        // أجنحة الذيل الخلفية CI4
        p.setColor(mainCol);
        path.reset(); path.moveTo(0, 15); path.lineTo(-span*0.65f, 56); path.lineTo(-span*0.55f, 66);
        path.lineTo(0, 38); path.lineTo(span*0.55f, 66); path.lineTo(span*0.65f, 56); path.close();
        c.drawPath(path, p);

        // الأجنحة الرئيسية بتدرج معدني
        p.setShader(new LinearGradient(-span, 0, span, 0, mainCol, Color.WHITE, Shader.TileMode.MIRROR));
        path.reset(); path.moveTo(0, -18); path.lineTo(-span, 34); path.lineTo(-span+12, 52);
        path.lineTo(0, 22); path.lineTo(span-12, 52); path.lineTo(span, 34); path.close();
        c.drawPath(path, p); p.setShader(null);

        // مدافع الليزر الجانبية (تزيد مع مستوى الطيارة)
        p.setColor(Color.rgb(210, 225, 240));
        c.drawRoundRect(-span+6, 8, -span+15, 46, 4, 4, p);
        c.drawRoundRect(span-15, 8, span-6, 46, 4, 4, p);
        if (type >= 3) {
            c.drawRoundRect(-span*0.55f-4, -4, -span*0.55f+4, 34, 3, 3, p);
            c.drawRoundRect(span*0.55f-4, -4, span*0.55f+4, 34, 3, 3, p);
        }

        // جسم المركبة الأيوني الأبيض
        p.setShader(new LinearGradient(-20, 0, 20, 0, Color.rgb(150, 165, 185), Color.WHITE, Shader.TileMode.MIRROR));
        path.reset(); path.moveTo(0, -86); path.lineTo(-20, 52); path.lineTo(20, 52); path.close();
        c.drawPath(path, p); p.setShader(null);

        // خطوط نيون CI4
        p.setColor(Color.rgb(0, 190, 255));
        c.drawRect(-12, -10, -8, 44, p); c.drawRect(8, -10, 12, 44, p);

        // قمرة القيادة الزجاجية
        p.setShader(new RadialGradient(-3, -28, 20, Color.WHITE, Color.rgb(0, 140, 255), Shader.TileMode.CLAMP));
        c.drawOval(-10, -42, 10, 4, p); p.setShader(null);

        // لهب المحركات المزدوجة
        p.setColor(Color.argb(160, 0, 220, 255));
        c.drawCircle(-11, 56, 13, p); c.drawCircle(11, 56, 13, p);
        p.setColor(f%4<2 ? Color.WHITE : Color.rgb(190, 60, 255));
        c.drawOval(-15, 50, -7, 82+r.nextInt(22), p); c.drawOval(7, 50, 15, 82+r.nextInt(22), p);
        c.restore();
        if (shieldT > 0) {
            p.setShader(new RadialGradient(x, y, 92, Color.TRANSPARENT, Color.argb(165, 0, 230, 255), Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 92, p); p.setShader(null);
        }
    }
    void drawChicken3D(Canvas c, float x, float y, float sc, int type) {
        c.save(); c.translate(x, y); c.scale(sc, sc);
        float flap = (float) Math.sin(f * 0.35f + x * 0.05f) * 18f;
        // ظل تحت الفرخة
        p.setColor(Color.argb(80, 0, 0, 0)); c.drawOval(-42, 32, 42, 52, p);
        // الأجنحة المرفرفة
        p.setShader(new LinearGradient(-65, 0, 65, 0, Color.rgb(200, 205, 215), Color.WHITE, Shader.TileMode.MIRROR));
        c.save(); c.rotate(flap, -28, 0); c.drawOval(-68, -14, -22, 18, p); c.restore();
        c.save(); c.rotate(-flap, 28, 0); c.drawOval(22, -14, 68, 18, p); c.restore();
        p.setShader(null);
        // الجسم الأبيض الممتلئ 3D
        int bodyCol = (type == 1) ? Color.rgb(255, 190, 60) : (type == 2 ? Color.rgb(120, 210, 255) : Color.WHITE);
        p.setShader(new RadialGradient(-12, -12, 52, bodyCol, Color.rgb(145, 155, 175), Shader.TileMode.CLAMP));
        c.drawOval(-36, -34, 36, 40, p); p.setShader(null);
        // أرجل صفراء
        p.setColor(Color.rgb(255, 180, 0));
        c.drawRect(-16, 36, -10, 48, p); c.drawRect(10, 36, 16, 48, p);
        // العرف الأحمر الثلاثي CI4
        p.setColor(Color.rgb(230, 20, 30));
        c.drawCircle(-10, -38, 8, p); c.drawCircle(0, -43, 10, p); c.drawCircle(10, -38, 8, p);
        // خوذة فضائية للمستويات/الزعماء
        if (type > 0 || sc > 1.5f) {
            p.setColor(Color.argb(140, 0, 220, 255));
            c.drawArc(-34, -44, 34, 10, 180, 180, true, p);
        }
        // العيون الجاحظة
        p.setColor(Color.WHITE); c.drawCircle(-12, -16, 9, p); c.drawCircle(12, -16, 9, p);
        p.setColor(Color.BLACK); c.drawCircle(-11, -15, 4.5f, p); c.drawCircle(11, -15, 4.5f, p);
        // المنقار الأصفر المدبب
        p.setColor(Color.rgb(255, 205, 0));
        path.reset(); path.moveTo(-10, -6); path.lineTo(10, -6); path.lineTo(0, 10); path.close();
        c.drawPath(path, p);
        c.restore();
    }
    void drawRoast3D(Canvas c, float x, float y, float rot) {
            c.save(); c.translate(x, y); c.rotate(rot);
            p.setColor(Color.WHITE); c.drawRect(-4, -24, 4, 5, p); c.drawCircle(-5, -24, 5, p); c.drawCircle(5, -24, 5, p);
            p.setShader(new RadialGradient(-5, -2, 22, Color.rgb(255, 165, 70), Color.rgb(130, 55, 10), Shader.TileMode.CLAMP));
            c.drawOval(-16, -8, 16, 22, p); p.setShader(null);
            c.restore();
        }
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight(); f++;
            c.save();
            if (shake > 0) { c.translate((r.nextFloat()-0.5f)*shake, (r.nextFloat()-0.5f)*shake); shake *= 0.82f; if(shake<1) shake=0; }
            android.graphics.Bitmap gb = getBg(curLvl % 3); if (gb != null) c.drawBitmap(gb, null, new RectF(0, 0, w, h), null); else c.drawColor(Color.rgb(3, 5, 15));
            // محرك نجوم الفضاء ثلاثية الأبعاد (3D Starfield Projection)
            float cx = w / 2f, cy = h / 2f;
            for(float[] s : stars3D) {
                s[2] -= 18f;
                if (s[2] <= 5f) { s[0] = (r.nextFloat()-0.5f)*2000; s[1] = (r.nextFloat()-0.5f)*2000; s[2] = 1000f; }
                float sx = cx + (s[0] / s[2]) * 450f;
                float sy = cy + (s[1] / s[2]) * 450f;
                float sz = Math.max(1.5f, (1f - s[2]/1000f) * 6f);
                p.setColor(Color.argb((int)((1f - s[2]/1000f)*255), 190, 225, 255));
                c.drawCircle(sx, sy, sz, p);
            }
            p.setTextAlign(Paint.Align.CENTER);
            if (state == 0) {
                p.setColor(Color.YELLOW); p.setTextSize(50); c.drawText("حرب الفراخ 3D في الفضاء", w/2f, 82, p);
                String[] rks = {"مجند طيار", "ملازم فضائي", "نقيب مجري", "قائد الأسطول", "أسطورة المجرة GeoAMR"};
                String myRk = rks[Math.min(4, kills / 35)];
                p.setColor(Color.rgb(255, 215, 0)); p.setTextSize(28); c.drawText("تطوير: GeoAMR  |  رتبتك: " + myRk, w/2f, 120, p);
                p.setColor(Color.CYAN); p.setTextSize(34); c.drawText("فلوسك: " + coins + "$ | نووي: " + nukes + " | صفحة " + (lvlPage+1) + "/10", w/2f, 168, p);
                for (int idx = 0; idx < 10; idx++) {
                    int lvlNum = lvlPage * 10 + idx + 1, col = idx % 2, row = idx / 2; float bx = w * (0.28f + col * 0.44f), by = 270 + row * 145;
                    boolean open = (lvlNum == 1 || starsEarned[lvlNum - 1] > 0);
                    p.setColor(open ? Color.rgb(25, 45, 90) : Color.rgb(30, 30, 40)); c.drawRoundRect(bx-145, by-55, bx+145, by+55, 18, 18, p);
                    p.setColor(open ? Color.WHITE : Color.GRAY); p.setTextSize(34); c.drawText(open ? "مرحلة " + lvlNum : "مقفول", bx, by - 5, p);
                    if (open) { String st = (starsEarned[lvlNum]>=1?"★":"☆") + (starsEarned[lvlNum]>=2?"★":"☆") + (starsEarned[lvlNum]>=3?"★":"☆"); p.setColor(Color.YELLOW); p.setTextSize(30); c.drawText(st, bx, by + 35, p); }
                }
                p.setColor(Color.rgb(60, 80, 130)); c.drawRoundRect(60, h-270, w/2f-20, h-190, 20, 20, p); c.drawRoundRect(w/2f+20, h-270, w-60, h-190, 20, 20, p);
                p.setColor(Color.WHITE); p.setTextSize(34); c.drawText("< اللي فات", w*0.28f, h-220, p); c.drawText("اللي جاي >", w*0.72f, h-220, p);
                p.setColor(Color.rgb(0, 200, 100)); c.drawRoundRect(w/2f-240, h-155, w/2f+240, h-65, 25, 25, p);
                p.setColor(Color.WHITE); p.setTextSize(40); c.drawText("المتجر والترقية", w/2f, h-98, p);
                p.setTextSize(40); c.drawText(muted ? "🔇" : "🔊", w-65, 75, p);
                p.setColor(Color.rgb(30, 136, 229)); c.drawRoundRect(20, 25, 220, 95, 15, 15, p);
                p.setColor(Color.WHITE); p.setTextSize(26); c.drawText("تحديث 🔄", 120, 68, p);
                c.restore(); postInvalidateDelayed(16); return;
            }
            if (state == 2) {
                p.setColor(Color.YELLOW); p.setTextSize(46); c.drawText("المتجر والترقية (" + (shopPage+1) + "/2)", w/2f, 85, p);
                p.setColor(Color.CYAN); p.setTextSize(34); c.drawText("معاك: " + coins + "$  |  قنابل نووية: " + nukes, w/2f, 140, p);
                for (int idx = 0; idx < 5; idx++) {
                    int i = shopPage * 5 + idx; float by = 260 + idx * 165;
                    p.setColor(selPlane == i ? Color.rgb(0, 90, 60) : Color.rgb(25, 35, 65)); c.drawRoundRect(40, by-68, w-40, by+68, 22, 22, p);
                    drawPlane3D(c, 120, by+10, i, 0);
                    p.setTextAlign(Paint.Align.LEFT); p.setColor(Color.WHITE); p.setTextSize(32); c.drawText(names[i] + " [Lv." + upg[i] + " قوة:" + getPwr(i) + "]", 210, by - 12, p);
                    boolean owned = (unlocked & (1 << i)) != 0;
                    p.setColor(owned ? Color.GREEN : Color.YELLOW); p.setTextSize(28); c.drawText(selPlane == i ? "شغالة دلوقتي" : (owned ? "اضغط للاختيار" : "شراء بـ " + prices[i] + "$"), 210, by + 35, p);
                    if (owned && upg[i] < 10) {
                        p.setColor(Color.rgb(255, 140, 0)); c.drawRoundRect(w-260, by-40, w-55, by+40, 15, 15, p);
                        p.setColor(Color.WHITE); p.setTextSize(26); c.drawText("ترقية " + (upg[i]*150) + "$", w-245, by+10, p);
                    }
                    p.setTextAlign(Paint.Align.CENTER);
                }
                p.setColor(Color.rgb(60, 80, 130)); c.drawRoundRect(45, h-270, w/2f-15, h-190, 20, 20, p);
                p.setColor(Color.rgb(200, 50, 50)); c.drawRoundRect(w/2f+15, h-270, w-45, h-190, 20, 20, p);
                p.setColor(Color.WHITE); p.setTextSize(30); c.drawText(shopPage == 0 ? "التالي >" : "< السابق", w*0.27f, h-218, p);
                c.drawText("شراء نووي 150$", w*0.73f, h-218, p);
                p.setColor(Color.rgb(100, 100, 120)); c.drawRoundRect(w/2f-180, h-155, w/2f+180, h-65, 25, 25, p);
                p.setColor(Color.WHITE); p.setTextSize(40); c.drawText("رجوع", w/2f, h-98, p);
                c.restore(); postInvalidateDelayed(16); return;
            }
            if (over || win) {
                c.restore(); p.setColor(win ? Color.GREEN : Color.RED); p.setTextSize(65); c.drawText(win ? "عاش! خلصت مرحلة " + curLvl : "خسرت يا بطل!", w/2f, h/2f-80, p);
                if (win) { int earned = hitsTaken == 0 ? 3 : (hitsTaken == 1 ? 2 : 1); String st = (earned>=1?"★ ":"☆ ") + (earned>=2?"★ ":"☆ ") + (earned>=3?"★":"☆"); p.setColor(Color.YELLOW); p.setTextSize(65); c.drawText(st, w/2f, h/2f+10, p); }
                p.setColor(Color.WHITE); p.setTextSize(42); c.drawText("اضغط عشان تكمل", w/2f, h/2f+100, p); p.setTextAlign(Paint.Align.LEFT); postInvalidateDelayed(16); return;
            }
            float dx = px - lastPx;
            bankAngle = bankAngle * 0.65f + Math.max(-25f, Math.min(25f, dx * 1.3f)) * 0.35f;
            lastPx = px;
            if (shieldT > 0) shieldT--;
            p.setTextAlign(Paint.Align.LEFT);
            int fireDelay = Math.max(3, 8 - (selPlane / 2) - (upg[selPlane] / 4));
            if (!overheated && isTouching) { heat += 0.55f; if (heat >= 100) { heat = 100; overheated = true; beep(27, 250); } }
            else { heat = Math.max(0, heat - 1.8f); if (heat <= 20) overheated = false; }
            if (isTouching && !overheated && f % fireDelay == 0) {
                int totalShots = Math.min(9, pShots[selPlane] + (weapon - 1) * 2);
                for (int s = 0; s < totalShots; s++) {
                    float spread = (s - (totalShots - 1) / 2f);
                    float vxShot = (laserType == 0) ? spread * 3.5f : 0f;
                    bul.add(new float[]{px + spread * 22f, py - 60 + Math.abs(spread)*8f, laserType, vxShot});
                }
            }
            drawPlane3D(c, px, py, selPlane, bankAngle);
            for(Iterator<float[]> it=bul.iterator(); it.hasNext();) {
                float[] b=it.next(); b[0]+=b[3]; b[1]-=66;
                if (b[2]==1) { p.setColor(Color.rgb(0, 255, 100)); c.drawRoundRect(b[0]-6, b[1], b[0]+6, b[1]+46, 6, 6, p); }
                else if (b[2]==2) { p.setColor(Color.YELLOW); c.drawRect(b[0]-4, b[1], b[0]+4, b[1]+65, p); }
                else { p.setColor(Color.argb(120, 255, 30, 30)); c.drawOval(b[0]-11, b[1]-6, b[0]+11, b[1]+52, p); p.setColor(Color.rgb(255, 50, 50)); c.drawRoundRect(b[0]-6, b[1], b[0]+6, b[1]+44, 6, 6, p); p.setColor(Color.WHITE); c.drawRoundRect(b[0]-2.5f, b[1]+5, b[0]+2.5f, b[1]+38, 3, 3, p); }
                if(b[1]<0) it.remove();
            }
            if (waveType == 3 && f % 28 == 0 && !boss) rocks.add(new float[]{r.nextInt(Math.max(1,w-80))+40, -40, 14 + r.nextInt(8), 35 + r.nextInt(25)});
            for(Iterator<float[]> it=rocks.iterator(); it.hasNext();) {
                float[] rk=it.next(); rk[1]+=rk[2];
                p.setShader(new RadialGradient(rk[0]-rk[3]*0.3f, rk[1]-rk[3]*0.3f, rk[3]*1.2f, Color.rgb(160,120,90), Color.rgb(50,35,25), Shader.TileMode.CLAMP));
                c.drawCircle(rk[0], rk[1], rk[3], p); p.setShader(null);
                if(Math.abs(rk[0]-px)<rk[3]+35 && Math.abs(rk[1]-py)<rk[3]+35) {
                    it.remove(); if (shieldT <= 0) { lives--; hitsTaken++; shake=28; boom(px, py, Color.RED, 20); if(lives<=0) over=true; }
                } else if(rk[1]>h+60) it.remove();
            }
            if (!boss) {
                boolean edge = false;
                for(float[] ch : chk) {
                    ch[5] += 0.09f; ch[3] += dir;
                    if(ch[3]>w-70 || ch[3]<70) edge=true;
                    if (waveType == 1) { ch[0] = ch[3]; ch[1] = ch[4] + (float)Math.sin(ch[5])*35; }
                    else if (waveType == 2) { ch[0] = ch[3] + (float)Math.cos(ch[5])*45; ch[1] = ch[4] + (float)Math.sin(ch[5])*35; }
                    else { ch[0] = ch[3]; ch[1] = ch[4]; }
                }
                if (edge) { dir=-dir; for(float[] ch : chk) ch[4]+=28; }
                if (f % Math.max(14, 42 - (curLvl / 2)) == 0 && !chk.isEmpty()) { float[] s=chk.get(r.nextInt(chk.size())); eggs.add(new float[]{s[0], s[1]+35, 0, 11f}); }
                for(Iterator<float[]> it=chk.iterator(); it.hasNext();) {
                    float[] ch=it.next(); drawChicken3D(c, ch[0], ch[1], 1.05f, (subWave + (int)(ch[5]*2)) % 4);
                    for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                        float[] b=bi.next();
                        if(Math.abs(b[0]-ch[0])<48 && Math.abs(b[1]-ch[1])<48) {
                            if (b[2] != 2) bi.remove();
                            ch[2] -= getPwr(selPlane) * (b[2]==1 ? 1.25f : 1f); boom(b[0], b[1], Color.YELLOW, 4);
                            if(ch[2]<=0) { coins += 10 + (curLvl * 2); kills++; shake=10; if(!muted && sCluck!=0) sp.play(sCluck, 1.0f, 1.0f, 2, 0, 0.95f + r.nextFloat()*0.15f); boom(ch[0], ch[1], Color.WHITE, 12); gift.add(new float[]{ch[0], ch[1], r.nextInt(5)==0 ? r.nextInt(3)+1 : 0, (r.nextFloat()-0.5f)*18, -14f, 0}); it.remove(); }
                            break;
                        }
                    }
                    if(ch[1]>h-120) over=true;
                }
                if (chk.isEmpty() && !boss && !over) {
                if (subWave < 9) { subWave++; coins += 10; spawnSubWave(w, h); }
                else if (subWave >= 9 && subWave < 10) { subWave = 10; barriers.clear(); boss = true; vortexT = 50; bossMax = 550 + curLvl*160; bossHp = bossMax; shellMax = 240 + curLvl*140; shellHp = shellMax; bossX = w/2f; bossType = (curLvl+subWave)%3; laserT = 0; }
                else { coins += 35 + curLvl*8; win = true; shake = 25; beep(27, 100); int earned = hitsTaken==0?3:(hitsTaken==1?2:1); if(earned>starsEarned[curLvl]) starsEarned[curLvl]=earned; save(); }
            }
        } else {
                bossX+=bossDir; if(bossX>w-140 || bossX<140) bossDir=-bossDir;
                bossShield = (bossType == 2 && (f % 160) < 55);
                if (bossType == 1) { laserT++; if (laserT % 130 > 85) { p.setColor(Color.argb(180, 255, 0, 80)); c.drawRect(bossX-25, 280, bossX+25, h, p); if (Math.abs(px - bossX) < 55 && shieldT <= 0 && f % 10 == 0) { lives--; hitsTaken++; shake=25; eggSplatT=45; splatX=px; splatY=py; if(lives<=0) over=true; } } }
                if(f%15==0) { eggs.add(new float[]{bossX-55, 290, bossType==0?1:0, 12f}); eggs.add(new float[]{bossX+55, 290, 0, 12f}); }
                drawChicken3D(c, bossX, 220, 2.8f, bossType);
                if (shellHp > 0) { p.setShader(new RadialGradient(bossX-30, 180, 150, Color.argb(210, 255, 255, 255), Color.argb(150, 180, 170, 150), Shader.TileMode.CLAMP)); c.drawOval(bossX-125, 95, bossX+125, 345, p); p.setShader(null); }
                p.setColor(Color.DKGRAY); c.drawRect(w/2f-180, 85, w/2f+180, 102, p);
                p.setColor(shellHp > 0 ? Color.WHITE : (bossShield ? Color.BLUE : Color.GREEN));
                float ratio = shellHp > 0 ? (float)shellHp/shellMax : (float)bossHp/bossMax;
                c.drawRect(w/2f-180, 85, w/2f-180+(360f*ratio), 102, p);
                for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                    float[] b=bi.next();
                    if(Math.abs(b[0]-bossX)<115 && Math.abs(b[1]-220)<115) {
                        bi.remove();
                        if (shellHp > 0) { shellHp -= getPwr(selPlane); shake=6; boom(b[0], b[1], Color.WHITE, 6); if(shellHp<=0) boom(bossX, 220, Color.WHITE, 35); }
                        else if (!bossShield) { bossHp -= getPwr(selPlane); shake=8; boom(b[0], b[1], Color.rgb(255,140,0), 7); }
                        else boom(b[0], b[1], Color.CYAN, 4);
                        if(bossHp<=0) { coins += 70 + curLvl*15; win = true; shake=35; beep(27, 120); boom(bossX, 220, Color.YELLOW, 40); int earned = hitsTaken == 0 ? 3 : (hitsTaken == 1 ? 2 : 1); if (earned > starsEarned[curLvl]) starsEarned[curLvl] = earned; save(); break; }
                    }
                }
            }
            for(Iterator<float[]> it=eggs.iterator(); it.hasNext();) {
                float[] eg=it.next(); eg[3] += 0.65f; eg[1] += eg[3];
                p.setColor(eg[2]==1 ? Color.RED : Color.rgb(255,248,225)); c.drawOval(eg[0]-12,eg[1]-16,eg[0]+12,eg[1]+16,p);
                if(Math.abs(eg[0]-px)<55 && Math.abs(eg[1]-py)<55) { it.remove(); if (shieldT <= 0) { lives--; hitsTaken++; shake=28; beep(26, 150); boom(px, py, Color.RED, 25); if(lives<=0) over=true; } else boom(px, py, Color.CYAN, 12); }
                else if(eg[1]>h) { if (eg[2]==1) { boom(eg[0], h-30, Color.RED, 20); if(Math.abs(eg[0]-px)<140 && shieldT<=0) { lives--; hitsTaken++; if(lives<=0) over=true; } } it.remove(); }
            }
            for(Iterator<float[]> it=gift.iterator(); it.hasNext();) {
                float[] g=it.next(); g[4] += 0.85f; g[0] += g[3]; g[1] += g[4]; g[5] += g[3] * 1.8f;
                if (g[0] < 30 || g[0] > w - 30) g[3] = -g[3] * 0.8f;
                if (g[2] == 0) drawRoast3D(c, g[0], g[1], g[5]);
                else { int[] gCols = {Color.RED, Color.GREEN, Color.YELLOW}; p.setColor(g[2]==1 ? gCols[(f/8)%3] : (g[2]==2 ? Color.BLUE : Color.MAGENTA)); c.drawRect(g[0]-20, g[1]-20, g[0]+20, g[1]+20, p); }
                if(Math.abs(g[0]-px)<65 && Math.abs(g[1]-py)<65) {
                    if (g[2]==0) { meatCount++; if(meatCount%5==0) wingmenT=650; toastMsg="ورك فرخة مشوي! +1"; toastT=50; coins+=15; if(meatCount>=15){ meatCount=0; nukes++; beep(27, 100); } }
                    else if(g[2]==1) { weapon=Math.min(8, weapon+1); laserType=(laserType+1)%3; }
                    else if(g[2]==2) shieldT=240; else nukes++;
                    beep(27, 60); boom(px, py, Color.CYAN, 12); it.remove();
                } else if(g[1]>h) it.remove();
            }
            for(Iterator<float[]> it=sparks.iterator(); it.hasNext();) { float[] sp=it.next(); sp[2]*=0.94f; sp[3]*=0.94f; sp[0]+=sp[2]; sp[1]+=sp[3]; sp[4]--; p.setColor((int)sp[5]); c.drawCircle(sp[0], sp[1], sp[4]/3.5f, p); if(sp[4]<=0) it.remove(); }
            if (waveMsgT > 0) {
                waveMsgT--;
                p.setColor(Color.argb(180, 0, 0, 0)); c.drawRect(0, h*0.42f, w, h*0.54f, p);
                p.setColor(Color.YELLOW); p.setTextSize(42);
                String msg = (subWave == 10) ? "⚠️ الموجة 3/3: استعد للزعيم!" : ("المستوى " + curLvl + " - الموجة " + subWave + " من 3");
                c.drawText(msg, w/2f, h*0.495f, p);
            }
            if (nukeFlash > 0) { c.drawColor(Color.argb(nukeFlash*9, 255, 255, 255)); nukeFlash--; }
            c.restore();
            p.setColor(Color.CYAN); p.setTextSize(32); c.drawText("فلوس:"+coins+"$ | فراخ:"+meatCount+"/15", 20, 68, p);
            p.setColor(Color.YELLOW); c.drawText("مرحلة "+curLvl+" [قوة:"+getPwr(selPlane)+"]", w/2f-120, 68, p);
            p.setColor(Color.RED); c.drawText("♥"+lives, w-155, 68, p);
            p.setTextSize(38); c.drawText(muted ? "🔇" : "🔊", w-65, 72, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(14f); p.setStrokeCap(Paint.Cap.ROUND);
            RectF arcR = new RectF(-45, 78, 135, 258);
            p.setColor(Color.argb(120, 60, 60, 70)); c.drawArc(arcR, -75, 85, false, p);
            p.setColor(overheated ? (f%6<3 ? Color.RED : Color.YELLOW) : (heat > 70 ? Color.rgb(255,140,0) : Color.rgb(0, 230, 120)));
            c.drawArc(arcR, -75, 85f * (heat / 100f), false, p);
            p.setStyle(Paint.Style.FILL); p.setTextSize(26); p.setColor(Color.WHITE);
            c.drawText("موجة " + subWave + "/10", 145, 115, p);
            if (nukes > 0) { p.setColor(Color.rgb(220, 40, 40)); c.drawCircle(85, h-110, 62, p); p.setColor(Color.WHITE); p.setTextSize(28); c.drawText("نووي " + nukes, 35, h-102, p); }
            postInvalidateDelayed(16);
        }
    }
}
