package com.movtery.zalithlauncher.utils.device

import android.util.Log
import androidx.annotation.Keep
import java.io.File

private const val TAG = "CubiqVulkan"

@Keep
data class VulkanCapabilities(
    val apiVersionMajor: Int,
    val apiVersionMinor: Int,
    val apiVersionPatch: Int,
    val extensions: List<String>,
    val features: Map<String, Boolean>
) {
    val versionString: String
        get() = "$apiVersionMajor.$apiVersionMinor.$apiVersionPatch"

    val isVersionSupported: Boolean
        get() = apiVersionMajor > 1 || (apiVersionMajor == 1 && apiVersionMinor >= 2)
}

@Keep
fun interface VulkanLogCallback {
    fun log(level: String, message: String)
}

@Keep
object VulkanChecker {
    private var loaded: Boolean = false

    init {
        loaded = try {
            System.loadLibrary("driver_helper")
            System.loadLibrary("vulkan_check")
            nativeSetLogCallback { level, msg ->
                when (level) {
                    "WARN" -> Log.w(TAG, msg)
                    "ERROR" -> Log.e(TAG, msg)
                    else -> Log.i(TAG, msg)
                }
            }
            true
        } catch (e: UnsatisfiedLinkError) {
            Log.w(TAG, "libvulkan_check unavailable: ${e.message}")
            false
        }
    }

    fun isLoaded(): Boolean = loaded

    fun checkCapabilities(
        driverPath: String? = null,
        nativeDir: String? = null,
        cacheDir: String? = null
    ): VulkanCapabilities? {
        if (!loaded) return null
        return try {
            nativeCheckVulkan(driverPath, nativeDir, cacheDir)
        } catch (e: Throwable) {
            Log.w(TAG, "Vulkan native check failed: ${e.message}")
            null
        } finally {
            if (nativeDir != null && cacheDir != null) {
                runCatching { File(cacheDir).deleteRecursively() }
            }
        }
    }

    @Keep
    @JvmStatic
    private external fun nativeSetLogCallback(callback: VulkanLogCallback)

    @Keep
    @JvmStatic
    private external fun nativeCheckVulkan(
        driverPath: String?,
        nativeDir: String?,
        cacheDir: String?
    ): VulkanCapabilities?
}
