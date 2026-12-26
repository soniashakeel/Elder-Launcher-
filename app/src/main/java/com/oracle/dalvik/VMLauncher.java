package com.oracle.dalvik;

import androidx.annotation.Keep;

/**
 * Direct JNI entry point into Cubiq's compiled `libpojavexec.so` JVM launcher
 * (`app/src/main/jni/jre_launcher.c`: `Java_com_oracle_dalvik_VMLauncher_launchJVM`).
 *
 * Calls `dlopen("libjli.so")` / fallback paths under `$JAVA_HOME`, locates
 * `JLI_Launch`, installs the abort waiter, and starts the real OpenJDK JVM in-process.
 */
@Keep
public final class VMLauncher {
    private VMLauncher() {}

    @Keep
    public static native int launchJVM(String[] args);

    @Keep
    public static native String getLastError();
}
