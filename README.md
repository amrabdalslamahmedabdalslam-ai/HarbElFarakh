# 🐔 حرب الفراخ — HarbElFarakh

لعبة شوتر فضائي 2D (على نمط ألعاب الدجاج الغازي) مبنية بمعمارية **Hybrid** احترافية:

```
┌──────────────────────────────────────────────────────────────┐
│ Java — Android Application Layer                             │
│ MainActivity · GameSurfaceView · القوائم · الصوت · التخزين  │
│ دورة الحياة · اللمس · الصلاحيات · أفضل نتيجة                │
└───────────────────────────┬──────────────────────────────────┘
                            │ JNI (أوامر + لمس + أحداث خفيفة فقط)
┌───────────────────────────▼──────────────────────────────────┐
│ C++ — Native Game Engine (المالك الوحيد لحالة اللعب)         │
│ Game Loop 120Hz · Waves · Chicken/Boss AI · Collisions       │
│ Bullets/Eggs/Missiles · Particles · Score/Combo              │
│ OpenGL ES Renderer (خيط رسم أصلي واحد — EGL من C++)          │
└──────────────────────────────────────────────────────────────┘
```

**Single Source of Truth:** كل بيانات الكيانات ومنطق اللعبة في C++ فقط.
Java لا يحتفظ بأي نسخة من حالة الكيانات؛ يتلقى أحداثاً خفيفة (صوت/حالة)
ويقرأ النقاط لحظياً عند الحاجة (شاشة النهاية). الرسم يقرأ المحرك نفسه
من نفس خيط التحديث — صفر نسخ، صفر مزامنة، صفر استدعاءات JNI لكل إطار.
التفاصيل الكاملة في [`docs/ARCHITECTURE_AR.md`](docs/ARCHITECTURE_AR.md).

## 🎮 اللعبة

- 4 تشكيلات دوّارة (صف / V / أعمدة غوّاصة / سرب مداري) بصعوبة تصاعدية
- **زعيم كل 5 موجات: الأم العملاقة** — وابل بيض، بيض موجّه، استدعاء صيصان، غضب عند انخفاض الصحة
- 6 مستويات نيران + صواريخ موجّهة + درع + كومبو ×5
- رسومات إجرائية 100% (Sprites مولّدة بالكود في أطلس واحد) وأصوات مولّدة برمجياً (WAV)
- التحكم: اسحب السفينة بإصبعك/الماوس (إطلاق تلقائي)، نقرة مزدوجة أو زر 🚀 = صاروخ

## 🛠 البناء

**المتطلبات:** JDK 17+ · Android SDK 34 · Build-Tools 34.0.0 · NDK 26.3.11579264 · CMake 3.22.1
(كلها مثبتة بالأدوات الرسمية `sdkmanager`؛ انظر تقرير البناء للنسخ الدقيقة المستخدمة فعلياً هنا).

```bash
./gradlew assembleDebug            # APK شامل: armeabi-v7a + arm64-v8a + x86_64
# على أجهزة ضعيفة الذاكرة يمكن تقييد المعماريات فعلياً:
./gradlew assembleDebug -PharbAbis=arm64-v8a --no-parallel --max-workers=2
```

الناتج: `app/build/outputs/apk/debug/app-debug.apk` — Debug APK قابل للتثبيت مباشرة
(توقيع v2 بمفتاح Debug). نسخة مبنية وجاهزة مرفقة أيضاً في جذر المشروع: `HarbElFarakh-debug.apk`.

## 🧪 الاختبارات

```bash
# 1) اختبار مضيف لمحرك C++ (بدون Android) — يشغّل موجات/زعيم/تصادم فعلياً:
g++ -std=c++17 -O2 -I app/src/main/cpp/engine \
  app/src/main/cpp/engine/game_engine.cpp \
  app/src/main/cpp/engine/atlas.cpp \
  native-tests/host_test.cpp -o /tmp/harb_host_test && /tmp/harb_host_test

# 2) Lint:
./gradlew lintDebug
```

## 📁 البنية

```
HarbElFarakh/
├── app/src/main/
│   ├── java/com/harbelfarakh/game/
│   │   ├── MainActivity.java        # دورة حياة + واجهات + أحداث
│   │   ├── GameSurfaceView.java     # سطح + لمس فقط (بدون أي رسم)
│   │   ├── NativeBridge.java        # عقد JNI الوحيد
│   │   ├── GameEventListener.java   # أحداث المحرك -> Java
│   │   ├── audio/SoundManager.java  # SoundPool لكل الأصوات
│   │   └── settings/SettingsManager.java  # تفضيلات + أفضل نتيجة
│   ├── cpp/
│   │   ├── native_bridge.cpp        # JNI + خيط الرسم والتحديث الأصلي
│   │   ├── CMakeLists.txt
│   │   └── engine/
│   │       ├── game_engine.h/.cpp   # منطق اللعبة الكامل (C++ خالص)
│   │       ├── atlas.h/.cpp         # رسومات إجرائية (C++ خالص)
│   │       └── renderer.h/.cpp      # OpenGL ES 2.0 + EGL
│   └── res/                         # Layouts + أيقونة + أصوات WAV مولّدة
├── native-tests/host_test.cpp       # اختبار مضيف للمحرك
├── tools/generate_sounds.py         # توليد الأصوات (قابل لإعادة التشغيل)
└── docs/                            # المعمارية وتقرير البناء والاختبار
```

## البناء السحابي

- **GitHub Actions** يبني مشروع Hybrid الحالي (Java+JNI+C++) تلقائياً
  عند الدفع للفرع `hybrid-cpp`:
  [`.github/workflows/android-cloud-build.yml`](.github/workflows/android-cloud-build.yml)
- **Unity Cloud Build**: أُضيفت نسخة Unity كاملة (C#) في
  `Assets/` + `Packages/` + `ProjectSettings/` جاهزة للبناء السحابي.
  التفاصيل والخطوات: [docs/UNITY_CLOUD_BUILD_AR.md](docs/UNITY_CLOUD_BUILD_AR.md)

## المهمات

اللعبة منظمة الآن في **١٠ مهمات** على نمط Chicken Invaders:
خريطة اختيار بأقفال ونجوم، كل مهمة ٥ موجات تنتهي بزعيم،
والفوز يفتح المهمة التالية — وبعد العاشرة مجرة جديدة أصعب.
التفاصيل والقواعد: [docs/MISSIONS_AR.md](docs/MISSIONS_AR.md)
