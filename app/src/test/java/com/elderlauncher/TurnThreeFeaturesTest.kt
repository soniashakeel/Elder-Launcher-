package com.elderlauncher

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.elderlauncher.core.runtime.FirstTimeSetupManager
import com.elderlauncher.core.runtime.SetupTaskStatus
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.model.BedrockInstallation
import com.elderlauncher.data.model.JavaContentTab
import com.elderlauncher.data.model.JavaInstallation
import com.elderlauncher.data.model.ModLoader
import com.elderlauncher.data.storage.JavaContentManager
import com.elderlauncher.ui.components.LauncherInstanceIcons
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class TurnThreeFeaturesTest {

    @Test
    fun expandedContentCategories_andBrowseModsLabel_areConfigured() {
        assertEquals("BROWSE MODS", com.elderlauncher.data.model.JavaContentMode.BROWSE.label)
        assertEquals(
            listOf(
                JavaContentTab.MODS,
                JavaContentTab.SHADERS,
                JavaContentTab.RESOURCE_PACKS,
                JavaContentTab.MODPACKS,
                JavaContentTab.WORLDS
            ),
            JavaContentTab.entries
        )
        assertEquals(setOf("mrpack", "zip"), JavaContentManager.acceptedExtensionsFor(JavaContentTab.MODPACKS))
        assertEquals(setOf("zip", "mcworld"), JavaContentManager.acceptedExtensionsFor(JavaContentTab.WORLDS))
        val rpUrl = JavaContentManager.buildModrinthSearchUrl("faithful", JavaContentTab.RESOURCE_PACKS, "1.21.4")
        assertTrue(rpUrl.contains("resourcepack"))
        val mpUrl = JavaContentManager.buildModrinthSearchUrl("create", JavaContentTab.MODPACKS, "1.21.4", "Fabric")
        assertTrue(mpUrl.contains("modpack"))
    }

    @Test
    fun instanceIconCatalog_andPersistenceWorkForJavaAndBedrock() {
        runBlocking {
            val requiredIds = listOf(
                "block_grass",
                "block_crafting_table",
                "block_furnace",
                "block_obsidian",
                "block_beacon",
                "block_bedrock",
                "block_diamond_block",
                "block_redstone",
                "block_bookshelf",
                "block_tnt",
                "block_command_block",
                "block_netherite",
                "item_diamond",
                "item_ender_pearl",
                "item_redstone",
                "block_enchanting_table",
                "item_chest",
                "item_emerald",
                "item_anvil",
                "item_bedrock",
                "item_book",
                "item_pickaxe",
                "item_sword",
                "item_torch",
                "item_java_cup",
                "item_gear"
            )
            requiredIds.forEach { id ->
                assertEquals(id, LauncherInstanceIcons.presetFor(id).id)
            }
            // Verify 10 bundled ic_item_*.png + 12 verbatim upstream block_*.png drawables are wired
            val drawableBackedCount = LauncherInstanceIcons.all.count { it.drawableRes != null }
            assertEquals(22, drawableBackedCount)
            assertEquals(4, LauncherInstanceIcons.all.count { it.drawableRes == null })

            // Verify verbatim upstream Cubiq-Launcher InputMap keycodes
            assertEquals(256, com.movtery.inputmap.keycodes.LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt())
            assertEquals(32, com.movtery.inputmap.keycodes.LwjglGlfwKeycode.GLFW_KEY_SPACE.toInt())
            assertEquals(257, com.movtery.inputmap.keycodes.LwjglGlfwKeycode.GLFW_KEY_ENTER.toInt())
            assertEquals(
                com.movtery.inputmap.keycodes.LwjglGlfwKeycode.GLFW_KEY_ESCAPE,
                com.movtery.inputmap.keycodes.ControlEventKeycode.getKeycodeFromEvent(
                    com.movtery.inputmap.keycodes.ControlEventKeycode.GLFW_KEY_ESCAPE
                )
            )

            // Verify all 10 real bundled assets/skins/*.png avatars are registered
            val avatarIds = com.elderlauncher.data.model.LauncherCatalog.avatarPresets.map { it.id }.toSet()
            listOf(
                "avatar_steve", "avatar_alex", "avatar_ari", "avatar_efe", "avatar_kai",
                "avatar_makena", "avatar_noor", "avatar_sunny", "avatar_zuri", "avatar_elder_adventurer"
            ).forEach { expected ->
                assertTrue("Missing avatar preset $expected", expected in avatarIds)
            }

            val app = ApplicationProvider.getApplicationContext<Application>()
            val repo = LauncherRepository(app)

            // Custom Java & Bedrock icon persistence
            val customJava = JavaInstallation(
                id = "java_test_icon",
                name = "Diamond Fabric",
                version = "1.21.4",
                modLoader = ModLoader.FABRIC,
                isCustom = true,
                iconId = "item_diamond"
            )
            repo.saveCustomJavaInstallations(listOf(customJava))
            val loadedJava = repo.loadJavaInstallations().first { it.id == "java_test_icon" }
            assertEquals("item_diamond", loadedJava.iconId)

            // Built-in icon override persistence
            val defaultId = repo.loadJavaInstallations().first { !it.isCustom }.id
            repo.saveInstanceIconOverride(defaultId, "block_crafting_table")
            val overridden = repo.loadJavaInstallations().first { it.id == defaultId }
            assertEquals("block_crafting_table", overridden.iconId)

            val customBedrock = BedrockInstallation(
                id = "br_test_icon",
                name = "Obsidian Beta",
                version = "1.21.51",
                channel = "Beta",
                isCustom = true,
                iconId = "block_obsidian"
            )
            repo.saveCustomBedrockInstallations(listOf(customBedrock))
            val loadedBr = repo.loadBedrockInstallations().first { it.id == "br_test_icon" }
            assertEquals("block_obsidian", loadedBr.iconId)
        }
    }

    @Test
    fun firstTimeSetupManager_createsDirectoriesCopiesLicenseAndPersistsCompletion() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val repo = LauncherRepository(app)
            repo.setSetupCompleted(false)
            assertFalse(repo.isSetupCompleted())

            val tempRoot = File(app.cacheDir, "setup_test_mc_root").apply {
                deleteRecursively()
                mkdirs()
            }
            val result = FirstTimeSetupManager.runSetup(
                context = app,
                repository = repo,
                gameRoot = tempRoot
            )
            assertTrue(result.allSucceeded)
            assertEquals(0, result.failedCount)
            assertTrue(result.items.all { it.status == SetupTaskStatus.DONE })
            assertTrue(File(tempRoot, "mods").isDirectory)
            assertTrue(File(tempRoot, "shaderpacks").isDirectory)
            assertTrue(File(tempRoot, "versions").isDirectory)
            assertTrue(File(app.filesDir, "games/runtimes").isDirectory)
            assertTrue(File(app.filesDir, "games/runtimes/jna/jna-arm64.zip").isFile)
            assertTrue(File(app.filesDir, "components/auth_libs/authlib-injector.jar").isFile)
            assertTrue(File(app.filesDir, "components/caciocavallo17/cacio-agent.jar").isFile)
            assertTrue(File(tempRoot, "options.txt").isFile)
            assertNotNull(
                com.elderlauncher.core.runtime.OfflineYggdrasilServer.findAuthlibInjectorJar(
                    listOf(app.filesDir)
                )
            )
            assertTrue(File(app.filesDir, "licenses/Elder-Java-Engine-GPL-3.0.txt").isFile)
            assertTrue(repo.isSetupCompleted())
            tempRoot.deleteRecursively()
        }
    }
}
