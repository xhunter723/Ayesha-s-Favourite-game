package com.example.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.model.GraphicsQuality
import com.example.game.model.HudSnapshot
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
fun PauseOverlay(
  hud: HudSnapshot,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onExitLobby: () -> Unit,
  onSelectQuality: (GraphicsQuality) -> Unit,
  onChangeSensitivity: (Float) -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xB8070A0E)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = TacticalSlate,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.5.dp, TacticalAmber.copy(alpha = 0.7f)),
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.86f),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("MATCH PAUSED", style = MaterialTheme.typography.headlineMedium, color = TacticalAmberBright)
          Text("SCORE ${hud.score} • KILLS ${hud.totalKills}", style = MaterialTheme.typography.labelMedium, color = TacticalGreen)
        }

        // Graphics Preset Switcher
        Text("GRAPHICS PRESET", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          GraphicsQuality.entries.forEach { q ->
            val selected = q == hud.graphicsQuality
            Surface(
              color = if (selected) TacticalAmber.copy(alpha = 0.22f) else TacticalPanel,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, if (selected) TacticalAmber else TacticalBorder),
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onSelectQuality(q) },
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                  q.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) TacticalAmberBright else TextPrimary,
                )
              }
            }
          }
        }

        Column {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("AIM SENSITIVITY", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("${String.format("%.1f", hud.touchSensitivity)}x", style = MaterialTheme.typography.labelSmall, color = TacticalAmberBright)
          }
          Slider(
            value = hud.touchSensitivity,
            onValueChange = onChangeSensitivity,
            valueRange = 0.5f..2.0f,
            colors = SliderDefaults.colors(thumbColor = TacticalAmber, activeTrackColor = TacticalAmber),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onResume,
            modifier = Modifier.weight(1f).height(48.dp).testTag("resume_button"),
            colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalObsidian),
          ) {
            Text("RESUME", fontWeight = FontWeight.Black)
          }
          OutlinedButton(
            onClick = onRestart,
            modifier = Modifier.weight(1f).height(48.dp).testTag("restart_button"),
            border = BorderStroke(1.dp, TacticalBorder),
          ) {
            Text("RESTART", color = TextPrimary)
          }
          OutlinedButton(
            onClick = onExitLobby,
            modifier = Modifier.weight(1f).height(48.dp).testTag("exit_lobby_button"),
            border = BorderStroke(1.dp, TacticalBorder),
          ) {
            Text("LOBBY", color = TextSecondary)
          }
        }
      }
    }
  }
}

@Composable
fun MatchSummaryOverlay(
  hud: HudSnapshot,
  onPlayAgain: () -> Unit,
  onExitLobby: () -> Unit,
) {
  val accuracy =
    if (hud.shotsFired > 0) ((hud.shotsHit.toFloat() / hud.shotsFired.toFloat()) * 100f).toInt() else 0

  Box(
    modifier = Modifier.fillMaxSize().background(Color(0xCC070A0E)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = TacticalSlate,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.5.dp, TacticalAmber),
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.86f),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("WAREHOUSE TDM COMPLETE", style = MaterialTheme.typography.headlineMedium, color = TacticalAmberBright)
        Text("OPERATOR: AYESHA • BEST SCORE ${hud.bestScore}", style = MaterialTheme.typography.labelMedium, color = TacticalGreen)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StatTile("TOTAL SCORE", "${hud.score}", TacticalAmberBright, Modifier.weight(1f))
          StatTile("TOTAL KILLS", "${hud.totalKills}", TacticalGreen, Modifier.weight(1f))
          StatTile("HEADSHOTS", "${hud.headshots}", TacticalAmber, Modifier.weight(1f))
          StatTile("ACCURACY", "$accuracy%", TextPrimary, Modifier.weight(1f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          StatTile("MATEEN KILLS", "${hud.mateenKills}", MateenBlue, Modifier.weight(1f))
          StatTile("NIDA KILLS", "${hud.nidaKills}", NidaCrimson, Modifier.weight(1f))
        }

        Spacer(Modifier.height(4.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onPlayAgain,
            modifier = Modifier.weight(1f).height(50.dp).testTag("play_again_button"),
            colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalObsidian),
          ) {
            Text("PLAY AGAIN", fontWeight = FontWeight.Black)
          }
          OutlinedButton(
            onClick = onExitLobby,
            modifier = Modifier.weight(1f).height(50.dp),
            border = BorderStroke(1.dp, TacticalBorder),
          ) {
            Text("LOBBY", color = TextPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
  Surface(
    color = TacticalPanel,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, TacticalBorder),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
  }
}
