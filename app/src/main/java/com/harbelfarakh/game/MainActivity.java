package com.harbelfarakh.game;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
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

    private View menuPanel;
    private View pausePanel;
    private View gameOverPanel;
    private View playHint;
    private Button pauseButton;
    private Button soundButton;
    private Button missileButton;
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
        bestScoreMenuLabel = findViewById(R.id.bestScoreMenuLabel);
        finalScoreLabel = findViewById(R.id.finalScoreLabel);
        bestScoreGameOverLabel = findViewById(R.id.bestScoreGameOverLabel);
    }

    private void wireButtons() {
        findViewById(R.id.startButton).setOnClickListener(v -> {
            soundManager.playClick();
            settingsManager.incrementGamesPlayed();
            NativeBridge.nativeCommand(NativeBridge.CMD_START);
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

        int playControlsVisibility = state == STATE_PLAYING ? View.VISIBLE : View.INVISIBLE;
        pauseButton.setVisibility(playControlsVisibility);
        missileButton.setVisibility(playControlsVisibility);
        playHint.setVisibility(playControlsVisibility);

        if (state == STATE_MENU) {
            updateBestLabels();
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
