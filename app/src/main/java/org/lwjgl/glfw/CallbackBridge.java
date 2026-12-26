package org.lwjgl.glfw;

import android.util.Log;
import androidx.annotation.Keep;
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker;
import dalvik.annotation.optimization.CriticalNative;

@Keep
public final class CallbackBridge {
    private static final String TAG = "CallbackBridge";

    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;

    @Keep public static volatile boolean isGrabbing = false;
    @Keep public static volatile boolean directInputEnabled = false;
    @Keep public static volatile boolean graphicOutputStarted = false;
    @Keep public static volatile int lastCursorShape = 0;

    private CallbackBridge() {}

    @Keep
    public static String accessAndroidClipboard(int type, String copy) {
        if (type == CLIPBOARD_COPY && copy != null) {
            ZLNativeInvoker.putClipboardData(copy, "text/plain");
        } else if (type == CLIPBOARD_PASTE) {
            ZLNativeInvoker.querySystemClipboard();
        } else if (type == CLIPBOARD_OPEN && copy != null) {
            ZLNativeInvoker.openLink(copy);
        }
        return null;
    }

    @Keep
    public static void onGrabStateChanged(boolean grabbing) {
        isGrabbing = grabbing;
    }

    @Keep
    public static void onCursorShapeChanged(int shape) {
        lastCursorShape = shape;
    }

    @Keep
    public static void onGraphicOutput() {
        graphicOutputStarted = true;
    }

    @Keep
    public static void onDirectInputEnable() {
        directInputEnabled = true;
    }

    @Keep
    public static boolean notifyLauncher(int code, int[] values) {
        Log.d(TAG, "notifyLauncher code=" + code);
        return true;
    }

    @Keep @CriticalNative public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);
    @Keep @CriticalNative public static native boolean nativeSendChar(char codepoint);
    @Keep @CriticalNative public static native boolean nativeSendCharMods(char codepoint, int mods);
    @Keep @CriticalNative public static native void nativeSendKey(int key, int scancode, int action, int mods);
    @Keep @CriticalNative public static native void nativeSendCursorPos(float x, float y);
    @Keep @CriticalNative public static native void nativeSendMouseButton(int button, int action, int mods);
    @Keep @CriticalNative public static native void nativeResetInputState();
    @Keep @CriticalNative public static native void nativeSendScroll(double xoffset, double yoffset);
    @Keep @CriticalNative public static native void nativeSendScreenSize(int width, int height);

    @Keep public static native void nativeSetWindowAttrib(int attrib, int value);
}
