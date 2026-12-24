package com.mygame.space;
import android.content.*;import android.graphics.*;import java.util.*;
public class CI4System {
 public static final String[] WP={"الأيون","النيوترون","الليزر","قلاية البرق","البورون","الفوتونات","البوزيترون","فولكان","البلازما","شوكة الأواني"};
 public static final int[] WC={0xFFFF3333,0xFF33FF55,0xFFFF0044,0xFF33CCFF,0xFF00FF99,0xFFFF9900,0xFF66FFFF,0xFFFFDD00,0xFFFF44FF,0xFFFFFFFF};
 public static int keys=0,food=0,wepIdx=0,wepLvl=1,sats=0,shakeT=0;
 public static Bitmap[] bgs=new Bitmap[5];
 public static ArrayList<float[]> gifts=new ArrayList<>(),foods=new ArrayList<>(),feathers=new ArrayList<>();
 public static void init(Context x){SharedPreferences s=x.getSharedPreferences("ci4",0);keys=s.getInt("k",0);food=s.getInt("f",0);wepIdx=s.getInt("w",0);wepLvl=s.getInt("l",1);sats=s.getInt("s",0);for(int i=0;i<5;i++){int id=x.getResources().getIdentifier("galaxy_bg_"+(i+1),"drawable",x.getPackageName());if(id!=0)bgs[i]=BitmapFactory.decodeResource(x.getResources(),id);}}
 public static void save(Context x){x.getSharedPreferences("ci4",0).edit().putInt("k",keys).putInt("f",food).putInt("w",wepIdx).putInt("l",wepLvl).putInt("s",sats).apply();}
 public static void drop(float x,float y,Random r){
  for(int i=0;i<8;i++) feathers.add(new float[]{x,y,(r.nextFloat()-0.5f)*12,(r.nextFloat()-0.5f)*12,35});
  shakeT=5; int v=r.nextInt(100);
  if(v<18)gifts.add(new float[]{x,y,r.nextInt(10)});else if(v<52)foods.add(new float[]{x,y,r.nextInt(4)});
 }
 public static void draw(Canvas c,Paint p,float px,float py,float w,float h,int lvl,Context x){
  if(shakeT>0){shakeT--;c.translate((float)(Math.random()-0.5)*14,(float)(Math.random()-0.5)*14);}
  for(int i=feathers.size()-1;i>=0;i--){float[] ft=feathers.get(i);ft[0]+=ft[2];ft[1]+=ft[3]+1.5f;ft[4]--;if(ft[4]<=0){feathers.remove(i);continue;}p.setColor(Color.argb((int)ft[4]*7,255,255,255));c.drawOval(ft[0]-8,ft[1]-4,ft[0]+8,ft[1]+4,p);}
  for(int s=0;s<sats;s++){float sx=px+(s%2==0?-1:1)*(55+(s/2)*30);p.setColor(0xFF00E5FF);c.drawCircle(sx,py+15,10,p);p.setColor(WC[wepIdx]);c.drawRect(sx-2,py-300,sx+2,py,p);}
  if(wepIdx==3||wepIdx==6){p.setColor(WC[wepIdx]);p.setStrokeWidth(4+wepLvl);c.drawLine(px,py-60,px+(float)(Math.random()-0.5)*40,0,p);}
  for(int i=gifts.size()-1;i>=0;i--){float[] g=gifts.get(i);g[1]+=4.5f;p.setColor(WC[(int)g[2]]);c.drawRoundRect(g[0]-18,g[1]-18,g[0]+18,g[1]+18,6,6,p);p.setColor(-1);c.drawRect(g[0]-3,g[1]-18,g[0]+3,g[1]+18,p);if(Math.hypot(g[0]-px,g[1]-py)<65){if(wepIdx==(int)g[2])wepLvl=Math.min(12,wepLvl+1);else wepIdx=(int)g[2];save(x);gifts.remove(i);}else if(g[1]>h)gifts.remove(i);}
  for(int i=foods.size()-1;i>=0;i--){float[] d=foods.get(i);d[1]+=5f;int t=(int)d[2];p.setColor(t==3?0xFFFFD700:0xFFB85A14);c.drawCircle(d[0],d[1],14,p);if(Math.hypot(d[0]-px,d[1]-py)<65){if(t==3)wepLvl=Math.min(12,wepLvl+1);else food+=(t+1)*5;if(food>=50){food-=50;keys++;}save(x);foods.remove(i);}else if(d[1]>h)foods.remove(i);}
  p.setTextAlign(Paint.Align.LEFT);p.setTextSize(26);p.setColor(0xFFFFD700);c.drawText("🔑 "+keys+" | 🍗 "+food+"/50 | 🛰️ "+sats,25,115,p);
  p.setColor(WC[wepIdx]);c.drawText("🔫 "+WP[wepIdx]+" [Lv."+wepLvl+"/12]",25,148,p);
 }
}
