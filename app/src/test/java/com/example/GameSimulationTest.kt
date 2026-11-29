package com.example

import com.example.game.engine.GameSimulation
import com.example.game.model.EnemyId
import com.example.game.model.GamePhase
import com.example.game.model.Vec3
import com.example.game.model.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2

class GameSimulationTest {

  @Test
  fun `player movement sprint crouch jump and collision work`() {
    val sim = GameSimulation()
    sim.resetMatch(startPlaying = true)
    assertEquals(GamePhase.PLAYING, sim.phase)

    val startZ = sim.playerPos.z
    sim.moveForward = 1f
    sim.sprintHeld = true
    repeat(30) { sim.step(1f / 60f) }

    assertTrue("Player should move forward along -Z", sim.playerPos.z < startZ - 2.0f)
    assertTrue("Sprint should consume stamina", sim.stamina < 100f)

    // Crouch lowers eye height
    sim.toggleCrouch()
    repeat(20) { sim.step(1f / 60f) }
    assertTrue("Crouch lowers eye height", sim.currentEyeHeight < 1.3f)

    // Jump lifts player off ground
    sim.triggerJump()
    sim.step(1f / 60f)
    assertFalse("Player should be airborne after jump", sim.isGrounded)
  }

  @Test
  fun `all four weapons fire reload and switch properly`() {
    val sim = GameSimulation()
    sim.resetMatch(startPlaying = true)

    // M416 starts 30/120
    assertEquals(WeaponType.M416, sim.activeWeapon)
    sim.fireHeld = true
    repeat(20) { sim.step(0.03f) }
    sim.fireHeld = false
    val m4Slot = sim.weaponSlots[WeaponType.M416.slotIndex]
    assertTrue("M416 should consume magazine ammo", m4Slot.magAmmo < 30)

    sim.triggerReload()
    assertTrue(sim.weaponSlots[WeaponType.M416.slotIndex].isReloading)
    repeat(80) { sim.step(0.03f) }
    assertFalse(sim.weaponSlots[WeaponType.M416.slotIndex].isReloading)
    assertEquals(30, sim.weaponSlots[WeaponType.M416.slotIndex].magAmmo)

    // Kar98k 6x Scope ADS
    sim.selectWeapon(WeaponType.KAR98K)
    sim.toggleAds()
    repeat(20) { sim.step(0.03f) }
    assertTrue("Kar98k ADS should zoom FOV tightly", sim.currentFov < 25f)

    // P1911 single shot
    sim.selectWeapon(WeaponType.P1911)
    sim.triggerSingleFire()
    sim.step(0.03f)
    assertEquals(11, sim.weaponSlots[WeaponType.P1911.slotIndex].magAmmo)

    // M67 Frag Grenade 2.2s fuse detonation
    sim.selectWeapon(WeaponType.M67_FRAG)
    sim.quickThrowGrenade()
    assertEquals(1, sim.grenades.size)
    assertEquals(2, sim.weaponSlots[WeaponType.M67_FRAG.slotIndex].magAmmo)
    repeat(85) { sim.step(0.03f) } // > 2.2s
    assertEquals(0, sim.grenades.size)
  }

  @Test
  fun `headshot eliminates runner and respawns after 2_5s`() {
    val sim = GameSimulation()
    sim.resetMatch(startPlaying = true)
    sim.selectWeapon(WeaponType.KAR98K)
    sim.toggleAds()

    // Place Mateen directly in open line-of-sight 10m in front of Ayesha
    sim.playerPos = Vec3(0f, 0f, 20f)
    val targetPos = Vec3(0f, 0f, 10f)
    val mateenIdx = sim.enemies.indexOfFirst { it.id == EnemyId.MATEEN }
    sim.enemies[mateenIdx] = sim.enemies[mateenIdx].copy(position = targetPos, health = 100, isAlive = true)

    // Aim precisely at Mateen's head (y = 1.58 vs Ayesha eye y = 1.72)
    val eye = sim.getEyePosition()
    val head = Vec3(targetPos.x, targetPos.y + 1.58f, targetPos.z)
    val dx = head.x - eye.x
    val dy = head.y - eye.y
    val dz = head.z - eye.z
    val horiz = kotlin.math.sqrt(dx * dx + dz * dz)
    sim.yawDegrees = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
    sim.pitchDegrees = Math.toDegrees(atan2(dy.toDouble(), horiz.toDouble())).toFloat()

    sim.triggerSingleFire()
    sim.step(0.016f)

    val diag = "shotsFired=${sim.shotsFired}, shotsHit=${sim.shotsHit}, mateenHp=${sim.enemies[mateenIdx].health}, eye=$eye, dir=${sim.getLookDirection()}, mateenPos=${sim.enemies[mateenIdx].position}"
    assertEquals(diag, 1, sim.mateenKills)
    assertEquals(1, sim.totalKills)
    assertEquals(1, sim.headshots)
    assertFalse(sim.enemies[mateenIdx].isAlive)

    // Advance 2.6 seconds -> Mateen respawns alive with 100 HP
    repeat(90) { sim.step(0.03f) }
    assertTrue("Mateen should respawn after ~2.5s", sim.enemies[mateenIdx].isAlive)
    assertEquals(100, sim.enemies[mateenIdx].health)
  }
}
