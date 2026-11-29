package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.TacticalAudioEngine
import com.example.game.engine.GameSimulation
import com.example.game.model.GamePhase
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudSnapshot
import com.example.game.model.WeaponType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = application.getSharedPreferences("ayesha_tdm_prefs", Context.MODE_PRIVATE)
  val audioEngine = TacticalAudioEngine(application)
  val simulation = GameSimulation(sound = audioEngine)

  private val _hudState = MutableStateFlow(simulation.buildHudSnapshot())
  val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private var lastHudEmitMs = 0L

  init {
    val savedQualityName = prefs.getString("graphics_quality", GraphicsQuality.BALANCED.name)
    val savedQuality =
      GraphicsQuality.entries.firstOrNull { it.name == savedQualityName } ?: GraphicsQuality.BALANCED
    val savedSens = prefs.getFloat("touch_sensitivity", 1.0f).coerceIn(0.4f, 2.2f)
    val savedBest = prefs.getInt("best_score", 0)

    simulation.graphicsQuality = savedQuality
    simulation.touchSensitivity = savedSens
    simulation.bestScore = savedBest
    audioEngine.initializeAsync()
    publishSnapshotNow()
  }

  fun onRenderFrameTick(fps: Int) {
    val now = System.currentTimeMillis()
    if (now - lastHudEmitMs >= 32L) { // ~30Hz HUD refresh
      lastHudEmitMs = now
      val snap = simulation.buildHudSnapshot()
      if (snap.bestScore > prefs.getInt("best_score", 0)) {
        prefs.edit().putInt("best_score", snap.bestScore).apply()
      }
      _hudState.value = snap
    }
  }

  private fun publishSnapshotNow() {
    _hudState.value = simulation.buildHudSnapshot()
  }

  fun startMatch() {
    simulation.resetMatch(startPlaying = true)
    publishSnapshotNow()
  }

  fun pauseMatch() {
    if (simulation.phase == GamePhase.PLAYING) {
      simulation.phase = GamePhase.PAUSED
      simulation.fireHeld = false
      simulation.moveForward = 0f
      simulation.moveRight = 0f
      publishSnapshotNow()
    }
  }

  fun resumeMatch() {
    if (simulation.phase == GamePhase.PAUSED) {
      simulation.phase = GamePhase.PLAYING
      publishSnapshotNow()
    }
  }

  fun exitToLobby() {
    simulation.resetMatch(startPlaying = false)
    publishSnapshotNow()
  }

  fun setGraphicsQuality(quality: GraphicsQuality) {
    simulation.graphicsQuality = quality
    prefs.edit().putString("graphics_quality", quality.name).apply()
    publishSnapshotNow()
  }

  fun setTouchSensitivity(sens: Float) {
    val clamped = sens.coerceIn(0.4f, 2.2f)
    simulation.touchSensitivity = clamped
    prefs.edit().putFloat("touch_sensitivity", clamped).apply()
    publishSnapshotNow()
  }

  fun toggleMute() {
    val next = !_isMuted.value
    _isMuted.value = next
    audioEngine.isMuted = next
  }

  fun setMoveVector(forward: Float, right: Float) {
    simulation.moveForward = forward.coerceIn(-1f, 1f)
    simulation.moveRight = right.coerceIn(-1f, 1f)
  }

  fun addLookDelta(deltaYawDeg: Float, deltaPitchDeg: Float) {
    simulation.addLookDelta(deltaYawDeg, deltaPitchDeg)
  }

  fun setFireHeld(held: Boolean) {
    val wasHeld = simulation.fireHeld
    simulation.fireHeld = held
    if (held && !wasHeld) {
      simulation.triggerSingleFire()
    }
  }

  fun triggerSingleFire() {
    simulation.triggerSingleFire()
  }

  fun toggleAds() {
    simulation.toggleAds()
    publishSnapshotNow()
  }

  fun setAds(enabled: Boolean) {
    simulation.applyAdsEnabled(enabled)
    publishSnapshotNow()
  }

  fun toggleSprint() {
    simulation.toggleSprint()
    publishSnapshotNow()
  }

  fun setSprintHeld(held: Boolean) {
    simulation.sprintHeld = held
    if (held) {
      simulation.isCrouching = false
      simulation.isAds = false
    }
  }

  fun triggerJump() {
    simulation.triggerJump()
  }

  fun toggleCrouch() {
    simulation.toggleCrouch()
    publishSnapshotNow()
  }

  fun triggerReload() {
    simulation.triggerReload()
    publishSnapshotNow()
  }

  fun quickThrowGrenade() {
    simulation.quickThrowGrenade()
    publishSnapshotNow()
  }

  fun selectWeapon(weapon: WeaponType) {
    simulation.selectWeapon(weapon)
    publishSnapshotNow()
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release()
  }
}
