package com.example.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.EnemyId
import com.example.game.model.HitMarkerType
import com.example.game.model.HudSnapshot
import com.example.game.model.WeaponType
import com.example.ui.theme.ArmorCyan
import com.example.ui.theme.MateenBlue
import com.example.ui.theme.NidaCrimson
import com.example.ui.theme.StaminaYellow
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalPanel
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudOverlay(
  hud: HudSnapshot,
  isMuted: Boolean,
  onMoveVector: (forward: Float, right: Float) -> Unit,
  onLookDelta: (yawDeg: Float, pitchDeg: Float) -> Unit,
  onFireHeld: (Boolean) -> Unit,
  onToggleAds: () -> Unit,
  onToggleSprint: () -> Unit,
  onJump: () -> Unit,
  onToggleCrouch: () -> Unit,
  onReload: () -> Unit,
  onThrowGrenade: () -> Unit,
  onSelectWeapon: (WeaponType) -> Unit,
  onPause: () -> Unit,
  onToggleMute: () -> Unit,
) {
  val activeSlot = hud.weaponSlots.getOrNull(hud.activeWeapon.slotIndex)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val fullW = constraints.maxWidth.toFloat()
    val fullH = constraints.maxHeight.toFloat()

    // 1. Right-side touch-and-drag camera aim layer (sits behind right-side buttons, never intercepts left joystick!)
    Box(
      modifier =
        Modifier.fillMaxHeight()
          .fillMaxWidth(0.65f)
          .align(Alignment.CenterEnd)
          .testTag("aim_touch_zone")
          .pointerInput(Unit) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              var lastPos = down.position
              val pointerId = down.id
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) break
                val delta = change.position - lastPos
                lastPos = change.position
                if (delta.x != 0f || delta.y != 0f) {
                  // Drag right -> turn right (negative yaw in our +Y up right-handed look)
                  onLookDelta(-delta.x * 0.16f, -delta.y * 0.14f)
                }
                change.consume()
              }
            }
          }
    )

    // 2. Kar98k 6x Sniper Scope Fullscreen Vignette & Reticle OR Holo / Crosshair
    if (hud.isAds && hud.activeWeapon == WeaponType.KAR98K) {
      SniperScopeOverlay()
    } else {
      TacticalCrosshairCanvas(
        spreadPx = hud.crosshairSpreadPx,
        isHolo = hud.isAds && hud.activeWeapon == WeaponType.M416,
        hitMarkerType = hud.hitMarkerType,
        hitMarkerAlpha = hud.hitMarkerAlpha,
      )
    }

    // 3. Damage vignette flash (from own frag blast)
    if (hud.damageFlashAlpha > 0.01f) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.radialGradient(
                colors = listOf(Color.Transparent, TacticalCrimson.copy(alpha = hud.damageFlashAlpha * 0.55f))
              )
            )
      )
    }

    // 4. 3D-projected floating Damage Numbers
    hud.damageNumbers.forEach { dmg ->
      val px = (dmg.screenX * fullW).roundToInt()
      val py = (dmg.screenY * fullH).roundToInt()
      val alpha = (dmg.life / dmg.maxLife).coerceIn(0f, 1f)
      Text(
        text = if (dmg.isHeadshot) "${dmg.amount}!" else "${dmg.amount}",
        color = if (dmg.isHeadshot) TacticalAmberBright.copy(alpha = alpha) else TextPrimary.copy(alpha = alpha),
        fontSize = if (dmg.isHeadshot) 20.sp else 15.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.offset { IntOffset(px - 18, py - 24) },
      )
    }

    // 5. Safe-area HUD chrome
    Box(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      // TOP-LEFT: FPS, Mute, Pause, Kill Feed
      Column(
        modifier = Modifier.align(Alignment.TopStart),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            color = TacticalPanel,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, TacticalBorder),
          ) {
            Text(
              text = "${hud.fps} FPS",
              style = MaterialTheme.typography.labelSmall,
              color = if (hud.fps >= 45) TacticalGreen else TacticalAmber,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp).testTag("fps_counter"),
            )
          }
          Surface(
            color = TacticalPanel,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, TacticalBorder),
          ) {
            IconButton(
              onClick = onToggleMute,
              modifier = Modifier.size(48.dp).testTag("mute_button"),
            ) {
              Icon(
                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                tint = TextPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Surface(
            color = TacticalPanel,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.65f)),
          ) {
            IconButton(
              onClick = onPause,
              modifier = Modifier.size(48.dp).testTag("pause_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Pause,
                contentDescription = "Pause game",
                tint = TacticalAmberBright,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }

        // Kill Feed
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          hud.killFeed.forEach { kf ->
            Surface(
              color = TacticalObsidian.copy(alpha = 0.72f),
              shape = RoundedCornerShape(4.dp),
              border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.6f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(kf.killer, style = MaterialTheme.typography.labelSmall, color = TacticalGreen)
                Text("[${kf.weaponName}]", style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
                if (kf.isHeadshot) {
                  Text("HS", style = MaterialTheme.typography.labelSmall, color = TacticalCrimson, fontWeight = FontWeight.Black)
                }
                Text(
                  kf.victim,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (kf.victimId == EnemyId.MATEEN) MateenBlue else NidaCrimson,
                )
              }
            }
          }
        }
      }

      // TOP-CENTER: TDM Scoreboard (Mateen Kills | Timer & Score | Nida Kills) + Feedback Banner
      Column(
        modifier = Modifier.align(Alignment.TopCenter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          color = TacticalPanel,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, TacticalBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Mateen Kills (Blue)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("MATEEN", style = MaterialTheme.typography.labelSmall, color = MateenBlue)
              Text(
                "${hud.mateenKills}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.testTag("mateen_kills_text"),
              )
            }

            // Timer + Score + Total Kills
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              val mins = (hud.matchTimeRemainingSec / 60f).toInt()
              val secs = (hud.matchTimeRemainingSec % 60f).toInt()
              Text(
                String.format("%02d:%02d", mins, secs),
                style = MaterialTheme.typography.titleMedium,
                color = TacticalAmberBright,
                modifier = Modifier.testTag("match_timer_text"),
              )
              Text(
                "SCORE ${hud.score} • KILLS ${hud.totalKills}",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalGreen,
                modifier = Modifier.testTag("score_kills_text"),
              )
            }

            // Nida Kills (Crimson)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("NIDA", style = MaterialTheme.typography.labelSmall, color = NidaCrimson)
              Text(
                "${hud.nidaKills}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.testTag("nida_kills_text"),
              )
            }
          }
        }

        hud.screenFeedbackBanner?.let { msg ->
          Surface(
            color = TacticalObsidian.copy(alpha = 0.84f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, TacticalAmber),
          ) {
            Text(
              text = msg,
              style = MaterialTheme.typography.labelMedium,
              color = TacticalAmberBright,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
          }
        }

        hud.activeGrenadeFuse?.let { fuse ->
          Surface(
            color = TacticalCrimson.copy(alpha = 0.85f),
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = "FRAG FUSE ${String.format("%.1f", fuse)}s",
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
          }
        }
      }

      // TOP-RIGHT: Runner Status & Graphics Badge
      Surface(
        color = TacticalPanel,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = Modifier.align(Alignment.TopEnd),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          horizontalAlignment = Alignment.End,
        ) {
          Text(
            hud.graphicsQuality.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TacticalAmber,
          )
          RunnerMiniBar("MATEEN", hud.mateenHealth, hud.mateenAlive, MateenBlue)
          RunnerMiniBar("NIDA", hud.nidaHealth, hud.nidaAlive, NidaCrimson)
        }
      }

      // RELOADING INDICATOR (above center-bottom HUD)
      if (activeSlot?.isReloading == true) {
        Surface(
          color = TacticalObsidian.copy(alpha = 0.86f),
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, TacticalAmber),
          modifier = Modifier.align(Alignment.Center).offset(y = 74.dp),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).width(150.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text("RELOADING ${hud.activeWeapon.displayName}...", style = MaterialTheme.typography.labelSmall, color = TacticalAmberBright)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
              progress = { activeSlot.reloadProgress.coerceIn(0f, 1f) },
              color = TacticalAmber,
              trackColor = TacticalBorder,
              modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            )
          }
        }
      }

      // BOTTOM-LEFT: Virtual Movement Joystick + Secondary Quick-Fire
      Row(
        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        VirtualJoystick(
          size = 132.dp,
          onVectorChange = onMoveVector,
        )
        TacticalCircleButton(
          label = "FIRE",
          icon = Icons.Default.LocalFireDepartment,
          size = 54.dp,
          containerColor = TacticalCrimson.copy(alpha = 0.72f),
          borderColor = TacticalAmberBright,
          testTag = "left_fire_button",
          onPressChange = onFireHeld,
        )
      }

      // BOTTOM-CENTER: Health, Armor, Stamina, Ammo & 4 Weapon Inventory Slots
      Column(
        modifier = Modifier.align(Alignment.BottomCenter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Active Weapon & Ammo Readout + Vitals Bars
        Surface(
          color = TacticalPanel,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, TacticalBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // HP / Armor / Stamina bars
            Column(modifier = Modifier.width(136.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              StatBarRow("HP", hud.health, 100, if (hud.health > 35) TacticalGreen else TacticalCrimson)
              StatBarRow("ARM", hud.armor, 100, ArmorCyan)
              StatBarRow("STM", hud.stamina.toInt(), 100, StaminaYellow)
            }

            // Weapon Name & Mag / Reserve
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "${hud.activeWeapon.displayName} • ${hud.activeWeapon.scopeLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalAmber,
              )
              Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "${activeSlot?.magAmmo ?: 0}",
                  style = MaterialTheme.typography.headlineMedium,
                  color = if ((activeSlot?.magAmmo ?: 0) <= 3) TacticalCrimson else TextPrimary,
                  modifier = Modifier.testTag("mag_ammo_text"),
                )
                if (hud.activeWeapon != WeaponType.M67_FRAG) {
                  Text(
                    text = "/ ${activeSlot?.reserveAmmo ?: 0}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 3.dp).testTag("reserve_ammo_text"),
                  )
                }
              }
            }
          }
        }

        // Weapon Inventory Slots 1-4
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          WeaponType.entries.forEach { weapon ->
            val slot = hud.weaponSlots.getOrNull(weapon.slotIndex)
            val selected = hud.activeWeapon == weapon
            Surface(
              color = if (selected) TacticalAmber.copy(alpha = 0.24f) else TacticalPanel,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) TacticalAmber else TacticalBorder),
              modifier =
                Modifier.height(48.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { onSelectWeapon(weapon) }
                  .testTag("weapon_slot_${weapon.slotIndex + 1}"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  "${weapon.slotIndex + 1}. ${weapon.displayName}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) TacticalAmberBright else TextPrimary,
                )
                Text(
                  if (weapon == WeaponType.M67_FRAG) "x${slot?.magAmmo ?: 0}"
                  else "${slot?.magAmmo ?: 0}/${slot?.reserveAmmo ?: 0}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }
          }
        }
      }

      // BOTTOM-RIGHT: PUBG-Style Action Cluster (FIRE, SCOPE/ADS, JUMP, CROUCH, RELOAD, SPRINT, GRENADE)
      Box(
        modifier = Modifier.align(Alignment.BottomEnd).size(width = 240.dp, height = 215.dp),
      ) {
        // SPRINT (top-left of cluster)
        TacticalActionPill(
          label = "SPRINT",
          active = hud.isSprinting,
          icon = Icons.AutoMirrored.Filled.DirectionsRun,
          testTag = "sprint_button",
          modifier = Modifier.align(Alignment.TopStart).padding(top = 6.dp),
          onClick = onToggleSprint,
        )

        // SCOPE / ADS (top-right)
        TacticalActionPill(
          label = if (hud.activeWeapon == WeaponType.KAR98K) "6x SCOPE" else "ADS",
          active = hud.isAds,
          icon = Icons.Default.GpsFixed,
          testTag = "ads_button",
          modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp),
          onClick = onToggleAds,
        )

        // JUMP (middle-right above crouch)
        TacticalCircleClickButton(
          label = "JUMP",
          icon = Icons.Default.ArrowUpward,
          size = 52.dp,
          active = !hud.isGrounded,
          testTag = "jump_button",
          modifier = Modifier.align(Alignment.CenterEnd).offset(y = (-8).dp),
          onClick = onJump,
        )

        // CROUCH (bottom-right corner)
        TacticalActionPill(
          label = "CROUCH",
          active = hud.isCrouching,
          icon = Icons.Default.Shield,
          testTag = "crouch_button",
          modifier = Modifier.align(Alignment.BottomEnd),
          onClick = onToggleCrouch,
        )

        // RELOAD (bottom-center-left)
        TacticalCircleClickButton(
          label = "RLD",
          icon = Icons.Default.Refresh,
          size = 50.dp,
          active = activeSlot?.isReloading == true,
          testTag = "reload_button",
          modifier = Modifier.align(Alignment.BottomStart).offset(x = 64.dp),
          onClick = onReload,
        )

        // GRENADE (bottom-left of right cluster)
        val fragCount = hud.weaponSlots.getOrNull(WeaponType.M67_FRAG.slotIndex)?.magAmmo ?: 0
        TacticalCircleClickButton(
          label = "FRAG($fragCount)",
          icon = Icons.Default.LocalFireDepartment,
          size = 50.dp,
          active = fragCount > 0 && hud.activeWeapon == WeaponType.M67_FRAG,
          accentColor = TacticalAmber,
          testTag = "grenade_button",
          modifier = Modifier.align(Alignment.BottomStart),
          onClick = onThrowGrenade,
        )

        // LARGE FIRE BUTTON (center of right thumb arc — supports drag-to-aim while holding fire!)
        Box(
          modifier =
            Modifier.align(Alignment.Center)
              .offset(x = (-10).dp, y = (-4).dp)
              .size(84.dp)
              .clip(CircleShape)
              .background(TacticalCrimson.copy(alpha = 0.78f))
              .border(2.5.dp, TacticalAmberBright, CircleShape)
              .testTag("fire_button")
              .pointerInput(Unit) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  var lastPos = down.position
                  val pid = down.id
                  onFireHeld(true)
                  try {
                    while (true) {
                      val event = awaitPointerEvent()
                      val ch = event.changes.firstOrNull { it.id == pid } ?: break
                      if (!ch.pressed) break
                      val d = ch.position - lastPos
                      lastPos = ch.position
                      if (d.x != 0f || d.y != 0f) {
                        onLookDelta(-d.x * 0.14f, -d.y * 0.12f)
                      }
                      ch.consume()
                    }
                  } finally {
                    onFireHeld(false)
                  }
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.GpsFixed, contentDescription = "Fire weapon", tint = TextPrimary, modifier = Modifier.size(30.dp))
            Text("FIRE", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Black)
          }
        }
      }
    }
  }
}

@Composable
private fun VirtualJoystick(
  size: Dp,
  onVectorChange: (forward: Float, right: Float) -> Unit,
) {
  val density = LocalDensity.current
  val maxRadiusPx = with(density) { (size * 0.36f).toPx() }
  var knobOffset by remember { mutableStateOf(Offset.Zero) }
  var isActive by remember { mutableStateOf(false) }

  Box(
    modifier =
      Modifier.size(size)
        .clip(CircleShape)
        .background(TacticalObsidian.copy(alpha = if (isActive) 0.62f else 0.42f))
        .border(1.5.dp, if (isActive) TacticalAmber else TacticalBorder, CircleShape)
        .testTag("movement_joystick")
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pid = down.id
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            isActive = true

            fun updateStick(pos: Offset) {
              val raw = pos - center
              val dist = sqrt(raw.x * raw.x + raw.y * raw.y)
              val clamped =
                if (dist > maxRadiusPx && dist > 1e-4f) {
                  raw * (maxRadiusPx / dist)
                } else raw
              knobOffset = clamped
              val normX = (clamped.x / maxRadiusPx).coerceIn(-1f, 1f)
              val normY = (-clamped.y / maxRadiusPx).coerceIn(-1f, 1f) // Up is +forward
              onVectorChange(normY, normX)
            }

            updateStick(down.position)
            try {
              while (true) {
                val event = awaitPointerEvent()
                val ch = event.changes.firstOrNull { it.id == pid } ?: break
                if (!ch.pressed) break
                updateStick(ch.position)
                ch.consume()
              }
            } finally {
              isActive = false
              knobOffset = Offset.Zero
              onVectorChange(0f, 0f)
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        color = TacticalBorder.copy(alpha = 0.65f),
        radius = this.size.minDimension * 0.25f,
        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
      )
      drawCircle(
        color = if (isActive) TacticalAmber else TextPrimary.copy(alpha = 0.85f),
        radius = this.size.minDimension * 0.19f,
        center = Offset(this.size.width / 2f + knobOffset.x, this.size.height / 2f + knobOffset.y),
      )
    }
  }
}

@Composable
private fun TacticalCrosshairCanvas(
  spreadPx: Float,
  isHolo: Boolean,
  hitMarkerType: HitMarkerType,
  hitMarkerAlpha: Float,
) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val lineLen = 14f

    if (isHolo) {
      drawCircle(
        color = TacticalCrimson.copy(alpha = 0.72f),
        radius = 28f,
        center = Offset(cx, cy),
        style = Stroke(width = 3f),
      )
      drawCircle(color = TacticalAmberBright, radius = 4.5f, center = Offset(cx, cy))
    } else {
      val color = TextPrimary.copy(alpha = 0.92f)
      drawLine(color, Offset(cx - spreadPx - lineLen, cy), Offset(cx - spreadPx, cy), strokeWidth = 3f, cap = StrokeCap.Round)
      drawLine(color, Offset(cx + spreadPx, cy), Offset(cx + spreadPx + lineLen, cy), strokeWidth = 3f, cap = StrokeCap.Round)
      drawLine(color, Offset(cx, cy - spreadPx - lineLen), Offset(cx, cy - spreadPx), strokeWidth = 3f, cap = StrokeCap.Round)
      drawLine(color, Offset(cx, cy + spreadPx), Offset(cx, cy + spreadPx + lineLen), strokeWidth = 3f, cap = StrokeCap.Round)
      drawCircle(color = TacticalAmberBright, radius = 2.6f, center = Offset(cx, cy))
    }

    if (hitMarkerType != HitMarkerType.NONE && hitMarkerAlpha > 0.02f) {
      val hmColor =
        if (hitMarkerType == HitMarkerType.HEADSHOT) TacticalCrimson.copy(alpha = hitMarkerAlpha)
        else TextPrimary.copy(alpha = hitMarkerAlpha)
      val inner = 10f
      val outer = 24f
      val stroke = if (hitMarkerType == HitMarkerType.HEADSHOT) 5f else 3.5f
      drawLine(hmColor, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), stroke, cap = StrokeCap.Round)
      drawLine(hmColor, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), stroke, cap = StrokeCap.Round)
      drawLine(hmColor, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), stroke, cap = StrokeCap.Round)
      drawLine(hmColor, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), stroke, cap = StrokeCap.Round)
    }
  }
}

@Composable
private fun SniperScopeOverlay() {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = (size.minDimension * 0.43f)

    // Black scope housing outside circular lens
    drawCircle(
      color = Color.Black,
      radius = size.maxDimension,
      center = Offset(cx, cy),
      style = Stroke(width = (size.maxDimension - radius) * 2f),
    )
    // Scope bezel ring
    drawCircle(
      color = Color(0xFF1F242D),
      radius = radius,
      center = Offset(cx, cy),
      style = Stroke(width = 8f),
    )
    // Crosshair lines & mildots
    val lineColor = Color.Black.copy(alpha = 0.88f)
    drawLine(lineColor, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.2f)
    drawLine(lineColor, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.2f)
    for (i in 1..4) {
      val step = radius * 0.16f * i
      drawCircle(lineColor, 3.5f, Offset(cx + step, cy))
      drawCircle(lineColor, 3.5f, Offset(cx - step, cy))
      drawCircle(lineColor, 3.5f, Offset(cx, cy + step))
      drawCircle(lineColor, 3.5f, Offset(cx, cy - step))
    }
    // Illuminated red center dot
    drawCircle(TacticalCrimson, 4.5f, Offset(cx, cy))
  }
}

@Composable
private fun StatBarRow(label: String, value: Int, max: Int, barColor: Color) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(26.dp))
    Box(
      modifier =
        Modifier.weight(1f)
          .height(7.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(TacticalObsidian)
    ) {
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth((value.toFloat() / max.toFloat()).coerceIn(0f, 1f))
            .background(barColor)
      )
    }
    Text("$value", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(24.dp))
  }
}

@Composable
private fun RunnerMiniBar(name: String, hp: Int, alive: Boolean, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(name, style = MaterialTheme.typography.labelSmall, color = color)
    Text(
      text = if (alive) "$hp HP" else "RESPAWN",
      style = MaterialTheme.typography.labelSmall,
      color = if (alive) TextPrimary else TacticalAmber,
    )
  }
}

@Composable
private fun TacticalCircleButton(
  label: String,
  icon: ImageVector,
  size: Dp,
  containerColor: Color,
  borderColor: Color,
  testTag: String,
  onPressChange: (Boolean) -> Unit,
) {
  Box(
    modifier =
      Modifier.size(size)
        .clip(CircleShape)
        .background(containerColor)
        .border(1.5.dp, borderColor, CircleShape)
        .testTag(testTag)
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pid = down.id
            onPressChange(true)
            try {
              while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                if (!ch.pressed) break
                ch.consume()
              }
            } finally {
              onPressChange(false)
            }
          }
        },
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(18.dp))
      Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary)
    }
  }
}

@Composable
private fun TacticalCircleClickButton(
  label: String,
  icon: ImageVector,
  size: Dp,
  active: Boolean,
  accentColor: Color = TacticalGreen,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(if (active) accentColor.copy(alpha = 0.35f) else TacticalPanel)
        .border(1.5.dp, if (active) accentColor else TacticalBorder, CircleShape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(icon, contentDescription = label, tint = if (active) accentColor else TextPrimary, modifier = Modifier.size(18.dp))
      Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TextPrimary)
    }
  }
}

@Composable
private fun TacticalActionPill(
  label: String,
  active: Boolean,
  icon: ImageVector,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    color = if (active) TacticalAmber.copy(alpha = 0.28f) else TacticalPanel,
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.5.dp, if (active) TacticalAmber else TacticalBorder),
    modifier =
      modifier
        .height(48.dp)
        .clip(RoundedCornerShape(24.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(icon, contentDescription = label, tint = if (active) TacticalAmberBright else TextPrimary, modifier = Modifier.size(16.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) TacticalAmberBright else TextPrimary)
    }
  }
}
