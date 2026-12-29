package com.geoamr.harbelfarakh;

public class NativeEngine {
    static {
        System.loadLibrary("gameengine");
    }

    public static native void initEngine(int width, int height);
    public static native void onTouchMove(float x, float y);
    public static native void updateFrame(float deltaTime);
    public static native float getPlayerX();
}
