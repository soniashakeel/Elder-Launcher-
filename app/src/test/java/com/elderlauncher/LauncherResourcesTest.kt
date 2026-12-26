package com.elderlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherResourcesTest {

  @Test
  fun appNameResource_isNotBlank() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun verbatimCubiqSkinsAndCapes_presentWithExpectedSizes() {
    val assets = ApplicationProvider.getApplicationContext<Context>().assets
    val expected = mapOf(
      "skins/steve.png" to 1854,
      "skins/alex.png" to 2200,
      "capes/15th_anniversary.png" to 1105,
      "capes/cherry.png" to 694,
      "capes/migrator.png" to 705,
      "capes/minecon_2011.png" to 937,
      "capes/minecon_2012.png" to 3549,
      "capes/minecon_2013.png" to 1111,
      "capes/minecon_2015.png" to 3753,
      "capes/minecon_2016.png" to 754,
      "capes/vanilla.png" to 616
    )
    expected.forEach { (path, size) ->
      val bytes = assets.open(path).use { it.readBytes() }
      assertEquals("Unexpected byte size for $path", size, bytes.size)
    }

    val capeFiles = assets.list("capes")?.toSet().orEmpty()
    assertTrue("Expected preserved custom cape elder_beta.png", "elder_beta.png" in capeFiles)
    listOf("alex.png", "steve.png", "anniversary.png", "founder.png", "minecon.png").forEach { old ->
      assertFalse("Old mismatched cape file should be removed: $old", old in capeFiles)
    }
  }
}
