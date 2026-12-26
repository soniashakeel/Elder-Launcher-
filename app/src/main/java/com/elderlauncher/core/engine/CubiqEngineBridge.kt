package com.elderlauncher.core.engine

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.movtery.zalithlauncher.bridge.LoggerBridge
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.utils.device.VulkanCapabilities
import com.movtery.zalithlauncher.utils.device.VulkanChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CubiqEngineStatus(
    val pojavBridgeLoaded: Boolean = false,
    val loggerBridgeLoaded: Boolean = false,
    val vulkanLibLoaded: Boolean = false,
    val vulkanCapabilities: VulkanCapabilities? = null,
    val primaryAbi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
    val logFilePath: String = ""
)

/**
 * Clean bridge connecting the exact Elder Launcher screens to Cubiq's
 * NDK 25.2-compiled native engine libraries (`libpojavexec.so`, `libexithook.so`,
 * `libdriver_helper.so`, `libpojavexec_awt.so`, `libvulkan_check.so`).
 */
object CubiqEngineBridge {

    @Volatile
    private var loggerStarted = false

    private fun isVirtualEmulator(): Boolean {
        val hw = Build.HARDWARE.lowercase()
        val fp = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        return hw.contains("ranchu") ||
            hw.contains("goldfish") ||
            hw.contains("vbox") ||
            fp.contains("generic") ||
            model.contains("emulator") ||
            model.contains("sdk_gphone")
    }

    private fun canProbeSystemVulkan(context: Context): Boolean {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)) {
            return false
        }
        // Emulators without a DRM render node log E/platform: Failed to open rendernode
        if (isVirtualEmulator()) {
            val driDir = File("/dev/dri")
            val hasRenderNode = driDir.isDirectory &&
                driDir.list()?.any { it.startsWith("renderD") } == true
            if (!hasRenderNode) return false
        }
        return true
    }

    suspend fun probeEngine(context: Context): CubiqEngineStatus = withContext(Dispatchers.IO) {
        val logDir = File(context.filesDir, "logs").apply { mkdirs() }
        val logFile = File(logDir, "cubiq_engine.log")

        val loggerLoaded = runCatching { LoggerBridge.isLoaded() }.getOrDefault(false)
        if (loggerLoaded && !loggerStarted) {
            runCatching {
                LoggerBridge.start(logFile.absolutePath)
                LoggerBridge.appendTitle("Elder Launcher • Cubiq Native Engine")
                LoggerBridge.appendInfo("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
                loggerStarted = true
            }
        }

        val zlLoaded = runCatching { ZLBridge.isLoaded() }.getOrDefault(false)
        val vulkanLoaded = runCatching { VulkanChecker.isLoaded() }.getOrDefault(false)

        val vulkanCaps = if (vulkanLoaded && canProbeSystemVulkan(context)) {
            runCatching {
                // Pass null nativeDir/cacheDir when no custom Turnip driver is selected
                // so the system Vulkan loader is queried cleanly.
                VulkanChecker.checkCapabilities(
                    driverPath = null,
                    nativeDir = null,
                    cacheDir = null
                )
            }.getOrNull()
        } else {
            null
        }

        if (loggerLoaded) {
            LoggerBridge.appendInfo("ZLBridge=$zlLoaded, VulkanLib=$vulkanLoaded, Vulkan=${vulkanCaps?.versionString ?: "GLES fallback"}")
        }

        CubiqEngineStatus(
            pojavBridgeLoaded = zlLoaded,
            loggerBridgeLoaded = loggerLoaded,
            vulkanLibLoaded = vulkanLoaded,
            vulkanCapabilities = vulkanCaps,
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            logFilePath = logFile.absolutePath
        )
    }

    fun formatStatusLines(status: CubiqEngineStatus): String = buildString {
        appendLine("Cubiq Native Engine (NDK 25.2 • ${status.primaryAbi}):")
        appendLine("• PojavExec / ExitHook / AWT: ${if (status.pojavBridgeLoaded) "LOADED" else "Unavailable"}")
        appendLine("• Native Logger: ${if (status.loggerBridgeLoaded) "ACTIVE" else "Unavailable"}")
        val vk = status.vulkanCapabilities
        when {
            vk != null -> appendLine("• Vulkan GPU: ${vk.versionString} (${if (vk.isVersionSupported) "1.2+ OK" else "GLES fallback"})")
            status.vulkanLibLoaded -> appendLine("• Vulkan Probe: Loaded (OpenGL ES 3 fallback)")
            else -> appendLine("• Vulkan Probe: Unavailable")
        }
    }
}
