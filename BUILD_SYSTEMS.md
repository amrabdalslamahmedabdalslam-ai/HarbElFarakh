# محركات وأدوات البناء (Build Systems) - حرب الفراخ

يتم بناء التطبيق بدون Gradle باستخدام أدوات سطر الأوامر المباشرة على GitHub Actions:

## 1. CMake + Ninja + Android NDK (Clang)
- ملف الإعداد: cpp/CMakeLists.txt
- الوظيفة: ترجمة كود C++ إلى مكتبة أصلية (libnative-lib.so) لمعمارية arm64-v8a.

## 2. Android SDK CLI Build Tools
- ملف الإعداد: .github/workflows/build.yml
- الأدوات المستخدمة:
  - aapt2: تجميع الموارد (res/) وملف AndroidManifest.xml والأصول (assets/).
  - javac: ترجمة ملفات Java إلى Bytecode.
  - d8: تحويل ملفات .class إلى classes.dex.
  - zipalign & apksigner: محاذاة وتوقيع حزمة الـ APK النهائية.
