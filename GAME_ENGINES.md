# محركات تشغيل اللعبة (Game Engines) - حرب الفراخ

يعتمد المشروع على معمارية هجينة تجمع بين سرعة C++ ومرونة Java:

## 1. Custom C++ OpenGL ES 2.0 Engine
- المسار: cpp/game_engine.cpp
- الوظيفة: تشغيل حلقة اللعبة (Game Loop)، حسابات الفيزياء، كشف التصادمات (Collision Detection)، والرسم المباشر على كرت الشاشة عبر OpenGL ES 2.0.
- مكتبة الإخراج: libnative-lib.so

## 2. JNI Bridge (جسر التواصل)
- المسار: src/com/mygame/space/NativeBridge.java
- الوظيفة: نقل إحداثيات اللمس من Java إلى C++ واستقبال حالة النقاط والإطارات.

## 3. OpenGL Surface & Android UI Layer (Java)
- المسارات:
  - src/com/mygame/space/NativeGameSurface.java (شاشة عرض محرك OpenGL ES 2.0)
  - src/com/mygame/space/GameView.java (المحرك الكلاسيكي المبني على Canvas 2D والقوائم والمتجر)
  - src/com/mygame/space/MainActivity.java و IntroActivity.java (إدارة دورة حياة التطبيق والشاشات)
