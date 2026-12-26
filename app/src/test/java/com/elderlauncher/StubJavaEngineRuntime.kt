package com.elderlauncher

import android.content.Context
import android.view.Surface
import com.elderlauncher.core.engine.CubiqEngineBridge
import com.elderlauncher.core.engine.CubiqEngineStatus
import com.elderlauncher.core.engine.JavaEngineRuntime
import com.elderlauncher.core.engine.JavaLaunchResult
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.core.engine.JavaPreflightReport
import java.io.File

/**
 * Test-only stub implementation of [JavaEngineRuntime].
 * Lives strictly under `src/test/` so production APKs only ship [com.elderlauncher.core.engine.CubiqEngineRuntime].
 */
class StubJavaEngineRuntime(
    private val stubStatus: CubiqEngineStatus = CubiqEngineStatus(
        pojavBridgeLoaded = false,
        loggerBridgeLoaded = false,
        vulkanLibLoaded = false,
        vulkanCapabilities = null,
        primaryAbi = "test-stub",
        logFilePath = ""
    )
) : JavaEngineRuntime {
    var lastPreparedDir: String? = null
        private set
    var surfaceAttached: Boolean = false
        private set
    var lastCursor: Pair<Float, Float>? = null
        private set
    var lastScreenSize: Pair<Int, Int>? = null
        private set
    var lastKeyEvent: Pair<Int, Boolean>? = null
        private set
    private var logListener: ((String) -> Unit)? = null

    override suspend fun probeEngine(context: Context): CubiqEngineStatus = stubStatus

    override suspend fun inspectPreflight(spec: JavaLaunchSpec, nativeLibraryDir: String): JavaPreflightReport {
        val versionDir = File(File(spec.gameDirPath, "versions"), spec.version)
        return JavaPreflightReport(
            nativeBridgeLoaded = stubStatus.pojavBridgeLoaded,
            runtimeDir = null,
            runtimeReleaseFile = null,
            libJvmFile = null,
            libJliFile = null,
            javaBinFile = null,
            versionDir = versionDir,
            versionJarFile = null,
            versionJsonFile = null,
            parsedMainClass = "net.minecraft.client.main.Main",
            parsedAssetIndex = "legacy",
            librariesDir = File(spec.gameDirPath, "libraries"),
            libraryJarCount = 0,
            assetsDir = File(spec.gameDirPath, "assets"),
            assetsReady = false,
            missingItems = listOf("OpenJDK JRE", "Version JAR/JSON")
        )
    }

    override fun prepareNativeProcess(
        context: Context,
        nativeLibraryDir: String,
        gameDirectoryPath: String
    ): Boolean {
        lastPreparedDir = gameDirectoryPath
        logListener?.invoke("[Stub] Prepared process directory: $gameDirectoryPath")
        return stubStatus.pojavBridgeLoaded
    }

    override suspend fun launchJavaVm(
        context: Context,
        spec: JavaLaunchSpec,
        nativeLibraryDir: String,
        onLog: (String) -> Unit
    ): JavaLaunchResult {
        val report = inspectPreflight(spec, nativeLibraryDir)
        onLog("[Stub] launchJavaVm invoked for ${spec.version}")
        return if (report.isReadyToLaunch) {
            JavaLaunchResult.Exited(0, "TestStub")
        } else {
            JavaLaunchResult.PreflightFailed(report)
        }
    }

    override fun attachBridgeSurface(surface: Surface): Boolean {
        surfaceAttached = true
        return stubStatus.pojavBridgeLoaded
    }

    override fun releaseBridgeSurface() {
        surfaceAttached = false
    }

    override fun sendScreenSize(width: Int, height: Int) {
        lastScreenSize = width to height
    }

    override fun sendCursorPos(x: Float, y: Float) {
        lastCursor = x to y
    }

    override fun sendMouseButton(button: Int, pressed: Boolean) = Unit

    override fun sendKey(glfwKeyCode: Int, pressed: Boolean) {
        lastKeyEvent = glfwKeyCode to pressed
    }

    override fun setLogListener(listener: ((String) -> Unit)?) {
        logListener = listener
    }

    override fun formatStatusLines(status: CubiqEngineStatus): String =
        CubiqEngineBridge.formatStatusLines(status)
}
