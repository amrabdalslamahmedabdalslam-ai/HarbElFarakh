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
        super.onCreate(b); requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(1024, 1024); setContentView(new GameView(this));
    }
    class GameView extends View {
        Paint p = new Paint(1); Path plane = new Path(); SharedPreferences prefs; ToneGenerator tg; Random r = new Random();
        float px = 400, py = 1200, targetX = 400, targetY = 1200, vx = 0, vy = 0, bankAngle = 0;
        float dir = 5f, bossX = 400, bossDir = 7f, shake = 0, heat = 0;
        int state = 0, coins = 0, selPlane = 0, unlocked = 1, lvlPage = 0, shopPage = 0, nukes = 2, meatCount = 0;
        int[] prices = {0, 200, 450, 800, 1300, 2000, 3000, 4500, 6500, 10000}, pwr = {10, 18, 28, 40, 55, 75, 100, 135, 180, 250};
        int[] pLives = {3, 3, 4, 4, 5, 5, 6, 6, 7, 8}, pShots = {1, 2, 2, 3, 3, 4, 4, 5, 5, 7}, starsEarned = new int[101], upg = new int[10];
        String[] names = {"1. الصقر", "2. الأفعى", "3. الدبور", "4. الكوبرا", "5. العنقاء", "6. الجبار", "7. الشبح", "8. النجم", "9. المدمر", "10. الأسطورة"};
        int[] pCol = {Color.rgb(0,230,118), Color.rgb(0,176,255), Color.rgb(0,229,255), Color.rgb(179,136,255), Color.rgb(255,215,0), Color.rgb(255,145,0), Color.rgb(255,61,0), Color.rgb(245,0,87), Color.rgb(213,0,249), Color.WHITE};
        int curLvl = 1, lives = 3, weapon = 1, laserType = 0, f = 0, bossHp = 0, bossMax = 100, hitsTaken = 0, shieldT = 0, nukeFlash = 0, bossType = 0, laserT = 0, waveType = 0;
        boolean over = false, win = false, boss = false, muted = false, bossShield = false, overheated = false, firing = false;
        ArrayList<float[]> bul = new ArrayList<>(), chk = new ArrayList<>(), eggs = new ArrayList<>(), gift = new ArrayList<>(), bgStars = new ArrayList<>(), sparks = new ArrayList<>();
        public GameView(Context c) {
            super(c); prefs = c.getSharedPreferences("chicken_pro", 0);
            coins = prefs.getInt("coins", 0); selPlane = prefs.getInt("sel", 0); unlocked = prefs.getInt("unl", 1);
            nukes = prefs.getInt("nukes", 2); muted = prefs.getBoolean("mute", false);
            for(int i=1; i<=100; i++) starsEarned[i] = prefs.getInt("st_"+i, 0);
            for(int i=0; i<10; i++) upg[i] = prefs.getInt("upg_"+i, 1);
            try { tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 65); } catch (Exception ignored) {}
            for(int i=0; i<50; i++) bgStars.add(new float[]{r.nextInt(1200), r.nextInt(2000), r.nextInt(4)+1});
        }
        void save() {
            SharedPreferences.Editor e = prefs.edit().putInt("coins", coins).putInt("sel", selPlane).putInt("unl", unlocked).putInt("nukes", nukes).putBoolean("mute", muted);
            for(int i=1; i<=100; i++) e.putInt("st_"+i, starsEarned[i]);
            for(int i=0; i<10; i++) e.putInt("upg_"+i, upg[i]); e.apply();
        }
        void beep(int t, int d) { if(!muted && tg!=null) try { tg.startTone(t, d); } catch (Exception ignored) {} }
        void boom(float x, float y, int col, int cnt) { for(int i=0; i<cnt; i++) sparks.add(new float[]{x, y, (r.nextFloat()-0.5f)*20, (r.nextFloat()-0.5f)*20, 26, col}); }
        int getPwr(int i) { return pwr[i] + (upg[i] - 1) * (10 + i * 5); }
        void triggerNuke() {
            if (nukes <= 0) return;
            nukes--; save(); nukeFlash = 25; shake = 45; beep(27, 250); eggs.clear();
            for(float[] ch : chk) { coins += 10 + curLvl; boom(ch[0], ch[1], Color.YELLOW, 12); }
            chk.clear();
            if (boss && !bossShield) { bossHp -= getPwr(selPlane) * 15; boom(bossX, 220, Color.RED, 35); }
        }
        void startLevel(int lvl, int w, int h) {
            curLvl = lvl; lives = pLives[selPlane]; weapon = 1; hitsTaken = 0; shieldT = 120; laserT = 0; heat = 0; overheated = false;
            px = w / 2f; py = h - 180; targetX = px; targetY = py; vx = 0; vy = 0; bankAngle = 0;
            over = false; win = false; boss = false; chk.clear(); bul.clear(); eggs.clear(); gift.clear();
            waveType = lvl % 3;
            int rows = Math.min(5, 2 + (lvl / 15)), hpPerChicken = 10 + (lvl * 7);
            for(int row=0; row<rows; row++)
                for(int col=0; col<5; col++) {
                    float bx = 90 + col*((w-140)/5f), by = 160 + row*88;
                    chk.add(new float[]{bx, by, hpPerChicken, bx, by, (row*5+col)*0.4f});
                }
            state = 1;
        }
        public boolean onTouchEvent(MotionEvent e) {
            float tx = e.getX(), ty = e.getY(); int w = getWidth(), h = getHeight();
            int act = e.getAction();
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) firing = false;
            if (act == MotionEvent.ACTION_DOWN) {
                firing = true;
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
            if (state == 1) {
                targetX = Math.max(60, Math.min(w - 60, tx));
                targetY = Math.max(350, Math.min(h - 100, ty - 70));
            }
            return true;
        }
        void drawPlane(Canvas c, float x, float y, int type, float tilt) {
            c.save();
            c.translate(x, y);
            c.rotate(tilt);
            float span = 55 + type * 4;
            plane.reset(); plane.moveTo(0, -20); plane.lineTo(-span, 28); plane.lineTo(-span, 42); plane.lineTo(0, 18); plane.lineTo(span, 42); plane.lineTo(span, 28); plane.close();
            p.setColor(pCol[type]); p.setAlpha(180); c.drawPath(plane, p); p.setAlpha(255);
            plane.reset(); plane.moveTo(0, -72); plane.lineTo(-18, 45); plane.lineTo(18, 45); plane.close();
            p.setColor(pCol[type]); c.drawPath(plane, p);
            p.setColor(Color.WHITE); c.drawOval(-7, -28, 7, 2, p);
            c.restore();
            if (shieldT > 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6); p.setColor(Color.CYAN); c.drawCircle(x, y, 78 + (float)Math.sin(f*0.3)*5, p); p.setStyle(Paint.Style.FILL); }
        }
        void drawChicken(Canvas c, float x, float y, float sc, int bType) {
            float fl = (float)Math.sin(f * 0.3f) * 8 * sc;
            p.setColor(bType==1 ? Color.MAGENTA : (bType==2 ? Color.CYAN : Color.rgb(255, 110, 64)));
            c.drawOval(x-44*sc, y-12*sc+fl, x-16*sc, y+16*sc+fl, p); c.drawOval(x+16*sc, y-12*sc+fl, x+44*sc, y+16*sc+fl, p);
            p.setColor(bType==2 ? Color.rgb(180,230,255) : Color.WHITE); c.drawCircle(x, y, 30*sc, p);
            p.setColor(Color.RED); c.drawCircle(x, y-32*sc, 10*sc, p);
            p.setColor(Color.rgb(255, 160, 0)); c.drawOval(x-9*sc, y-2*sc, x+9*sc, y+10*sc, p);
            if (bType == 2 && bossShield) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8); p.setColor(Color.BLUE); c.drawCircle(x, y, 38*sc, p); p.setStyle(Paint.Style.FILL); }
        }
        void drawRoast(Canvas c, float x, float y, float rot) {
            c.save(); c.translate(x, y); c.rotate(rot);
            p.setColor(Color.WHITE); c.drawRect(-4, -24, 4, 5, p); c.drawCircle(-5, -24, 5, p); c.drawCircle(5, -24, 5, p);
            p.setColor(Color.rgb(205, 102, 29)); c.drawOval(-16, -8, 16, 22, p);
            c.restore();
        }
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight(); f++;
            if (f % 18 == 0 && !muted) { int[] notes = {0, 2, 4, 7, 4, 2}; beep(notes[(f/18)%6], 35); }
            c.save();
            if (shake > 0) { c.translate((r.nextFloat()-0.5f)*shake, (r.nextFloat()-0.5f)*shake); shake *= 0.85f; if(shake<1) shake=0; }
            c.drawColor(Color.rgb(4, 6, 18));
            for(float[] s : bgStars) { s[1] += s[2]*3; if(s[1]>h){ s[1]=0; s[0]=r.nextInt(Math.max(1,w)); } p.setColor(Color.argb(150, 180, 220, 255)); c.drawCircle(s[0], s[1], s[2], p); }
            p.setTextAlign(Paint.Align.CENTER);
            if (state == 0) {
                p.setColor(Color.YELLOW); p.setTextSize(52); c.drawText("حرب الفراخ في الفضاء", w/2f, 82, p);
                p.setColor(Color.LTGRAY); p.setTextSize(28); c.drawText("تطوير: GeoAMR", w/2f, 120, p);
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
                c.restore(); invalidate(); return;
            }
            if (state == 2) {
                p.setColor(Color.YELLOW); p.setTextSize(46); c.drawText("المتجر والترقية (" + (shopPage+1) + "/2)", w/2f, 85, p);
                p.setColor(Color.CYAN); p.setTextSize(34); c.drawText("معاك: " + coins + "$  |  قنابل نووية: " + nukes, w/2f, 140, p);
                for (int idx = 0; idx < 5; idx++) {
                    int i = shopPage * 5 + idx; float by = 260 + idx * 165;
                    p.setColor(selPlane == i ? Color.rgb(0, 90, 60) : Color.rgb(25, 35, 65)); c.drawRoundRect(40, by-68, w-40, by+68, 22, 22, p);
                    drawPlane(c, 120, by+10, i, 0);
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
                c.restore(); invalidate(); return;
            }
            if (over || win) {
                c.restore(); p.setColor(win ? Color.GREEN : Color.RED); p.setTextSize(65); c.drawText(win ? "عاش! خلصت مرحلة " + curLvl : "خسرت يا بطل!", w/2f, h/2f-80, p);
                if (win) { int earned = hitsTaken == 0 ? 3 : (hitsTaken == 1 ? 2 : 1); String st = (earned>=1?"★ ":"☆ ") + (earned>=2?"★ ":"☆ ") + (earned>=3?"★":"☆"); p.setColor(Color.YELLOW); p.setTextSize(65); c.drawText(st, w/2f, h/2f+10, p); }
                p.setColor(Color.WHITE); p.setTextSize(42); c.drawText("اضغط عشان تكمل", w/2f, h/2f+100, p); p.setTextAlign(Paint.Align.LEFT); invalidate(); return;
            }
            // فيزياء حركة الطائرة (عزم الدوران والانزلاق الناعم + الإمالة)
            vx = (targetX - px) * 0.22f;
            vy = (targetY - py) * 0.22f;
            px += vx; py += vy;
            bankAngle = Math.max(-28f, Math.min(28f, vx * 0.9f));

            if (shieldT > 0) shieldT--;
            if (firing && !overheated) { heat += 0.9f; if (heat >= 100) { heat = 100; overheated = true; beep(26, 120); } }
            else { heat = Math.max(0, heat - 1.4f); if (heat <= 25) overheated = false; }
            p.setTextAlign(Paint.Align.LEFT);
            int fireDelay = Math.max(4, 11 - (selPlane / 2) - (upg[selPlane] / 4));
            if (firing && !overheated && f % fireDelay == 0) {
                beep(24, 20); int totalShots = Math.min(7, pShots[selPlane] + (weapon - 1));
                for (int s = 0; s < totalShots; s++) { float offset = (s - (totalShots - 1) / 2f) * 26f; bul.add(new float[]{px + offset, py - 60 + Math.abs(offset)*0.4f, laserType, vx * 0.15f}); }
            }
            drawPlane(c, px, py, selPlane, bankAngle);
            for(Iterator<float[]> it=bul.iterator(); it.hasNext();) {
                float[] b=it.next(); b[0]+=b[3]; b[1]-=36;
                if (b[2]==1) { p.setColor(Color.rgb(255, 60, 0)); c.drawCircle(b[0], b[1], 13, p); }
                else if (b[2]==2) { p.setColor(Color.YELLOW); c.drawRect(b[0]-4, b[1], b[0]+4, b[1]+45, p); }
                else { p.setColor(Color.CYAN); c.drawRoundRect(b[0]-5, b[1], b[0]+5, b[1]+35, 5, 5, p); }
                if(b[1]<0) it.remove();
            }
            if (!boss) {
                boolean edge = false;
                for(float[] ch : chk) {
                    ch[5] += 0.06f; ch[3] += dir;
                    if(ch[3]>w-70 || ch[3]<70) edge=true;
                    if (waveType == 1) { ch[0] = ch[3]; ch[1] = ch[4] + (float)Math.sin(ch[5])*35; }
                    else if (waveType == 2) { ch[0] = ch[3] + (float)Math.cos(ch[5])*45; ch[1] = ch[4] + (float)Math.sin(ch[5])*35; }
                    else { ch[0] = ch[3]; ch[1] = ch[4]; }
                }
                if (edge) { dir=-dir; for(float[] ch : chk) ch[4]+=22; }
                if (f % Math.max(12, 38-(curLvl/3)) == 0 && !chk.isEmpty()) { float[] s=chk.get(r.nextInt(chk.size())); eggs.add(new float[]{s[0], s[1]+35, 0, 5f}); }
                for(Iterator<float[]> it=chk.iterator(); it.hasNext();) {
                    float[] ch=it.next(); drawChicken(c, ch[0], ch[1], 1.0f, 0);
                    for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                        float[] b=bi.next();
                        if(Math.abs(b[0]-ch[0])<(b[2]==1?60:45) && Math.abs(b[1]-ch[1])<45) {
                            bi.remove(); ch[2] -= getPwr(selPlane) * (b[2]==2 ? 1.3f : 1f); boom(b[0], b[1], Color.YELLOW, 5);
                            if(ch[2]<=0) { coins += 10 + (curLvl * 2); shake=12; beep(25, 40); boom(ch[0], ch[1], Color.WHITE, 14); gift.add(new float[]{ch[0], ch[1], r.nextInt(5)==0 ? r.nextInt(3)+1 : 0, (r.nextFloat()-0.5f)*14, -12f, 0}); it.remove(); }
                            break;
                        }
                    }
                    if(ch[1]>h-120) over=true;
                }
                if (chk.isEmpty() && !over) {
                    if (curLvl % 5 == 0) { boss=true; bossMax=250 + (curLvl * 160); bossHp=bossMax; bossX=w/2f; bossType=(curLvl/5)%3; laserT=0; }
                    else { coins += 20 + curLvl*5; win = true; shake=20; beep(27, 100); int earned = hitsTaken == 0 ? 3 : (hitsTaken == 1 ? 2 : 1); if (earned > starsEarned[curLvl]) starsEarned[curLvl] = earned; save(); }
                }
            }
            else {
                bossX+=bossDir; if(bossX>w-140 || bossX<140) bossDir=-bossDir;
                bossShield = (bossType == 2 && (f % 180) < 60);
                if (bossType == 1) { laserT++; if (laserT % 140 > 90) { p.setColor(Color.argb(180, 255, 0, 80)); c.drawRect(bossX-25, 280, bossX+25, h, p); if (Math.abs(px - bossX) < 55 && shieldT <= 0 && f % 10 == 0) { lives--; hitsTaken++; shake=25; if(lives<=0) over=true; } } }
                if(f%18==0) { eggs.add(new float[]{bossX-55, 290, bossType==0?1:0, 6f}); eggs.add(new float[]{bossX+55, 290, 0, 6f}); }
                drawChicken(c, bossX, 220, 2.8f, bossType);
                p.setColor(Color.DKGRAY); c.drawRect(w/2f-180, 100, w/2f+180, 118, p);
                p.setColor(bossShield ? Color.BLUE : Color.GREEN); c.drawRect(w/2f-180, 100, w/2f-180+(360f*bossHp/bossMax), 118, p);
                for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                    float[] b=bi.next();
                    if(Math.abs(b[0]-bossX)<105 && Math.abs(b[1]-220)<105) {
                        bi.remove();
                        if (!bossShield) { bossHp -= getPwr(selPlane); shake=8; boom(b[0], b[1], Color.rgb(255,140,0), 7); } else boom(b[0], b[1], Color.CYAN, 4);
                        if(bossHp<=0) { coins += 70 + curLvl*15; win = true; shake=35; beep(27, 120); boom(bossX, 220, Color.YELLOW, 40); int earned = hitsTaken == 0 ? 3 : (hitsTaken == 1 ? 2 : 1); if (earned > starsEarned[curLvl]) starsEarned[curLvl] = earned; save(); break; }
                    }
                }
            }
            // فيزياء تسارع البيض بالجاذبية
            for(Iterator<float[]> it=eggs.iterator(); it.hasNext();) {
                float[] eg=it.next(); eg[3] += 0.35f; eg[1] += eg[3];
                p.setColor(eg[2]==1 ? Color.RED : Color.rgb(255,248,225)); c.drawOval(eg[0]-12,eg[1]-16,eg[0]+12,eg[1]+16,p);
                if(Math.abs(eg[0]-px)<55 && Math.abs(eg[1]-py)<55) { it.remove(); if (shieldT <= 0) { lives--; hitsTaken++; shake=28; beep(26, 150); boom(px, py, Color.RED, 25); if(lives<=0) over=true; } else boom(px, py, Color.CYAN, 12); }
                else if(eg[1]>h) { if (eg[2]==1) { boom(eg[0], h-30, Color.RED, 20); if(Math.abs(eg[0]-px)<140 && shieldT<=0) { lives--; hitsTaken++; if(lives<=0) over=true; } } it.remove(); }
            }
            // فيزياء القفز والجاذبية والارتداد لأفخاذ الدجاج والهدايا
            for(Iterator<float[]> it=gift.iterator(); it.hasNext();) {
                float[] g=it.next(); g[4] += 0.55f; g[0] += g[3]; g[1] += g[4]; g[5] += g[3] * 1.5f;
                if (g[0] < 30 || g[0] > w - 30) g[3] = -g[3] * 0.8f;
                if (g[2] == 0) drawRoast(c, g[0], g[1], g[5]);
                else { p.setColor(g[2]==1 ? Color.CYAN : (g[2]==2 ? Color.BLUE : Color.RED)); c.drawCircle(g[0],g[1],22,p); }
                if(Math.abs(g[0]-px)<65 && Math.abs(g[1]-py)<65) {
                    if (g[2]==0) { meatCount++; coins+=15; if(meatCount>=15){ meatCount=0; nukes++; beep(27, 100); } }
                    else if(g[2]==1) { weapon=Math.min(3, weapon+1); laserType=(laserType+1)%3; }
                    else if(g[2]==2) shieldT=240; else nukes++;
                    beep(27, 60); boom(px, py, Color.CYAN, 12); it.remove();
                } else if(g[1]>h) it.remove();
            }
            for(Iterator<float[]> it=sparks.iterator(); it.hasNext();) { float[] sp=it.next(); sp[2]*=0.95f; sp[3]*=0.95f; sp[0]+=sp[2]; sp[1]+=sp[3]; sp[4]--; p.setColor((int)sp[5]); c.drawCircle(sp[0], sp[1], sp[4]/4f, p); if(sp[4]<=0) it.remove(); }
            if (nukeFlash > 0) { c.drawColor(Color.argb(nukeFlash*9, 255, 255, 255)); nukeFlash--; }
            c.restore();
            p.setColor(Color.CYAN); p.setTextSize(32); c.drawText("فلوس:"+coins+"$ | فراخ:"+meatCount+"/15", 20, 68, p);
            p.setColor(Color.YELLOW); c.drawText("م"+curLvl, w/2f+40, 68, p);
            p.setColor(Color.RED); c.drawText("♥"+lives, w-155, 68, p);
            p.setTextSize(38); c.drawText(muted ? "🔇" : "🔊", w-65, 72, p);
            p.setColor(Color.DKGRAY); c.drawRect(25, 88, 265, 108, p);
            p.setColor(overheated ? Color.RED : (heat > 70 ? Color.rgb(255,140,0) : Color.GREEN));
            c.drawRect(25, 88, 25 + (240f * heat / 100f), 108, p);
            if (nukes > 0) { p.setColor(Color.rgb(220, 40, 40)); c.drawCircle(85, h-110, 62, p); p.setColor(Color.WHITE); p.setTextSize(28); c.drawText("نووي " + nukes, 35, h-102, p); }
            invalidate();
        }
    }
}
