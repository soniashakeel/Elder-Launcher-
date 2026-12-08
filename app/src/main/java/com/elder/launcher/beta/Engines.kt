package com.elder.launcher.beta

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

sealed interface EngineResult {
    data object Launched : EngineResult
    data class Error(val title: String, val message: String) : EngineResult
}

interface LauncherEngine {
    val displayName: String
    fun launch(context: Context): EngineResult
}

class CubiqEngine : LauncherEngine {
    companion object {
        const val PACKAGE_NAME = "com.cubiq.app"
    }

    override val displayName: String = "Java Edition"

    override fun launch(context: Context): EngineResult =
        launchInstalledApp(
            context,
            PACKAGE_NAME,
            "Cubiq Launcher",
            "https://github.com/VivxKumar07/Cubiq-Launcher/releases"
        )
}

private fun launchInstalledApp(
    context: Context,
    packageName: String,
    displayName: String,
    installUrl: String
): EngineResult {
    val launchIntent = try {
        context.packageManager.getLaunchIntentForPackage(packageName)
    } catch (error: SecurityException) {
        return EngineResult.Error(
            "Unable to open $displayName",
            error.localizedMessage ?: "Android denied access to the installed app."
        )
    }

    if (launchIntent == null) {
        return EngineResult.Error(
            "$displayName not found",
            "Install $displayName from its official source, then try again:\n$installUrl"
        )
    }

    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(launchIntent)
        EngineResult.Launched
    } catch (error: ActivityNotFoundException) {
        EngineResult.Error(
            "Unable to open $displayName",
            error.localizedMessage ?: "Android could not open the installed app."
        )
    } catch (error: SecurityException) {
        EngineResult.Error(
            "Unable to open $displayName",
            error.localizedMessage ?: "Android denied the request to open the app."
        )
    }
}
