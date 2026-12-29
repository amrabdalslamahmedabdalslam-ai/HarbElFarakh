package com.harbelfarakh.game;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.harbelfarakh.game.audio.SoundManager;
import com.harbelfarakh.game.settings.SettingsManager;

/**
 * طبقة تطبيق Android (Java) — المسؤولية الكاملة عن:
 * <ul>
 *   <li>دورة حياة الـ Activity وحالات التطبيق.</li>
 *   <li>الواجهات والقوائم والأزرار (Menu / Pause / Game Over).</li>
 *   <li>الصوت عبر {@link SoundManager} وترجمة أحداث المحرك إليه.</li>
 *   <li>الحفظ والتحميل عبر {@link SettingsManager} (أفضل نتيجة + الصوت).</li>
 *   <li>تمرير الأوامر للمحرك. لا يحتفظ هذا الكلاس بأي حالة كيانات:
 *       المحرك في C++ هو المالك الوحيد لبيانات اللعب والرسم.</li>
 * </ul>
 */
public class MainActivity extends Activity implements GameEventListener {

    private SoundManager soundManager;
    private SettingsManager settingsManager;

    // أسماء عربية للمهمات في خريطة الاختيار — بنفس ترتيب أسماء المحرك
    // الإنجليزية في game_engine.cpp (missionName). عرض فقط، لا حالة لعب.
    private static final String[] MISSION_NAMES_AR = {
            "أول رحلة", "هجوم التشكيلة", "سرب الغوص", "فوضى المدار",
            "وابل البيض", "غضب الأم", "سرب الليل", "المناقير الحديدية",
            "عاصفة النجوم", "حارس المجرة"
    };

    private View menuPanel;
    private View pausePanel;
    private View gameOverPanel;
    private View playHint;
    private Button pauseButton;
    private Button soundButton;
    private Button missileButton;
    private Button startButton;
    private View missionCompletePanel;
    private LinearLayout missionRows;
    private Button nextMissionButton;
    private TextView missionCompleteNameLabel;
    private TextView missionCompleteStarsLabel;
    private TextView missionCompleteScoreLabel;
    private TextView bestScoreMenuLabel;
    private TextView finalScoreLabel;
    private TextView bestScoreGameOverLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // --- الصوت والإعدادات (مسؤولية Java الصريحة) ---
        settingsManager = new SettingsManager(this);
        soundManager = new SoundManager();
        soundManager.init(this);
        soundManager.setEnabled(settingsManager.isSoundEnabled());

        // --- تسجيل مستمع أحداث المحرك قبل إنشاء سطح العرض ---
        // حتى لا يُفقد أي حدث مبكر (مثل حالة القائمة الأولى).
        NativeBridge.setListener(this);
        NativeBridge.nativeInit();

        setContentView(R.layout.activity_main);
        bindViews();
        wireButtons();
        updateSoundButtonLabel();

        // الواجهة الابتدائية: قائمة البداية (المحرك يبدأ في حالة Menu)
        applyUiState(STATE_MENU);
        updateBestLabels();
    }

    private void bindViews() {
        menuPanel = findViewById(R.id.menuPanel);
        pausePanel = findViewById(R.id.pausePanel);
        gameOverPanel = findViewById(R.id.gameOverPanel);
        playHint = findViewById(R.id.playHint);
        pauseButton = findViewById(R.id.pauseButton);
        soundButton = findViewById(R.id.soundButton);
        missileButton = findViewById(R.id.missileButton);
        startButton = findViewById(R.id.startButton);
        missionCompletePanel = findViewById(R.id.missionCompletePanel);
        missionRows = findViewById(R.id.missionRows);
        nextMissionButton = findViewById(R.id.nextMissionButton);
        missionCompleteNameLabel = findViewById(R.id.missionCompleteNameLabel);
        missionCompleteStarsLabel = findViewById(R.id.missionCompleteStarsLabel);
        missionCompleteScoreLabel = findViewById(R.id.missionCompleteScoreLabel);
        bestScoreMenuLabel = findViewById(R.id.bestScoreMenuLabel);
        finalScoreLabel = findViewById(R.id.finalScoreLabel);
        bestScoreGameOverLabel = findViewById(R.id.bestScoreGameOverLabel);
    }

    private void wireButtons() {
        startButton.setOnClickListener(v -> {
            int total = totalMissions();
            int idx = settingsManager.getUnlockedMissionCount(total) - 1;
            startMissionFrom(idx);
        });

        findViewById(R.id.restartButton).setOnClickListener(v -> {
            soundManager.playClick();
            settingsManager.incrementGamesPlayed();
            NativeBridge.nativeCommand(NativeBridge.CMD_RESTART);
        });

        findViewById(R.id.resumeButton).setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_RESUME);
        });

        findViewById(R.id.pauseMenuButton).setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_TO_MENU);
        });

        pauseButton.setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_TOGGLE_PAUSE);
        });

        missileButton.setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_LAUNCH_MISSILE);
        });

        nextMissionButton.setOnClickListener(v -> {
            soundManager.playClick();
            settingsManager.incrementGamesPlayed();
            // المحرك جهّز المهمة التالية تلقائياً عند لحظة الإكمال
            NativeBridge.nativeCommand(NativeBridge.CMD_START);
        });

        findViewById(R.id.replayMissionButton).setOnClickListener(v -> {
            soundManager.playClick();
            settingsManager.incrementGamesPlayed();
            NativeBridge.nativeCommand(NativeBridge.CMD_RESTART);
        });

        findViewById(R.id.completeMenuButton).setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_TO_MENU);
        });

        findViewById(R.id.gameOverMenuButton).setOnClickListener(v -> {
            soundManager.playClick();
            NativeBridge.nativeCommand(NativeBridge.CMD_TO_MENU);
        });

        soundButton.setOnClickListener(v -> {
            boolean nowEnabled = !settingsManager.isSoundEnabled();
            settingsManager.setSoundEnabled(nowEnabled);
            soundManager.setEnabled(nowEnabled);
            updateSoundButtonLabel();
            if (nowEnabled) {
                soundManager.playClick();
            }
        });
    }

    private void updateSoundButtonLabel() {
        soundButton.setText(settingsManager.isSoundEnabled() ? "🔊" : "🔇");
    }

    private void updateBestLabels() {
        int best = settingsManager.getBestScore();
        bestScoreMenuLabel.setText(best > 0
                ? "🏆 أفضل نتيجة: " + best
                : "🏆 العب وحقّق أول رقم قياسي لك!");
        int total = totalMissions();
        int nextIdx = settingsManager.getUnlockedMissionCount(total) - 1;
        startButton.setText("▶ المهمة " + (nextIdx + 1) + ": " + missionNameAr(nextIdx));
        buildMissionGrid();
    }

    /** العدد الكلي للمهمات من المحرك (مع احتياط محلي قبل تهيئة الجسر). */
    private int totalMissions() {
        int total = NativeBridge.nativeGetMissionCount();
        return total > 0 ? total : MISSION_NAMES_AR.length;
    }

    private String missionNameAr(int index) {
        return (index >= 0 && index < MISSION_NAMES_AR.length)
                ? MISSION_NAMES_AR[index] : ("مهمة " + (index + 1));
    }

    private static String starsText(int stars) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) sb.append(i < stars ? '★' : '☆');
        return sb.toString();
    }

    /** بدء مهمة مختارة: نُعلم المحرك بالاختيار ثم نرسل أمر البدء. */
    private void startMissionFrom(int index) {
        soundManager.playClick();
        settingsManager.incrementGamesPlayed();
        NativeBridge.nativeSetMission(index);
        NativeBridge.nativeCommand(NativeBridge.CMD_START);
    }

    /** بناء خريطة المهمات في القائمة (تُعاد عند كل ظهور لتعكس الأقفال والنجوم). */
    private void buildMissionGrid() {
        int total = totalMissions();
        int unlocked = settingsManager.getUnlockedMissionCount(total);
        missionRows.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < total; i++) {
            if (i % 5 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                missionRows.addView(row);
            }
            final int idx = i;
            boolean isUnlocked = i < unlocked;
            boolean isNext = isUnlocked && i == unlocked - 1;
            Button b = new Button(this);
            String line1 = (i + 1) + ". " + missionNameAr(i);
            String line2 = isUnlocked
                    ? starsText(settingsManager.getMissionStars(i)) : "🔒 مقفلة";
            android.text.SpannableString label =
                    new android.text.SpannableString(line1 + "\n" + line2);
            if (isUnlocked) {
                label.setSpan(new android.text.style.ForegroundColorSpan(0xFFFFD93D),
                        line1.length() + 1, label.length(),
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            b.setText(label);
            b.setTextSize(13);
            b.setEnabled(isUnlocked);
            if (!isUnlocked) b.setAlpha(0.5f);
            b.setBackgroundResource(isNext
                    ? R.drawable.btn_primary : R.drawable.btn_secondary);
            b.setTextColor(isNext ? 0xFF3D2400 : 0xFFFFFFFF);
            if (!isUnlocked) b.setTextColor(0xFFB9AFD9);
            b.setPadding(8, 12, 8, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(3, 3, 3, 3);
            b.setLayoutParams(lp);
            if (isUnlocked) {
                b.setOnClickListener(v -> startMissionFrom(idx));
            }
            row.addView(b);
        }
    }

    // ================= أحداث قادمة من محرك C++ (خيط الـ Native) =================

    @Override
    public void onSoundEvent(int eventId) {
        // SoundPool آمن من أي خيط — يُشغّل هنا مباشرة دون لمس الواجهة.
        soundManager.play(eventId);
    }

    @Override
    public void onGameStateChanged(int state) {
        runOnUiThread(() -> applyUiState(state));
    }

    /**
     * مزامنة الواجهة مع حالة المحرك. هذه هي النقطة الوحيدة التي
     * "تقرأ" حالة المحرك من Java، وقراءتها لحظية (عند تغيّر الحالة فقط)
     * وليست نسخة مخزنة — المحرك يظل المالك الوحيد للحقيقة.
     */
    private void applyUiState(int state) {
        menuPanel.setVisibility(state == STATE_MENU ? View.VISIBLE : View.GONE);
        pausePanel.setVisibility(state == STATE_PAUSED ? View.VISIBLE : View.GONE);
        gameOverPanel.setVisibility(state == STATE_GAME_OVER ? View.VISIBLE : View.GONE);
        missionCompletePanel.setVisibility(state == STATE_MISSION_COMPLETE ? View.VISIBLE : View.GONE);

        int playControlsVisibility = state == STATE_PLAYING ? View.VISIBLE : View.INVISIBLE;
        pauseButton.setVisibility(playControlsVisibility);
        missileButton.setVisibility(playControlsVisibility);
        playHint.setVisibility(playControlsVisibility);

        if (state == STATE_MENU) {
            updateBestLabels();
        } else if (state == STATE_MISSION_COMPLETE) {
            int total = totalMissions();
            int m = NativeBridge.nativeGetMission();
            int galaxy = NativeBridge.nativeGetGalaxy();
            int livesLeft = NativeBridge.nativeGetLives();
            // النجوم: 3 بلا فقدان أرواح، 2 بروح مفقودة، 1 فيما عدا ذلك
            int stars = livesLeft >= 3 ? 3 : (livesLeft == 2 ? 2 : 1);
            settingsManager.saveMissionStars(m, stars, total);
            settingsManager.unlockNextAfter(m, total);
            int score = NativeBridge.nativeGetScore();
            String title = "المهمة " + (m + 1) + ": " + missionNameAr(m);
            if (m >= total - 1) {
                title += "\n🌀 أكملت المجرة " + galaxy + " كلها!";
            }
            missionCompleteNameLabel.setText(title);
            missionCompleteStarsLabel.setText(starsText(stars));
            missionCompleteScoreLabel.setText("⭐ نقاطك: " + score);
            nextMissionButton.setText(m >= total - 1
                    ? "▶ مجرة " + (galaxy + 1) + " (أصعب!)"
                    : "▶ المهمة التالية: " + missionNameAr(m + 1));
        } else if (state == STATE_GAME_OVER) {
            int score = NativeBridge.nativeGetScore();
            int best = settingsManager.saveBestScoreIfHigher(score);
            finalScoreLabel.setText("⭐ نقاطك: " + score);
            bestScoreGameOverLabel.setText(score >= best && score > 0
                    ? "🎉 رقم قياسي جديد!"
                    : "🏆 الأفضل: " + best);
        }
    }

    // ================= دورة الحياة =================

    @Override
    protected void onResume() {
        super.onResume();
        enterImmersiveMode();
    }

    @Override
    protected void onPause() {
        // عند مغادرة الشاشة نوقف اللعب بأمر صريح للمحرك (لا نفترض حالته)
        if (NativeBridge.nativeGetState() == STATE_PLAYING) {
            NativeBridge.nativeCommand(NativeBridge.CMD_PAUSE);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        NativeBridge.setListener(null);
        soundManager.release();
        super.onDestroy();
    }

    private void enterImmersiveMode() {
        View decor = getWindow().getDecorView();
        decor.setKeepScreenOn(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }
}
