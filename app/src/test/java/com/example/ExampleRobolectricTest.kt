package com.example

import com.example.game.engine.GameSimulation
import com.example.game.model.GamePhase
import com.example.game.model.GraphicsQuality
import com.example.game.model.WeaponType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

  @Test
  fun `manifest is offline landscape and app name matches`() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    assertFalse("Must not declare INTERNET permission", manifest.contains("android.permission.INTERNET"))
    assertTrue("Must lock to landscape orientation", manifest.contains("sensorLandscape"))

    val strings = File("src/main/res/values/strings.xml").readText()
    assertTrue("App name must be Ayesha Stress Relief", strings.contains("Ayesha Stress Relief"))
  }

  @Test
  fun `hud snapshot exposes all four weapons and graphics presets`() {
    val sim = GameSimulation()
    sim.graphicsQuality = GraphicsQuality.ULTRA_SMOOTH
    sim.resetMatch(startPlaying = true)
    val snap = sim.buildHudSnapshot()

    assertEquals(GamePhase.PLAYING, snap.phase)
    assertEquals(100, snap.health)
    assertEquals(100, snap.armor)
    assertEquals(100f, snap.stamina, 0.01f)
    assertEquals(4, snap.weaponSlots.size)
    assertEquals(WeaponType.M416, snap.activeWeapon)
    assertEquals(GraphicsQuality.ULTRA_SMOOTH, snap.graphicsQuality)
  }
}
