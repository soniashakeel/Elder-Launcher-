package com.movtery.zalithlauncher.bridge;

public final class NativeLibraryLoader {
    private NativeLibraryLoader() {}

    public static void loadDriverHelperLib() {
        System.loadLibrary("driver_helper");
    }

    public static void loadPojavLib() {
        loadDriverHelperLib();
        System.loadLibrary("pojavexec");
    }

    public static void loadExitHookLib() {
        loadPojavLib();
        System.loadLibrary("exithook");
    }

    public static void loadPojavAWTLib() {
        System.loadLibrary("pojavexec_awt");
    }

    public static boolean tryLoadAll() {
        try {
            loadPojavLib();
            loadExitHookLib();
            loadPojavAWTLib();
            return true;
        } catch (UnsatisfiedLinkError ignored) {
            return false;
        }
    }
}
