package com.elderlauncher

import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.core.runtime.BackgroundDownloadManager
import com.elderlauncher.core.runtime.BackgroundDownloadState
import com.elderlauncher.core.runtime.BackgroundDownloadStatus
import com.elderlauncher.core.runtime.DownloadPhase
import com.elderlauncher.core.runtime.DownloadProgress
import com.elderlauncher.core.runtime.VersionDownloadRequest
import com.elderlauncher.data.model.JavaAdvancedConfig
import com.elderlauncher.data.model.LauncherCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnFourUpgradesTest {

    @After
    fun tearDown() {
        BackgroundDownloadManager.resetForTesting()
    }

    @Test
    fun javaAdvancedConfig_parityDefaultsAndCmdBuilder() {
        val cfg = JavaAdvancedConfig()
        assertFalse(cfg.micPermissionEnabled)
        assertEquals(100, cfg.resolutionScalePercent)
        assertTrue(cfg.keepScreenOn)
        assertTrue(cfg.fullscreenMode)
        assertTrue(cfg.verifyFilesOnLaunch)
        assertEquals("Auto", cfg.glDriverHint)
        assertFalse(cfg.isolateGameDirPerInstance)
        assertTrue(cfg.ignoreNotchCutout)
        assertEquals("sensorLandscape", cfg.screenOrientation)

        val spec = JavaLaunchSpec(
            profileName = "Test",
            version = "1.21.4",
            modLoader = "Fabric",
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/runtimes",
            selectedRuntimeName = "Auto-detect (Dynamic)",
            minRamMib = 512,
            maxRamMib = 2048,
            gcFlag = "-XX:+UseG1GC",
            customJvmArgs = "",
            resolution = "1280x720",
            offlineMode = true,
            playerName = "Tester",
            resolutionScalePercent = 50,
            customEnvVars = "MESA_DEBUG=silent\nHOME=/evil/override\n#comment=ignored",
            micPermissionEnabled = true,
            fullscreenMode = true,
            verboseLogging = true,
            glDriverHint = "Turnip/Zink",
            isolateGameDirPerInstance = true,
            ignoreNotchCutout = false,
            screenOrientation = "landscape"
        )
        val env = CubiqJvmCommandBuilder.buildEnvMap(spec, null, "", "/tmp/tmp")
        assertEquals("50", env["ELD_RES_SCALE"])
        assertEquals("1", env["ELD_MIC_ENABLED"])
        assertEquals("1", env["ELD_VERBOSE_LOG"])
        assertEquals("Turnip/Zink", env["ELD_GL_DRIVER_HINT"])
        assertEquals("zink", env["MESA_LOADER_DRIVER_OVERRIDE"])
        assertEquals("zink", env["GALLIUM_DRIVER"])
        assertEquals("1", env["ELD_ISOLATED_INSTANCE"])
        assertEquals("0", env["ELD_IGNORE_NOTCH"])
        assertEquals("landscape", env["ELD_ORIENTATION"])
        assertEquals("silent", env["MESA_DEBUG"])
        // Protected system path env vars cannot be overridden
        assertEquals("/tmp/mc", env["HOME"])

        val args = CubiqJvmCommandBuilder.buildJvmArgs(
            spec = spec,
            meta = CubiqJvmCommandBuilder.ParsedVersionMeta(),
            classpath = "/tmp/mc.jar",
            nativeLibraryDir = "",
            tempDirPath = "/tmp/tmp"
        )
        assertTrue(args.contains("-Delder.verbose=true"))
        assertTrue(args.contains("--fullscreen"))
        val widthIdx = args.indexOf("--width")
        assertEquals("640", args[widthIdx + 1])
        val heightIdx = args.indexOf("--height")
        assertEquals("360", args[heightIdx + 1])
    }

    @Test
    fun dressingRoom_catalogContainsShowcaseSkinsAndCapes() {
        val skinNames = LauncherCatalog.skinPresets.map { it.name }
        listOf("Steve", "Alex", "Elder Adventurer", "Noor", "Ari", "Sunny", "Efe").forEach { expected ->
            assertTrue("Missing skin preset: $expected", expected in skinNames)
        }

        val capeNames = LauncherCatalog.capePresets.map { it.name }
        listOf(
            "Elder Cape",
            "Migrator",
            "15th Anniv.",
            "Cherry",
            "Vanilla",
            "Minecon 2011",
            "Minecon 2012",
            "Minecon 2013",
            "Minecon 2015",
            "Minecon 2016",
            "None"
        ).forEach { expected ->
            assertTrue("Missing cape preset: $expected", expected in capeNames)
        }
        // Backwards-compatible IDs retained
        assertTrue(LauncherCatalog.skinPresets.any { it.id == "preset_emerald" })
        assertTrue(LauncherCatalog.capePresets.any { it.id == "cape_emerald" })
        assertTrue(LauncherCatalog.capePresets.any { it.id == "cape_crimson" })
        assertTrue(LauncherCatalog.capePresets.any { it.id == "cape_gold" })
        assertTrue(LauncherCatalog.capePresets.any { it.id == "cape_sapphire" })
        assertTrue(LauncherCatalog.capePresets.any { it.id == "cape_none" })
    }

    @Test
    fun backgroundDownloadManager_pausePreservesProgressAndDismissDoesNotCancel() {
        val req = VersionDownloadRequest(
            profileName = "Survival",
            version = "1.21.4",
            loader = "Vanilla",
            minRam = 512,
            maxRam = 2048,
            gcFlag = "-XX:+UseG1GC",
            jvmArgs = "",
            resolution = "1280x720",
            offline = true,
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/rt",
            runtimeName = "Auto-detect (Dynamic)",
            playerName = "Tester",
            rendererName = "GL4ES",
            skinPath = null,
            skinModel = "classic",
            capeId = "cape_emerald",
            capePath = null,
            accountId = "acct_1",
            accountType = "OFFLINE",
            accountUuid = "00000000-0000-0000-0000-000000000001",
            accessToken = "",
            avatarPresetId = "avatar_steve",
            jreMirrorBaseUrl = ""
        )
        BackgroundDownloadManager.setStateForTesting(
            BackgroundDownloadState(
                status = BackgroundDownloadStatus.RUNNING,
                isBannerVisible = true,
                request = req,
                javaMajorVersion = 21,
                progress = DownloadProgress(phase = DownloadPhase.LIBRARIES, fraction = 0.42f),
                lastValidFraction = 0.42f
            )
        )

        // Dismissing banner keeps running state & progress intact
        BackgroundDownloadManager.dismissBanner()
        assertEquals(BackgroundDownloadStatus.RUNNING, BackgroundDownloadManager.state.value.status)
        assertFalse(BackgroundDownloadManager.state.value.isBannerVisible)
        assertEquals(0.42f, BackgroundDownloadManager.state.value.displayFraction, 0.001f)

        // Revealing brings mini-bar right back
        BackgroundDownloadManager.revealBanner()
        assertTrue(BackgroundDownloadManager.state.value.isBannerVisible)

        // Pausing keeps exact progress fraction
        BackgroundDownloadManager.pauseDownload()
        assertEquals(BackgroundDownloadStatus.PAUSED, BackgroundDownloadManager.state.value.status)
        assertEquals(0.42f, BackgroundDownloadManager.state.value.displayFraction, 0.001f)

        // Cancelling resets state cleanly
        BackgroundDownloadManager.cancelDownload()
        assertEquals(BackgroundDownloadStatus.CANCELLED, BackgroundDownloadManager.state.value.status)
        assertFalse(BackgroundDownloadManager.state.value.isBannerVisible)
    }
}
