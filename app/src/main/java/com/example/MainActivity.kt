package com.example

import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.GamePhase
import com.example.game.model.GraphicsQuality
import com.example.game.model.WeaponType
import com.example.game.render.WarehouseRenderer
import com.example.ui.GameViewModel
import com.example.ui.screen.GameHudOverlay
import com.example.ui.screen.MatchSummaryOverlay
import com.example.ui.screen.PauseOverlay
import com.example.ui.screen.StartScreen
import com.example.ui.theme.AyeshaStressReliefTheme

class MainActivity : ComponentActivity() {
  private val viewModel: GameViewModel by viewModels()
  private val pressedKeys = HashSet<Int>()
  private var lastMouseX = Float.NaN
  private var lastMouseY = Float.NaN

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    hideSystemBars()

    setContent {
      AyeshaStressReliefTheme {
        val hud by viewModel.hudState.collectAsStateWithLifecycle()
        val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()

        BackHandler(enabled = hud.phase != GamePhase.LOBBY) {
          when (hud.phase) {
            GamePhase.PLAYING -> viewModel.pauseMatch()
            GamePhase.PAUSED -> viewModel.resumeMatch()
            GamePhase.MATCH_OVER -> viewModel.exitToLobby()
            GamePhase.LOBBY -> Unit
          }
        }

        Box(modifier = Modifier.fillMaxSize()) {
          // Real 3D OpenGL ES Warehouse Surface (runs continuously behind lobby & gameplay)
          WarehouseGlViewport(
            viewModel = viewModel,
            graphicsQuality = hud.graphicsQuality,
          )

          when (hud.phase) {
            GamePhase.LOBBY -> {
              StartScreen(
                selectedQuality = hud.graphicsQuality,
                sensitivity = hud.touchSensitivity,
                bestScore = hud.bestScore,
                onSelectQuality = viewModel::setGraphicsQuality,
                onChangeSensitivity = viewModel::setTouchSensitivity,
                onPlayNow = viewModel::startMatch,
              )
            }
            GamePhase.PLAYING -> {
              GameHudOverlay(
                hud = hud,
                isMuted = isMuted,
                onMoveVector = viewModel::setMoveVector,
                onLookDelta = viewModel::addLookDelta,
                onFireHeld = viewModel::setFireHeld,
                onToggleAds = viewModel::toggleAds,
                onToggleSprint = viewModel::toggleSprint,
                onJump = viewModel::triggerJump,
                onToggleCrouch = viewModel::toggleCrouch,
                onReload = viewModel::triggerReload,
                onThrowGrenade = viewModel::quickThrowGrenade,
                onSelectWeapon = viewModel::selectWeapon,
                onPause = viewModel::pauseMatch,
                onToggleMute = viewModel::toggleMute,
              )
            }
            GamePhase.PAUSED -> {
              PauseOverlay(
                hud = hud,
                onResume = viewModel::resumeMatch,
                onRestart = viewModel::startMatch,
                onExitLobby = viewModel::exitToLobby,
                onSelectQuality = viewModel::setGraphicsQuality,
                onChangeSensitivity = viewModel::setTouchSensitivity,
              )
            }
            GamePhase.MATCH_OVER -> {
              MatchSummaryOverlay(
                hud = hud,
                onPlayAgain = viewModel::startMatch,
                onExitLobby = viewModel::exitToLobby,
              )
            }
          }
        }
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  private fun hideSystemBars() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
    if (viewModel.simulation.phase != GamePhase.PLAYING) {
      if (keyCode == KeyEvent.KEYCODE_ESCAPE && viewModel.simulation.phase == GamePhase.PAUSED) {
        viewModel.resumeMatch()
        return true
      }
      return super.onKeyDown(keyCode, event)
    }

    if (event.repeatCount == 0) {
      pressedKeys.add(keyCode)
      when (keyCode) {
        KeyEvent.KEYCODE_SPACE -> viewModel.triggerJump()
        KeyEvent.KEYCODE_C,
        KeyEvent.KEYCODE_CTRL_LEFT,
        KeyEvent.KEYCODE_CTRL_RIGHT -> viewModel.toggleCrouch()
        KeyEvent.KEYCODE_R -> viewModel.triggerReload()
        KeyEvent.KEYCODE_G -> viewModel.quickThrowGrenade()
        KeyEvent.KEYCODE_F -> viewModel.toggleAds()
        KeyEvent.KEYCODE_1 -> viewModel.selectWeapon(WeaponType.M416)
        KeyEvent.KEYCODE_2 -> viewModel.selectWeapon(WeaponType.KAR98K)
        KeyEvent.KEYCODE_3 -> viewModel.selectWeapon(WeaponType.P1911)
        KeyEvent.KEYCODE_4 -> viewModel.selectWeapon(WeaponType.M67_FRAG)
        KeyEvent.KEYCODE_ESCAPE -> viewModel.pauseMatch()
      }
    }
    syncKeyboardMoveAndSprint()
    return true
  }

  override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
    pressedKeys.remove(keyCode)
    if (viewModel.simulation.phase == GamePhase.PLAYING) {
      syncKeyboardMoveAndSprint()
      return true
    }
    return super.onKeyUp(keyCode, event)
  }

  private fun syncKeyboardMoveAndSprint() {
    var fwd = 0f
    var right = 0f
    if (pressedKeys.contains(KeyEvent.KEYCODE_W) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP)) fwd += 1f
    if (pressedKeys.contains(KeyEvent.KEYCODE_S) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)) fwd -= 1f
    if (pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)) right += 1f
    if (pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)) right -= 1f
    viewModel.setMoveVector(fwd, right)

    val shift =
      pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
        pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT)
    viewModel.setSprintHeld(shift)
  }

  override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
    if (
      viewModel.simulation.phase == GamePhase.PLAYING &&
        (ev.isFromSource(InputDevice.SOURCE_MOUSE) ||
          ev.isFromSource(InputDevice.SOURCE_MOUSE_RELATIVE))
    ) {
      when (ev.actionMasked) {
        MotionEvent.ACTION_HOVER_MOVE,
        MotionEvent.ACTION_MOVE -> {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && ev.isFromSource(InputDevice.SOURCE_MOUSE_RELATIVE)) {
            viewModel.addLookDelta(-ev.x * 0.14f, -ev.y * 0.12f)
          } else {
            val x = ev.x
            val y = ev.y
            if (!lastMouseX.isNaN()) {
              val dx = x - lastMouseX
              val dy = y - lastMouseY
              viewModel.addLookDelta(-dx * 0.18f, -dy * 0.15f)
            }
            lastMouseX = x
            lastMouseY = y
          }
          return true
        }
        MotionEvent.ACTION_BUTTON_PRESS -> {
          if (ev.actionButton == MotionEvent.BUTTON_PRIMARY) {
            viewModel.setFireHeld(true)
            return true
          } else if (ev.actionButton == MotionEvent.BUTTON_SECONDARY) {
            viewModel.toggleAds()
            return true
          }
        }
        MotionEvent.ACTION_BUTTON_RELEASE -> {
          if (ev.actionButton == MotionEvent.BUTTON_PRIMARY) {
            viewModel.setFireHeld(false)
            return true
          }
        }
      }
    }
    return super.dispatchGenericMotionEvent(ev)
  }
}

@Composable
private fun WarehouseGlViewport(
  viewModel: GameViewModel,
  graphicsQuality: GraphicsQuality,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val glView = remember {
    GLSurfaceView(context).apply {
      setEGLContextClientVersion(2)
      preserveEGLContextOnPause = true
      setRenderer(
        WarehouseRenderer(
          simulation = viewModel.simulation,
          onTickFrame = viewModel::onRenderFrameTick,
        )
      )
      renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }
  }

  // Apply dynamic resolution scaling whenever graphicsQuality changes
  LaunchedEffect(graphicsQuality) {
    glView.post {
      val dm = context.resources.displayMetrics
      val w = maxOf(dm.widthPixels, dm.heightPixels)
      val h = minOf(dm.widthPixels, dm.heightPixels)
      val scaledW = (w * graphicsQuality.renderScale).toInt().coerceAtLeast(480)
      val scaledH = (h * graphicsQuality.renderScale).toInt().coerceAtLeast(270)
      glView.holder.setFixedSize(scaledW, scaledH)
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glView.onResume()
        Lifecycle.Event.ON_PAUSE -> glView.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  AndroidView(
    factory = { glView },
    modifier = Modifier.fillMaxSize(),
  )
}
