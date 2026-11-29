package com.example.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.GraphicsQuality
import com.example.game.model.WeaponType
import com.example.ui.theme.ArmorCyan
import com.example.ui.theme.MateenBlue
import com.example.ui.theme.NidaCrimson
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalPanel
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StartScreen(
  selectedQuality: GraphicsQuality,
  sensitivity: Float,
  bestScore: Int,
  onSelectQuality: (GraphicsQuality) -> Unit,
  onChangeSensitivity: (Float) -> Unit,
  onPlayNow: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize().background(TacticalObsidian)) {
    // Atmospheric hero warehouse artwork blended gently over the live orbiting 3D warehouse
    Image(
      painter = painterResource(id = R.drawable.img_warehouse_hero),
      contentDescription = "Warehouse arena backdrop",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().alpha(0.45f),
    )

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xE80B0E14),
                Color(0xA60B0E14),
                Color(0xD80B0E14),
              )
            )
          )
    )

    Row(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(20.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // LEFT COLUMN: Title, Operator Info, Weapons Arsenal, PLAY NOW
      Column(
        modifier = Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color = TacticalAmber.copy(alpha = 0.16f),
              shape = RoundedCornerShape(4.dp),
              border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.6f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Default.WifiOff, contentDescription = "Offline ready", tint = TacticalGreen, modifier = Modifier.size(14.dp))
                Text("100% OFFLINE 3D FPS", style = MaterialTheme.typography.labelSmall, color = TacticalAmberBright)
              }
            }
            if (bestScore > 0) {
              Surface(
                color = TacticalSlate.copy(alpha = 0.85f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, TacticalBorder),
              ) {
                Text(
                  "BEST SCORE: $bestScore",
                  style = MaterialTheme.typography.labelSmall,
                  color = TacticalGreen,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }

          Spacer(Modifier.height(10.dp))

          Text(
            text = "AYESHA: PUBG TDM WAREHOUSE",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 28.sp, lineHeight = 32.sp),
            color = TextPrimary,
          )
          Text(
            text = "Ayesha Stress Relief • Industrial Arena Elimination",
            style = MaterialTheme.typography.bodyLarge,
            color = TacticalAmber,
          )

          Spacer(Modifier.height(12.dp))

          // Operator & Targets Strip
          Surface(
            color = TacticalPanel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("OPERATOR: AYESHA", style = MaterialTheme.typography.labelMedium, color = TacticalGreen)
                Text("100 HP • 100 ARMOR • CATWALK & COVER", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetBadge("MATEEN", MateenBlue)
                TargetBadge("NIDA", NidaCrimson)
              }
            }
          }

          Spacer(Modifier.height(10.dp))

          // Loadout Strip
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            WeaponType.entries.forEach { w ->
              Surface(
                color = TacticalSlate.copy(alpha = 0.88f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                  Text("${w.slotIndex + 1}. ${w.displayName}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                  Text(w.scopeLabel, style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
                }
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        // PLAY NOW Button
        Button(
          onClick = onPlayNow,
          modifier = Modifier.fillMaxWidth().height(56.dp).testTag("play_now_button"),
          shape = RoundedCornerShape(8.dp),
          colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalObsidian),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            "PLAY NOW",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Black),
          )
        }
      }

      // RIGHT COLUMN: Graphics Quality Selection + Sensitivity + Controls
      Surface(
        color = TacticalPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = Modifier.weight(0.95f).fillMaxHeight(),
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(18.dp))
            Text("GRAPHICS QUALITY PRESET", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          }

          GraphicsQuality.entries.forEach { q ->
            val isSelected = q == selectedQuality
            Surface(
              color = if (isSelected) TacticalAmber.copy(alpha = 0.16f) else TacticalSlate.copy(alpha = 0.7f),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) TacticalAmber else TacticalBorder),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onSelectQuality(q) }
                  .testTag("graphics_${q.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(q.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = if (isSelected) TacticalAmberBright else TextPrimary)
                  Text(q.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                if (isSelected) {
                  Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = TacticalAmber, modifier = Modifier.size(20.dp))
                }
              }
            }
          }

          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("AIM SENSITIVITY", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
              Text("${String.format("%.1f", sensitivity)}x", style = MaterialTheme.typography.labelMedium, color = TacticalAmberBright)
            }
            Slider(
              value = sensitivity,
              onValueChange = onChangeSensitivity,
              valueRange = 0.5f..2.0f,
              colors = SliderDefaults.colors(
                thumbColor = TacticalAmber,
                activeTrackColor = TacticalAmber,
                inactiveTrackColor = TacticalBorder,
              ),
            )
          }

          Surface(
            color = TacticalObsidian.copy(alpha = 0.65f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("CONTROLS", style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
              Text("Touch: Left Stick Move • Right Drag Aim • Multi-touch Fire/ADS/Jump", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              Text("Keyboard: WASD • Mouse Look • LMB Fire • RMB/F ADS • Shift/Space/C/R/G/1-4", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TargetBadge(name: String, color: Color) {
  Row(
    modifier =
      Modifier.background(color.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
        .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
        .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(Icons.Default.GpsFixed, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
    Text(name, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
  }
}
