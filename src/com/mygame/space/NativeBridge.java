package com.mygame.space;

public class NativeBridge {
    static { System.loadLibrary("native-lib"); }
    public static native void onSurfaceCreated();
    public static native void onSurfaceChanged(int width, int height);
    public static native void onTouchMove(float normX);
    public static native int stepAndRender(float dt);
}
