import os, subprocess code = '''package com.mygame.space; import android.app.Activity; import 
android.content.*; import android.graphics.*; import android.os.Bundle; import android.view.*; import 
java.util.*; public class MainActivity extends Activity {
    protected void onCreate(Bundle b) { super.onCreate(b); 
        requestWindowFeature(Window.FEATURE_NO_TITLE); getWindow().setFlags(1024, 1024); 
        setContentView(new GameView(this));
    }
    class GameView extends View { Paint p = new Paint(1); Path ship = new Path(); float px = 400, py 
        = 1200, dir = 5f, bossX = 400, bossDir = 7f; int score = 0, lvl = 1, lives = 3, weapon = 1, f 
        = 0, bossHp = 0; boolean over = false, boss = false; ArrayList<float[]> bul = new 
        ArrayList<>(), chk = new ArrayList<>(), eggs = new ArrayList<>(), gift = new ArrayList<>(); 
        Random r = new Random(); public GameView(Context c) { super(c); } void wave(int w) {
            chk.clear(); for(int row=0; row<3; row++) for(int col=0; col<5; col++) chk.add(new 
                    float[]{90 + col*((w-140)/5f), 160 + row*95, 1+(lvl/3)});
        }
        public boolean onTouchEvent(MotionEvent e) { if (over && e.getAction()==0) { score=0; lvl=1; 
            lives=3; weapon=1; boss=false; chk.clear(); bul.clear(); eggs.clear(); gift.clear(); 
            over=false; return true; } px = e.getX(); return true;
        }
        protected void onDraw(Canvas c) { int w = getWidth(), h = getHeight(); py = h - 180; if 
            (chk.isEmpty() && !boss && !over && w > 0) wave(w); c.drawColor(Color.rgb(8, 12, 30)); if 
            (over) {
                p.setColor(Color.RED); p.setTextSize(75); p.setTextAlign(Paint.Align.CENTER); 
                c.drawText("GAME OVER", w/2f, h/2f-50, p); p.setColor(Color.WHITE); 
                p.setTextSize(48); c.drawText("Score: "+score+" | Lvl: "+lvl, w/2f, h/2f+30, p); 
                p.setColor(Color.GREEN); c.drawText("Tap to Restart", w/2f, h/2f+110, p); 
                p.setTextAlign(Paint.Align.LEFT); invalidate(); return;
            }
            if (f % 11 == 0) { bul.add(new float[]{px, py-55}); if (weapon >= 2) { bul.add(new 
                float[]{px-35, py-25}); bul.add(new float[]{px+35, py-25}); }
            }
            ship.reset(); ship.moveTo(px,py-55); ship.lineTo(px-48,py+35); ship.lineTo(px,py+15); 
            ship.lineTo(px+48,py+35); ship.close(); p.setColor(Color.GREEN); c.drawPath(ship, p); 
            p.setColor(Color.RED); for(Iterator<float[]> it=bul.iterator(); it.hasNext();) { float[] 
            b=it.next(); b[1]-=30; c.drawRect(b[0]-6,b[1],b[0]+6,b[1]+28,p); if(b[1]<0) it.remove(); 
            }
            if (!boss) { boolean edge = false; for(float[] ch : chk) { ch[0]+=dir; if(ch[0]>w-70 || 
                ch[0]<70) edge=true; } if (edge) { dir=-dir; for(float[] ch : chk) ch[1]+=25; } if (f 
                % Math.max(18, 42-lvl*3) == 0 && !chk.isEmpty()) { float[] 
                s=chk.get(r.nextInt(chk.size())); eggs.add(new float[]{s[0], s[1]+35}); } 
                for(Iterator<float[]> it=chk.iterator(); it.hasNext();) {
                    float[] ch=it.next(); p.setColor(Color.WHITE); c.drawCircle(ch[0], ch[1], 32, p); 
                    p.setColor(Color.RED); c.drawCircle(ch[0], ch[1]-30, 10, p); 
                    p.setColor(Color.YELLOW); c.drawCircle(ch[0], ch[1]+6, 10, p); 
                    for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                        float[] b=bi.next(); if(Math.abs(b[0]-ch[0])<42 && Math.abs(b[1]-ch[1])<42) { 
                            bi.remove(); ch[2]--; if(ch[2]<=0) { score+=20; if(r.nextInt(5)==0) 
                            gift.add(new float[]{ch[0], ch[1]}); it.remove(); } break;
                        }
                    }
                    if(ch[1]>py-40) over=true;
                }
                if (chk.isEmpty() && !over) { boss=true; bossHp=80+(lvl*50); bossX=w/2f; }
            } else {
                bossX+=bossDir; if(bossX>w-130 || bossX<130) bossDir=-bossDir; if(f%20==0) { 
                eggs.add(new float[]{bossX-45, 260}); eggs.add(new float[]{bossX+45, 260}); } 
                p.setColor(Color.rgb(255,193,7)); c.drawCircle(bossX, 210, 90, p); 
                p.setColor(Color.RED); c.drawCircle(bossX-30, 190, 15, p); c.drawCircle(bossX+30, 
                190, 15, p); for(Iterator<float[]> bi=bul.iterator(); bi.hasNext();) {
                    float[] b=bi.next(); if(Math.abs(b[0]-bossX)<95 && Math.abs(b[1]-210)<95) { 
                        bi.remove(); bossHp-=5; if(bossHp<=0) { score+=150; lvl++; boss=false; 
                        wave(w); break; }
                    }
                }
            }
            p.setColor(Color.rgb(255,248,225)); for(Iterator<float[]> it=eggs.iterator(); 
            it.hasNext();) {
             
