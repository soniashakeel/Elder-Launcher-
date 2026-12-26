package com.movtery.zalithlauncher.bridge;

import androidx.annotation.Keep;

@Keep
public final class LoggerBridge {
    private static volatile boolean loaded = false;

    static {
        try {
            NativeLibraryLoader.loadPojavLib();
            loaded = true;
        } catch (UnsatisfiedLinkError ignored) {
            loaded = false;
        }
    }

    public static boolean isLoaded() {
        return loaded;
    }

    @Keep public static native void start(String filePath);
    @Keep public static native void append(String log);
    @Keep public static native void setListener(EventLogListener listener);

    @Keep
    public interface EventLogListener {
        @Keep
        void onEventLogged(String text);
    }

    public static void appendTitle(String title) {
        if (!loaded) return;
        append("==================== " + title + " ====================");
    }

    public static void appendInfo(String info) {
        if (!loaded) return;
        append("▷ " + info);
    }
}
