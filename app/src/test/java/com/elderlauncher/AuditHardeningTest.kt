package com.elderlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.core.runtime.CubiqGameLaunchActivity
import com.elderlauncher.core.runtime.CubiqLaunchConfig
import com.elderlauncher.core.runtime.LaunchLogSanitizer
import com.elderlauncher.core.runtime.VersionDownloadRequest
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherAccount
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuditHardeningTest {

    @Test
    fun sanitizerRedactsSensitiveTokensAndPreservesOfflineZero() {
        val rawLine = "--accessToken eyJ.secret.value --refreshToken rt_12345 Authorization: Bearer abc.def-ghi API_KEY=my-secret-key"
        val clean = LaunchLogSanitizer.redactSensitiveLine(rawLine)
        assertFalse(clean.contains("eyJ.secret.value"))
        assertFalse(clean.contains("rt_12345"))
        assertFalse(clean.contains("abc.def-ghi"))
        assertFalse(clean.contains("my-secret-key"))
        assertTrue(clean.contains(LaunchLogSanitizer.REDACTED_PLACEHOLDER))

        val offlineArgs = arrayOf("--username", "Steve", "--accessToken", "0")
        val redactedOffline = LaunchLogSanitizer.redactArgs(offlineArgs)
        assertEquals("0", redactedOffline[redactedOffline.indexOf("--accessToken") + 1])

        val onlineJson = """{"accessToken":"super-secret-json-token","player":"Alex"}"""
        val cleanJson = LaunchLogSanitizer.redactSensitiveLine(onlineJson)
        assertFalse(cleanJson.contains("super-secret-json-token"))
        assertTrue(cleanJson.contains("Alex"))
    }

    @Test
    fun dataModelToStringNeverLeaksAccessToken() {
        val secret = "very-private-msa-token-999"
        val account = LauncherAccount(
            id = "acct_1",
            username = "Hamid",
            uuid = "00000000-0000-0000-0000-000000000001",
            type = AccountType.ONLINE,
            accessToken = secret
        )
        val spec = JavaLaunchSpec(
            profileName = "Main",
            version = "1.21.4",
            modLoader = "Fabric",
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/jre",
            selectedRuntimeName = "Auto",
            minRamMib = 512,
            maxRamMib = 2048,
            gcFlag = "-XX:+UseG1GC",
            customJvmArgs = "",
            resolution = "1280x720",
            offlineMode = false,
            playerName = "Hamid",
            accountId = "acct_1",
            accountType = "ONLINE",
            accessToken = secret
        )
        val req = VersionDownloadRequest(
            profileName = "Main",
            version = "1.21.4",
            loader = "Fabric",
            minRam = 512,
            maxRam = 2048,
            gcFlag = "-XX:+UseG1GC",
            jvmArgs = "",
            resolution = "1280x720",
            offline = false,
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/jre",
            runtimeName = "Auto",
            playerName = "Hamid",
            rendererName = CubiqRenderer.GL4ES.name,
            skinPath = null,
            skinModel = "classic",
            capeId = "cape_none",
            capePath = null,
            accountId = "acct_1",
            accountType = "ONLINE",
            accountUuid = "00000000-0000-0000-0000-000000000001",
            accessToken = secret,
            avatarPresetId = "avatar_steve",
            jreMirrorBaseUrl = ""
        )
        assertFalse(account.toString().contains(secret))
        assertFalse(spec.toString().contains(secret))
        assertFalse(req.toString().contains(secret))
    }

    @Test
    fun launchIntentOmitsRawTokenAndResolvesFromRepository() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherRepository(context)
        val secret = "repo-stored-online-token-42"
        val account = LauncherAccount(
            id = "acct_online_test",
            username = "Builder",
            uuid = "11111111-1111-1111-1111-111111111111",
            type = AccountType.ONLINE,
            accessToken = secret
        )
        repo.saveAccounts(listOf(account))

        val intent = CubiqGameLaunchActivity.createIntent(
            context = context,
            profileName = "Test",
            version = "1.20.4",
            loader = "Vanilla",
            minRam = 512,
            maxRam = 2048,
            gcFlag = "-XX:+UseG1GC",
            jvmArgs = "",
            resolution = "1280x720",
            offline = false,
            accountId = account.id,
            accountType = "ONLINE",
            accountUuid = account.uuid,
            accessToken = secret
        )
        @Suppress("DEPRECATION")
        assertFalse(intent.hasExtra(CubiqGameLaunchActivity.EXTRA_ACCESS_TOKEN))

        val parsed = CubiqLaunchConfig.fromIntent(intent)
        assertNotNull(parsed)
        val resolved = CubiqLaunchConfig.resolveAccessToken(repo, parsed!!)
        assertEquals(secret, resolved)

        val offlineConfig = parsed.copy(offline = true, accountType = "OFFLINE")
        assertEquals("", CubiqLaunchConfig.resolveAccessToken(repo, offlineConfig))
    }
}
