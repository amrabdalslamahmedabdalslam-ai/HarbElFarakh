package com.mygame.space;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

public class MainActivity extends Activity {
    private SaveData saveData;
    private SoundManager soundManager;
    private GameView gameView;
    private NativeGameSurface nativeSurface;
    private boolean useGL=false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        saveData = new SaveData(this);
        soundManager = new SoundManager(this, saveData);
        gameView = new GameView(this, saveData, soundManager);
        FrameLayout r=new FrameLayout(this);r.addView(gameView);nativeSurface=new NativeGameSurface(this);nativeSurface.setVisibility(View.GONE);r.addView(nativeSurface);Button b=new Button(this);b.setText("C++ GL");b.setTextColor(Color.WHITE);r.addView(b,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START));b.setOnClickListener(v->toggleGL(b));setContentView(r);
    }

    @SuppressWarnings("deprecation")
    private void toggleGL(Button b){useGL=!useGL;if(useGL){gameView.pauseLoop();gameView.setVisibility(View.GONE);nativeSurface.setVisibility(View.VISIBLE);nativeSurface.onResume();b.setText("Java UI");}else{nativeSurface.onPause();nativeSurface.setVisibility(View.GONE);gameView.setVisibility(View.VISIBLE);gameView.resumeLoop();b.setText("C++ GL");}}
    private void hideSystemUI() {
        if (Build.VERSION.SDK_INT >= 19) {
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUI();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gameView != null) gameView.pauseLoop();
        if (soundManager != null) soundManager.onPause();
        if (saveData != null) saveData.save();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        if (soundManager != null) soundManager.onResume();
        if (gameView != null) gameView.resumeLoop();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (gameView != null && gameView.handleBack()) return;
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (gameView != null) {
            gameView.pauseLoop();
            gameView.nativeDestroy();
        }
        if (soundManager != null) soundManager.release();
    }
}
