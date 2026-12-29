# معمارية HarbElFarakh — Hybrid Java + JNI + C++

## 1) توزيع المسؤوليات (كما هو منفّذ فعلياً)

### Java — Android Application Layer
| الملف | المسؤولية |
|---|---|
| `MainActivity` | دورة حياة التطبيق، ملء الشاشة Immersive، ربط الواجهات، استقبال أحداث المحرك وتحديث اللوحات، حفظ أفضل نتيجة عند انتهاء اللعبة |
| `GameSurfaceView` | تسليم `Surface` للمحرك عند الإنشاء/التدمير، تمرير أحداث اللمس كما هي، اكتشاف النقرة المزدوجة (= أمر صاروخ) |
| `NativeBridge` | عقد JNI الوحيد: 10 دوال Native + أوامر تحكم — لا منطق لعب إطلاقاً |
| `SoundManager` | كل الصوت في Java: SoundPool + 15 ملف WAV مولّد برمجياً، ترجمة أحداث المحرك إلى أصوات |
| `SettingsManager` | SharedPreferences: تفضيل الصوت + أفضل نتيجة + عدد الجولات |

### C++ — Native Game Engine (المالك الوحيد لحالة اللعب)
| الملف | المسؤولية |
|---|---|
| `engine/game_engine.*` | Game State Machine، Waves (4 تشكيلات + زعيم كل 5)، Chicken AI (Row/Vee/Dive/Ellipse)، Boss AI (وابل/توجيه/استدعاء/غضب)، Bullets، Eggs، Missiles موجّهة، PowerUps، Collision، Particles، Score/Combo/Coins، قائمة أحداث للصوت |
| `engine/atlas.*` | كل الرسومات توليداً إجرائياً في أطلس RGBA واحد 1024×1024 (سفينة، دجاج بإطاري رفرفة، زعيم، بيض، رصاص، صاروخ، لهب، ريش، قلوب، قوى P/S/M، خلفية سُدم ونجوم، خط 5×7 كامل) |
| `engine/renderer.*` | OpenGL ES 2.0: سياق EGL على الـ ANativeWindow، Shaders، دفعة رسم واحدة لكل إطار من الأطلس، HUD والنصوص والاهتزاز |
| `native_bridge.cpp` | JNI exports + خيط الرسم الأصلي: حلقة Fixed-Step ‏120Hz (Accumulator بحد أقصى 6 خطوات + رمي الزائد) + استدعاءات المستمع (صوت/حالة) |

## 2) قرار الرسم (Rendering) — ولماذا خيط EGL أصلي؟

قُيّمت 3 خيارات:

| الخيار | التقييم |
|---|---|
| رسم Java (Canvas) داخل `SurfaceView` مع منطق C++ | ❌ يعني نقل بيانات الكيانات لـ Java كل إطار (يناقض Single Source) + سقف أداء Canvas |
| `GLSurfaceView` (خيط GL تديره Java) | ⚠️ يعمل، لكن حلقة اللعبة تصبح بـ Java (`onDrawFrame` لكل إطار = عبور JNI/إطار + فصل التحديث عن الرسم) |
| **خيط C++ أصلي على ANativeWindow/EGL (المُختار)** | ✅ التحديث والرسم على نفس الخيط بالترتيب: `engine.update()` ثم `renderer.draw(engine)` — صفر عبور JNI لكل إطار، صفر نسخ حالة، دورة حياة السطح تُمرَّر من Java بثلاث دوال فقط، والـ Game Loop مملوك للمحرك فعلياً |

تفاصيل التنفيذ:
- `surfaceCreated` → `nativeSurfaceCreated(Surface)`: الخيط الأصلي يُنشأ ويبني سياق EGL (ES2، SwapInterval=1 VSync).
- كل إطار: خطوات محاكاة ثابتة 1/120s من Accumulator (بحد 6)، ثم استهلاك أحداث الصوت، ثم رسم دفعة واحدة (كل الـ Sprites والنصوص في Vertex Buffer واحد على الأطلس نفسه) ثم `eglSwapBuffers`.
- `surfaceChanged` → تحديث أبعاد السطح وتحويل الإحداثيات (Letterbox Fit يحسبه المحرك مرة واحدة ويستخدمه اللمس والرسم معاً بنفس القيم).
- `surfaceDestroyed` → إشارة إيقاف + `join()` للخيط قبل تحرير أي مورد (لا لمس للسطح بعد التدمير).
- `onPause` من Java يرسل أمر `Pause` صريحاً فقط إذا كانت الحالة Playing (لا افتراضات عن حالة المحرك).

## 3) عقد JNI (Java ↔ C++)

قاعدة صارمة: **Java لا يرسل إلا** (اللمس كما هو من Android، أوامر تحكم، دورة حياة السطح)
و**C++ لا يرسل إلا** (أحداث صوت/حالة خفيفة عبر `GameEventListener`، وقراءات لحظية `score/wave/state` عند الحاجة).

| Java (`NativeBridge`) | C++ (`native_bridge.cpp`) | الاتجاه/التوقيت |
|---|---|---|
| `nativeSetListener(Object)` | `..._nativeSetListener` | Java → C++ مرة واحدة عند البدء (يحفظ GlobalRef + MethodIDs، ويتحقق من وجودهما) |
| `nativeInit()` | `..._nativeInit` | إنشاء المحرك + بذر العشوائية من ساعة النظام |
| `nativeSurfaceCreated(Surface)` | `..._nativeSurfaceCreated` | بدء خيط الرسم وربط النافذة |
| `nativeSurfaceChanged(int,int)` | `..._nativeSurfaceChanged` | أبعاد جديدة للسطح/التحويل |
| `nativeSurfaceDestroyed()` | `..._nativeSurfaceDestroyed` | إيقاف الخيط وانتظاره (Join) |
| `nativeTouch(int,float,float)` | `..._nativeTouch` | حدث لمس واحد (Primary Pointer فقط) |
| `nativeCommand(int)` | `..._nativeCommand` | أمر واحد (قيم CMD_* موثقة في الجهتين، والقيم خارج النطاق تُرفض باحتراز) |
| `nativeGetScore/Wave/State()` | `..._nativeGet*` | قراءة Atomic لحظية — تُستخدم عند تغيّر الحالة فقط |

أحداث المحرك تصاعدياً (enum في `game_engine.h` ≡ ثوابت `GameEventListener`):
صوت لكل حدث لعب (Shoot/ChickHit/...) تُترجم في Java إلى WAV عبر SoundPool — تُستدعى من خيط الـ Native
وSoundPool آمن خيطياً — بينما تحديث الواجهة عند تغيّر الحالة يُمرَّر عبر `runOnUiThread`.

## 4) Single Source of Truth — كيف تُفرض عملياً؟

1. كل كيان (لاعب/دجاج/رصاص/بيض/صواريخ/قوى/جسيمات) يعيش في `GameEngine` فقط بنسخة واحدة.
2. اللمس والأوامر تدخل المحرك عبر قوائم آمنة الخيوط (`deque` + Mutex) وتُستهلك **داخل** `update()` على خيط المحرك — لا كتابة عابرة من Java على أي حقل لعب.
3. الرسم يقرأ المحرك على نفس الخيط (لا Snapshot ولا نسخ ولا أقفال على مسار الرسم).
4. القيم المقروءة عبر JNI هي Atomics (`score/wave/state`) وتُقرأ عند الحاجة فقط — لا تخزين موازٍ في Java. أفضل نتيجة تاريخية تُحفظ في Java (Persistence) بعد قراءتها لحظياً عند Game Over، وهي ليست حالة كيانات.
5. اختبار المضيف (`native-tests/host_test.cpp`) يشغّل المحرك نفسه بدون Android ويثبت أن المنطق مكتمل أصلاً قبل أي رسم.

## 5) حدود معروفة ومسارات تطوير

- نصوص HUD داخل المحرك بخط Bitmap إنجليزي (A-Z/0-9) مولّد في الأطلس؛ واجهات القوائم عربية كاملة في Java. إضافة خط عربي Native تحتاج مصفوفة Glyph عربية — خارج نطاق هذه المهمة.
- اللمس أحادي المؤشر (Primary) عمداً؛ النقرة المزدوجة والزر على الشاشة يطلقان الصواريخ.
- عند `surfaceChanged` يُعاد ضبط الـ Viewport والتحويل فقط (لا إعادة إنشاء سياق EGL) — غيّر حجم النافذة أثناء التشغيل على Android العادي يبقى ضمن نفس السطح.
- الأطلس بفلترة LINEAR بدون Mipmaps (مناسب لـ Sprites ثنائية الأبعاد بأحجام ثابتة نسبياً).

## 6) بنية المهمات (تحديث)

- التقدم محكوم بالمهمات: 10 مهمات × 5 موجات (الأخيرة زعيم) داخل
  المحرك، مع حالة `MissionComplete` وحدث `MissionComplete` جديدان،
  ودوال JNI للاختيار والقراءة (`nativeSetMission` وما حولها).
- الصعوبة برقم موجة عالمي `scalingWave()` عبر المهمات والمجرات؛
  إكمال المهمة العاشرة يرفع رقم المجرة تلقائياً داخل المحرك.
- Java مسؤول عن خريطة الاختيار (أقفال/نجوم) وحفظ التقدم عبر
  `SettingsManager` فقط — المحرك يظل مالك حالة اللعب الجارية.
  التفاصيل الكاملة في [MISSIONS_AR.md](MISSIONS_AR.md).
