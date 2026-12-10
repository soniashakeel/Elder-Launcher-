package com.elder.launcher.beta

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.movtery.zalithlauncher.ui.activities.SplashActivity

sealed interface EngineResult {
    data object Launched : EngineResult
    data class Error(val title: String, val message: String) : EngineResult
}

interface LauncherEngine {
    val displayName: String
    fun launch(context: Context): EngineResult
}

class JavaEngine : LauncherEngine {
    override val displayName: String = "Java Edition"

    override fun launch(context: Context): EngineResult = try {
        val launchIntent = Intent(context, SplashActivity::class.java)
        if (context !is Activity) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(launchIntent)
        EngineResult.Launched
    } catch (error: ActivityNotFoundException) {
        EngineResult.Error(
            "Java Edition is unavailable",
            "The built-in Elder Launcher BETA Java engine is unavailable in this APK."
        )
    } catch (error: SecurityException) {
        EngineResult.Error(
            "Unable to open Java Edition",
            error.localizedMessage ?: "Android denied access to the built-in Java launcher."
        )
    }
}
