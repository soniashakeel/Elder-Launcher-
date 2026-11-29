package com.elder.launcher.beta

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

sealed interface EngineResult {
    data object Launched : EngineResult
    data class Error(val title: String, val message: String) : EngineResult
}

interface LauncherEngine {
    val displayName: String
    fun launch(context: Context): EngineResult
}

class CubiqEngine : LauncherEngine {
    override val displayName: String = "Java Edition"

    override fun launch(context: Context): EngineResult = EngineResult.Error(
        title = "Java engine unavailable",
        message = "The Cubiq Java engine is not bundled with this original BETA app. " +
            "No Minecraft Java files or engine code have been copied into this project."
    )
}

object LeviLauncherUnlocked : LauncherEngine {
    const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
    override val displayName: String = "Bedrock Edition"

    override fun launch(context: Context): EngineResult {
        val launchIntent = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE)
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE)
            }
        } catch (error: SecurityException) {
            return EngineResult.Error(
                "Unable to check Minecraft",
                error.localizedMessage ?: "Android denied access to the Minecraft app."
            )
        }

        if (launchIntent == null) {
            return EngineResult.Error(
                "Minecraft Bedrock not found",
                "Install Minecraft from an official source, then try launching it again."
            )
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            EngineResult.Launched
        } catch (error: ActivityNotFoundException) {
            EngineResult.Error(
                "Unable to launch Minecraft",
                error.localizedMessage ?: "Android could not open Minecraft Bedrock."
            )
        } catch (error: SecurityException) {
            EngineResult.Error(
                "Unable to launch Minecraft",
                error.localizedMessage ?: "Android denied the request to open Minecraft."
            )
        }
    }
}
