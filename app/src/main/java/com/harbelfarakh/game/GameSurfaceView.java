package com.harbelfarakh.game;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * سطح العرض (SurfaceView فقط — بدون أي رسم من Java).
 *
 * <p>دور هذا الكلاس محدود عمداً بثلاثة أشياء:</p>
 * <ol>
 *   <li>تسليم كائن {@link Surface} للمحرك الأصلي عند إنشائه/تدميره
 *       (دورة الحياة الكاملة للرسم تحدث في C++).</li>
 *   <li>تمرير أحداث اللمس كما هي إلى المحرك عبر JNI (أحدثاث فقط،
 *       بلا نقل أي بيانات كيانات).</li>
 *   <li>اكتشاف النقرة المزدوجة محلياً وإرسال أمر إطلاق صاروخ.</li>
 * </ol>
 *
 * <p>الرسم نفسه (OpenGL ES) والتحديث (Game Loop) يعيشان بالكامل
 * في خيط C++ — وهذا هو جوهر قرار المعمارية الموثّق في docs/ARCHITECTURE_AR.md.</p>
 */
public class GameSurfaceView extends SurfaceView implements SurfaceHolder.Callback {

    private static final long DOUBLE_TAP_WINDOW_MS = 300;
    private static final float DOUBLE_TAP_MAX_MOVE_PX = 60f;
    private static final long TAP_MAX_DURATION_MS = 220;

    private long lastTapUpTime = 0;
    private float lastTapX = 0;
    private float lastTapY = 0;
    private long touchDownTime = 0;
    private float touchDownX = 0;
    private float touchDownY = 0;

    public GameSurfaceView(Context context) {
        super(context);
        init(context);
    }

    public GameSurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GameSurfaceView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        getHolder().addCallback(this);
        setFocusable(true);
        setKeepScreenOn(true);
    }

    // ================= دورة حياة السطح: Java يمرر والـ Native ينفذ =================

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        Surface surface = holder.getSurface();
        if (surface != null && surface.isValid()) {
            NativeBridge.nativeSurfaceCreated(surface);
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        NativeBridge.nativeSurfaceChanged(width, height);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        // الـ Native يوقف خيطه وينتظره قبل أن يعود هذا الاستدعاء،
        // فلا لمس لأي مورد بعد تحرير السطح.
        NativeBridge.nativeSurfaceDestroyed();
    }

    // ================= اللمس: تمرير الحدث فقط =================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();

        NativeBridge.nativeTouch(action, x, y);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDownTime = event.getEventTime();
                touchDownX = x;
                touchDownY = y;
                break;

            case MotionEvent.ACTION_UP:
                long now = event.getEventTime();
                long duration = now - touchDownTime;
                float moved = (float) Math.hypot(x - touchDownX, y - touchDownY);

                boolean isTap = duration <= TAP_MAX_DURATION_MS
                        && moved <= DOUBLE_TAP_MAX_MOVE_PX;

                if (isTap) {
                    boolean isDoubleTap = now - lastTapUpTime <= DOUBLE_TAP_WINDOW_MS
                            && Math.hypot(x - lastTapX, y - lastTapY) <= DOUBLE_TAP_MAX_MOVE_PX;
                    if (isDoubleTap) {
                        NativeBridge.nativeCommand(NativeBridge.CMD_LAUNCH_MISSILE);
                        lastTapUpTime = 0; // منع إطلاق متتالٍ من نفس السلسلة
                    } else {
                        lastTapUpTime = now;
                        lastTapX = x;
                        lastTapY = y;
                    }
                }
                break;
            default:
                break;
        }
        return true;
    }
}
