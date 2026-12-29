package com.harbelfarakh.game;

import android.view.Surface;

/**
 * طبقة JNI — الجسر الوحيد بين Java و C++.
 *
 * <p>قواعد التصميم الملزمة:</p>
 * <ul>
 *   <li>التحديث والرسم يحدثان داخل C++ بالكامل على خيطه الخاص:
 *       لا يوجد أي استدعاء JNI لكل إطار.</li>
 *   <li>البيانات المتدفقة من Java إلى C++ هي اللمس فقط (في أحداثه)،
 *       ومن C++ إلى Java هي أحداث خفيفة (صوت/حالة) عبر {@link GameEventListener}،
 *       وقيم مقروءة عند الحاجة عبر getters (النقاط/الحالة/الموجة).</li>
 *   <li>لا يحتفظ Java بأي نسخة من حالة الكيانات — C++ هو المالك الوحيد
 *       (Single Source of Truth) وحالة العرض تُرسم من المحرك نفسه.</li>
 * </ul>
 *
 * <p>كل Native Method هنا له تطبيق مطابق في {@code native_bridge.cpp}
 * بنفس الاسم والتوقيع. قيم {@code CMD_*} تطابق enum class Command في C++.</p>
 */
public final class NativeBridge {

    // ===== أوامر التحكم (تطابق enum class Command في C++) =====
    public static final int CMD_START = 0;
    public static final int CMD_RESTART = 1;
    public static final int CMD_PAUSE = 2;
    public static final int CMD_RESUME = 3;
    public static final int CMD_TOGGLE_PAUSE = 4;
    public static final int CMD_LAUNCH_MISSILE = 5;
    public static final int CMD_TO_MENU = 6;

    static {
        System.loadLibrary("harb_engine"); // libharb_engine.so من CMake
    }

    private NativeBridge() {
        // كلاس واجهة فقط — لا يُنشأ منه أي instance
    }

    /**
     * تسجيل المستمع الذي سيتلقى أحداث المحرك (صوت/حالة).
     * تمرير null يعني إلغاء التسجيل وتحرير المرجع العالمي في C++.
     * يجب استدعاؤه قبل إنشاء سطح العرض.
     */
    public static void setListener(GameEventListener listener) {
        nativeSetListener(listener);
    }

    /** تهيئة المحرك (يُستدعى مرة واحدة قبل بدء خيط الرسم). */
    public static native void nativeInit();

    /** بدء خيط الرسم الأصلي وربطه بسطح العرض (من SurfaceHolder.Callback). */
    public static native void nativeSurfaceCreated(Surface surface);

    /** إبلاغ المحرك/الرسام بأبعاد السطح الجديدة. */
    public static native void nativeSurfaceChanged(int width, int height);

    /**
     * إيقاف خيط الرسم بأمان: تُرفع إشارة الإيقاف ويُنتظر انتهاء الخيط
     * قبل تحرير السطح. تُستدعى من SurfaceHolder.Callback.
     */
    public static native void nativeSurfaceDestroyed();

    /** تمرير حدث لمس واحد (إحداثيات البكسل كما هي من Android). */
    public static native void nativeTouch(int action, float x, float y);

    /** إرسال أمر تحكم واحد (قيم CMD_* أعلاه). آمن من أي خيط. */
    public static native void nativeCommand(int command);

    /** النقاط الحالية من المحرك — تُقرأ عند الحاجة فقط (مثلاً شاشة النهاية). */
    public static native int nativeGetScore();

    /** الموجة الحالية من المحرك. */
    public static native int nativeGetWave();

    /** حالة اللعبة الحالية (قيم STATE_* في GameEventListener). */
    public static native int nativeGetState();

    /** اختيار مهمة للبدء التالي (0..nativeGetMissionCount()-1). آمن من أي خيط. */
    public static native void nativeSetMission(int missionIndex);

    /** العدد الكلي للمهمات في المجرة (من المحرك — مصدر الحقيقة الوحيد). */
    public static native int nativeGetMissionCount();

    /** المهمة الجارية حالياً (0-based) من المحرك. */
    public static native int nativeGetMission();

    /** رقم المجرة الحالية (تزيد بعد إكمال آخر مهمة). */
    public static native int nativeGetGalaxy();

    /** أرواح اللاعب الحالية من المحرك (تُستخدم لحساب نجوم المهمة عند إكمالها). */
    public static native int nativeGetLives();

    // --- دالة داخلية خاصة بالجسر ---
    private static native void nativeSetListener(Object listener);
}
