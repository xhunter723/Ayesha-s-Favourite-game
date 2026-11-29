package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.engine.GameSimulation
import com.example.game.model.EnemyState
import com.example.game.model.GamePhase
import com.example.game.model.Vec3
import com.example.game.model.WeaponType
import com.example.game.world.MaterialKind
import com.example.game.world.WarehouseMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class WarehouseRenderer(
  private val simulation: GameSimulation,
  private val onTickFrame: (fps: Int) -> Unit,
) : GLSurfaceView.Renderer {

  private var program = 0
  private var aPos = 0
  private var aNormal = 0
  private var aUv = 0

  private var uMvp = 0
  private var uModel = 0
  private var uTex = 0
  private var uTint = 0
  private var uUvScale = 0
  private var uEmissive = 0
  private var uCamPos = 0
  private var uFogDensity = 0
  private var uEnableSpecular = 0
  private var uMuzzleLightPos = 0
  private var uMuzzleLightIntensity = 0

  private lateinit var cubeMesh: GpuMesh
  private lateinit var cylinderMesh: GpuMesh
  private lateinit var sphereMesh: GpuMesh
  private lateinit var floorMesh: GpuMesh
  private lateinit var roofMesh: GpuMesh
  private val rampMeshes = mutableListOf<GpuMesh>()

  private var textures: Map<MaterialKind, Int> = emptyMap()
  private var whiteTex = 0

  private var surfaceW = 1280
  private var surfaceH = 720

  // Reusable matrices
  private val projMatrix = FloatArray(16)
  private val viewMatrix = FloatArray(16)
  private val vpMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)
  private val vmProjMatrix = FloatArray(16)

  // Frame timing
  private var lastFrameNs = System.nanoTime()
  private var fpsFrames = 0
  private var fpsAccumSec = 0f
  private var lobbyOrbitAngle = 0f

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES20.glClearColor(0.08f, 0.10f, 0.13f, 1.0f)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glCullFace(GLES20.GL_BACK)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

    program = buildShaderProgram()
    aPos = GLES20.glGetAttribLocation(program, "aPos")
    aNormal = GLES20.glGetAttribLocation(program, "aNormal")
    aUv = GLES20.glGetAttribLocation(program, "aUv")

    uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    uModel = GLES20.glGetUniformLocation(program, "uModel")
    uTex = GLES20.glGetUniformLocation(program, "uTex")
    uTint = GLES20.glGetUniformLocation(program, "uTint")
    uUvScale = GLES20.glGetUniformLocation(program, "uUvScale")
    uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
    uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
    uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    uEnableSpecular = GLES20.glGetUniformLocation(program, "uEnableSpecular")
    uMuzzleLightPos = GLES20.glGetUniformLocation(program, "uMuzzleLightPos")
    uMuzzleLightIntensity = GLES20.glGetUniformLocation(program, "uMuzzleLightIntensity")

    cubeMesh = MeshFactory.createCube()
    cylinderMesh = MeshFactory.createCylinder(14)
    sphereMesh = MeshFactory.createSphere(10, 14)
    floorMesh = MeshFactory.createTiledFloor(WarehouseMap.HALF_W, WarehouseMap.HALF_L, 0f, 1f, 14f, 18f)
    roofMesh = MeshFactory.createTiledFloor(WarehouseMap.HALF_W, WarehouseMap.HALF_L, WarehouseMap.ROOF_Y, -1f, 8f, 10f)
    rampMeshes.clear()
    for (r in simulation.map.ramps) {
      rampMeshes += MeshFactory.createRampMesh(r)
    }

    textures = ProceduralTextures.loadAllTextures()
    whiteTex = ProceduralTextures.createSolidWhiteTexture()
    lastFrameNs = System.nanoTime()
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    surfaceW = width.coerceAtLeast(1)
    surfaceH = height.coerceAtLeast(1)
    GLES20.glViewport(0, 0, surfaceW, surfaceH)
  }

  override fun onDrawFrame(gl: GL10?) {
    val now = System.nanoTime()
    val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.06f)
    lastFrameNs = now

    fpsFrames++
    fpsAccumSec += dt
    if (fpsAccumSec >= 0.4f) {
      val fps = (fpsFrames / fpsAccumSec).toInt().coerceIn(1, 120)
      simulation.currentFps = fps
      fpsFrames = 0
      fpsAccumSec = 0f
    }

    simulation.step(dt)
    onTickFrame(simulation.currentFps)

    val quality = simulation.graphicsQuality
    GLES20.glViewport(0, 0, surfaceW, surfaceH)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glUseProgram(program)

    val aspect = surfaceW.toFloat() / surfaceH.toFloat()
    val eye: Vec3
    val lookTarget: Vec3
    val fov: Float

    if (simulation.phase == GamePhase.LOBBY) {
      lobbyOrbitAngle += dt * 11f
      val rad = Math.toRadians(lobbyOrbitAngle.toDouble()).toFloat()
      eye = Vec3(sin(rad) * 19f, 7.2f, cos(rad) * 24f)
      lookTarget = Vec3(0f, 2.2f, 0f)
      fov = 66f
    } else {
      val baseEye = simulation.getEyePosition()
      val shakeX = if (simulation.screenShake > 0f) (sin(now * 0.0001f) * simulation.screenShake * 0.08f) else 0f
      val shakeY = if (simulation.screenShake > 0f) (cos(now * 0.00013f) * simulation.screenShake * 0.08f) else 0f
      eye = baseEye + Vec3(shakeX, shakeY, 0f)
      val dir = simulation.getLookDirection()
      lookTarget = eye + dir
      fov = simulation.currentFov
    }

    Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.08f, 160f)
    Matrix.setLookAtM(
      viewMatrix,
      0,
      eye.x, eye.y, eye.z,
      lookTarget.x, lookTarget.y, lookTarget.z,
      0f, 1f, 0f,
    )
    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    simulation.updateViewProjMatrix(vpMatrix)

    GLES20.glUniform3f(uCamPos, eye.x, eye.y, eye.z)
    GLES20.glUniform1f(uFogDensity, quality.fogDensity)
    GLES20.glUniform1f(uEnableSpecular, if (quality.enableSpecular) 1f else 0f)

    // Dynamic muzzle flash light
    val flash = (simulation.muzzleFlashTimer / 0.065f).coerceIn(0f, 1f)
    val muzzlePos = eye + simulation.getLookDirection() * 0.8f
    GLES20.glUniform3f(uMuzzleLightPos, muzzlePos.x, muzzlePos.y, muzzlePos.z)
    GLES20.glUniform1f(uMuzzleLightIntensity, flash * 1.6f)

    // 1. Floor & Roof
    drawWorldMesh(floorMesh, MaterialKind.CONCRETE_FLOOR, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
    drawWorldMesh(roofMesh, MaterialKind.WAREHOUSE_WALL, 0.45f, 0.48f, 0.54f, 1f, 1f, 1f, 0f)

    // 2. Ceiling Steel Trusses & Emissive Lamps
    for (z in listOf(-24f, -8f, 8f, 24f)) {
      drawCubeBox(0f, WarehouseMap.ROOF_Y - 0.35f, z, WarehouseMap.HALF_W * 2f, 0.45f, 0.45f, MaterialKind.STEEL_BEAM, 0.8f, 0.8f, 0.85f)
    }
    for (lp in simulation.map.lightPositions) {
      drawCubeBox(lp.x, lp.y + 0.3f, lp.z, 2.2f, 0.25f, 0.6f, MaterialKind.CEILING_LAMP, 1f, 0.92f, 0.72f, emissive = 1.0f)
    }

    // 3. All Warehouse Map Boxes (Walls, Containers, Crates, Pillars, Catwalks, Barriers)
    for (box in simulation.map.boxes) {
      val uvX = (maxOf(box.sizeX, box.sizeZ) / 3.0f).coerceAtLeast(1f)
      val uvY = (box.sizeY / 3.0f).coerceAtLeast(1f)
      drawCubeBox(
        cx = box.centerX,
        cy = box.centerY,
        cz = box.centerZ,
        sx = box.sizeX,
        sy = box.sizeY,
        sz = box.sizeZ,
        mat = box.material,
        r = 1f, g = 1f, b = 1f,
        uvX = uvX,
        uvY = uvY,
      )
    }

    // 4. Sloped Catwalk Ramps
    for (rm in rampMeshes) {
      drawWorldMesh(rm, MaterialKind.CATWALK_DECK, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
    }

    // 5. Tactical Supply Pickups (Med/Armor Crates)
    for (p in simulation.pickups) {
      if (!p.active) continue
      val bobY = p.position.y + 0.45f + sin(p.bobPhase) * 0.1f
      drawCubeBox(
        p.position.x, bobY, p.position.z,
        0.65f, 0.45f, 0.65f,
        MaterialKind.WOOD_CRATE,
        0.22f, 0.95f, 0.42f,
        emissive = 0.45f,
        rotY = p.bobPhase * 45f,
      )
    }

    // 6. 3D Characters: Mateen & Nida
    for (enemy in simulation.enemies) {
      drawHumanoidCharacter(enemy, quality.enableShadows)
    }

    // 7. Thrown Grenades, Tracers, Casings, Particles
    for (g in simulation.grenades) {
      drawSphereObj(g.position.x, g.position.y, g.position.z, 0.14f, 0.25f, 0.34f, 0.18f, 0f)
      // Blinking red fuse indicator
      val blink = if ((g.fuseRemaining * 8f).toInt() % 2 == 0) 1f else 0.1f
      drawSphereObj(g.position.x, g.position.y + 0.1f, g.position.z, 0.06f, 1f, 0.15f, 0.1f, blink)
    }

    for (t in simulation.tracers) {
      val mid = (t.start + t.end) * 0.5f
      val delta = t.end - t.start
      val len = delta.length()
      if (len > 0.05f) {
        val dir = delta * (1f / len)
        val yaw = Math.toDegrees(kotlin.math.atan2(dir.x.toDouble(), dir.z.toDouble())).toFloat()
        val pitch = -Math.toDegrees(kotlin.math.asin(dir.y.coerceIn(-1f, 1f).toDouble())).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mid.x, mid.y, mid.z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        val thick = if (t.isSniper) 0.045f else 0.024f
        Matrix.scaleM(modelMatrix, 0, thick, thick, len)
        drawSolidMesh(cubeMesh, whiteTex, if (t.isSniper) 0.95f else 1f, if (t.isSniper) 0.95f else 0.82f, if (t.isSniper) 1f else 0.35f, (t.life / t.maxLife).coerceIn(0f, 1f), 1f, 1f, 1f)
      }
    }

    for (c in simulation.casings) {
      drawCubeBox(c.position.x, c.position.y, c.position.z, 0.025f, 0.025f, 0.07f, MaterialKind.CONTAINER_AMBER, 0.92f, 0.78f, 0.28f, rotY = c.rotDeg, emissive = 0.25f)
    }

    for (pt in simulation.particles) {
      val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
      drawSphereObj(pt.position.x, pt.position.y, pt.position.z, pt.size, pt.r, pt.g, pt.b, 0.75f, alpha)
    }

    // 8. First-Person 3D Weapon Viewmodel (only when playing & not inside Kar98k 6x full-screen scope)
    val hideForSniperScope = simulation.isAds && simulation.activeWeapon == WeaponType.KAR98K
    if (simulation.phase != GamePhase.LOBBY && !hideForSniperScope) {
      GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
      drawFirstPersonWeapon(aspect, flash)
    }
  }

  private fun drawHumanoidCharacter(e: EnemyState, enableShadow: Boolean) {
    // Ground blob shadow
    if (enableShadow && e.isAlive) {
      Matrix.setIdentityM(modelMatrix, 0)
      Matrix.translateM(modelMatrix, 0, e.position.x, e.position.y + 0.02f, e.position.z)
      Matrix.scaleM(modelMatrix, 0, 0.85f, 0.02f, 0.85f)
      drawSolidMesh(cylinderMesh, whiteTex, 0.03f, 0.04f, 0.05f, 0.55f, 0f, 1f, 1f)
    }

    val (pr, pg, pb) = e.id.primaryRgb
    val (ar, ag, ab) = e.id.accentRgb
    val flashMix = (e.hitFlashTimer / 0.16f).coerceIn(0f, 1f)
    val r = pr + (1f - pr) * flashMix
    val g = pg + (1f - pg) * flashMix
    val b = pb + (1f - pb) * flashMix

    val speed = sqrt(e.velocity.x * e.velocity.x + e.velocity.z * e.velocity.z)
    val swing = if (e.isAlive && speed > 0.4f) sin(e.animPhase) * 34f else 0f
    val bob = if (e.isAlive && speed > 0.4f) abs(sin(e.animPhase)) * 0.055f else 0f
    val collapseRot = if (!e.isAlive) (e.deathTimer * 88f).coerceAtMost(88f) else 0f
    val collapseDrop = if (!e.isAlive) -(e.deathTimer * 0.72f).coerceAtMost(0.72f) else 0f

    val root = FloatArray(16)
    Matrix.setIdentityM(root, 0)
    Matrix.translateM(root, 0, e.position.x, e.position.y + bob + collapseDrop, e.position.z)
    Matrix.rotateM(root, 0, e.yawDegrees, 0f, 1f, 0f)
    if (collapseRot > 0f) {
      Matrix.rotateM(root, 0, -collapseRot, 1f, 0f, 0f)
    }

    fun drawPart(
      ox: Float,
      oy: Float,
      oz: Float,
      sx: Float,
      sy: Float,
      sz: Float,
      cr: Float,
      cg: Float,
      cb: Float,
      rotX: Float = 0f,
      rotZ: Float = 0f,
      pivotOffsetY: Float = 0f,
      mesh: GpuMesh = cubeMesh,
    ) {
      System.arraycopy(root, 0, modelMatrix, 0, 16)
      Matrix.translateM(modelMatrix, 0, ox, oy, oz)
      if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
      if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
      if (pivotOffsetY != 0f) Matrix.translateM(modelMatrix, 0, 0f, pivotOffsetY, 0f)
      Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
      drawSolidMesh(mesh, whiteTex, cr, cg, cb, 1f, flashMix * 0.5f, 1f, 1f)
    }

    // Torso / Jacket
    drawPart(0f, 1.08f, 0f, 0.48f, 0.58f, 0.26f, r, g, b)
    // Tactical chest stripe / vest accent
    drawPart(0f, 1.12f, 0.01f, 0.44f, 0.24f, 0.28f, ar, ag, ab)
    // Pelvis
    drawPart(0f, 0.76f, 0f, 0.42f, 0.16f, 0.24f, 0.16f, 0.18f, 0.22f)
    // Neck & Head
    drawPart(0f, 1.41f, 0f, 0.14f, 0.10f, 0.14f, 0.85f, 0.67f, 0.54f, mesh = cylinderMesh)
    drawPart(0f, 1.57f, 0f, 0.25f, 0.27f, 0.25f, 0.88f, 0.70f, 0.56f, mesh = sphereMesh)
    // Hair / Tactical Beanie / Bandana
    drawPart(0f, 1.65f, -0.02f, 0.27f, 0.13f, 0.27f, r * 0.7f, g * 0.7f, b * 0.7f, mesh = sphereMesh)
    // Eyes (facing +Z local)
    drawPart(-0.055f, 1.58f, 0.115f, 0.035f, 0.03f, 0.03f, 0.1f, 0.1f, 0.12f)
    drawPart(0.055f, 1.58f, 0.115f, 0.035f, 0.03f, 0.03f, 0.1f, 0.1f, 0.12f)

    // Left & Right Arms pivoted at shoulder (y = 1.30)
    drawPart(-0.32f, 1.30f, 0f, 0.14f, 0.48f, 0.14f, r, g, b, rotX = swing * 0.9f, rotZ = 6f, pivotOffsetY = -0.24f)
    drawPart(-0.33f, 1.30f, 0f, 0.12f, 0.14f, 0.12f, 0.86f, 0.68f, 0.55f, rotX = swing * 0.9f, rotZ = 6f, pivotOffsetY = -0.53f)
    drawPart(0.32f, 1.30f, 0f, 0.14f, 0.48f, 0.14f, r, g, b, rotX = -swing * 0.9f, rotZ = -6f, pivotOffsetY = -0.24f)
    drawPart(0.33f, 1.30f, 0f, 0.12f, 0.14f, 0.12f, 0.86f, 0.68f, 0.55f, rotX = -swing * 0.9f, rotZ = -6f, pivotOffsetY = -0.53f)

    // Left & Right Legs + Boots pivoted at hip (y = 0.69)
    drawPart(-0.13f, 0.69f, 0f, 0.17f, 0.58f, 0.17f, ar * 0.65f + 0.12f, ag * 0.65f + 0.12f, ab * 0.65f + 0.14f, rotX = -swing, pivotOffsetY = -0.29f)
    drawPart(-0.13f, 0.69f, 0.03f, 0.18f, 0.14f, 0.24f, 0.12f, 0.12f, 0.14f, rotX = -swing, pivotOffsetY = -0.61f)
    drawPart(0.13f, 0.69f, 0f, 0.17f, 0.58f, 0.17f, ar * 0.65f + 0.12f, ag * 0.65f + 0.12f, ab * 0.65f + 0.14f, rotX = swing, pivotOffsetY = -0.29f)
    drawPart(0.13f, 0.69f, 0.03f, 0.18f, 0.14f, 0.24f, 0.12f, 0.12f, 0.14f, rotX = swing, pivotOffsetY = -0.61f)
  }

  private fun drawFirstPersonWeapon(aspect: Float, flash: Float) {
    Matrix.perspectiveM(vmProjMatrix, 0, 58f, aspect, 0.03f, 15f)
    // View matrix = identity (camera space!)
    Matrix.setIdentityM(viewMatrix, 0)
    System.arraycopy(vmProjMatrix, 0, vpMatrix, 0, 16)

    val slot = simulation.weaponSlots.getOrNull(simulation.activeWeapon.slotIndex)
    val recoil = slot?.recoilKick ?: 0f
    val reloadDip =
      if (slot?.isReloading == true) {
        sin(slot.reloadProgress * Math.PI).toFloat() * 0.28f
      } else 0f
    val swayX = sin(simulation.walkBobPhase * 0.5f) * (if (simulation.isAds) 0.004f else 0.015f)
    val swayY = abs(cos(simulation.walkBobPhase * 0.5f)) * (if (simulation.isAds) 0.003f else 0.014f)
    val sprintTilt = if (simulation.isSprinting) -22f else 0f

    val base = FloatArray(16)
    Matrix.setIdentityM(base, 0)
    val adsX = if (simulation.isAds) 0f else 0.24f
    val adsY = if (simulation.isAds) -0.135f else -0.22f
    val adsZ = if (simulation.isAds) -0.34f else -0.45f

    Matrix.translateM(base, 0, adsX + swayX, adsY - swayY - reloadDip, adsZ + recoil * 0.075f)
    Matrix.rotateM(base, 0, sprintTilt + recoil * 7.5f, 1f, 0f, 0f)
    if (simulation.isSprinting) {
      Matrix.rotateM(base, 0, 26f, 0f, 1f, 0f)
    }

    fun vmBox(ox: Float, oy: Float, oz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float, emissive: Float = 0f, mesh: GpuMesh = cubeMesh, rotX: Float = 0f) {
      System.arraycopy(base, 0, modelMatrix, 0, 16)
      Matrix.translateM(modelMatrix, 0, ox, oy, oz)
      if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
      Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
      drawSolidMesh(mesh, whiteTex, r, g, b, 1f, emissive, 1f, 1f)
    }

    when (simulation.activeWeapon) {
      WeaponType.M416 -> {
        // Receiver & Upper
        vmBox(0f, 0f, 0f, 0.068f, 0.09f, 0.36f, 0.20f, 0.22f, 0.25f)
        // Handguard
        vmBox(0f, 0.01f, -0.27f, 0.062f, 0.072f, 0.22f, 0.16f, 0.18f, 0.20f)
        // Barrel + Flash Hider
        vmBox(0f, 0.015f, -0.46f, 0.024f, 0.024f, 0.22f, 0.11f, 0.12f, 0.14f, rotX = 90f, mesh = cylinderMesh)
        // Curved Magazine
        vmBox(0f, -0.10f, -0.06f, 0.042f, 0.16f, 0.072f, 0.28f, 0.26f, 0.22f, rotX = -12f)
        // Grip & Stock
        vmBox(0f, -0.09f, 0.11f, 0.044f, 0.12f, 0.055f, 0.14f, 0.15f, 0.17f, rotX = 18f)
        vmBox(0f, -0.01f, 0.25f, 0.055f, 0.10f, 0.18f, 0.18f, 0.19f, 0.21f)
        // Holographic Sight Frame + Glowing Amber Dot
        vmBox(0f, 0.072f, -0.02f, 0.058f, 0.055f, 0.085f, 0.12f, 0.13f, 0.15f)
        vmBox(0f, 0.075f, -0.02f, 0.014f, 0.014f, 0.014f, 1.0f, 0.32f, 0.18f, emissive = 1.0f, mesh = sphereMesh)
        if (flash > 0.05f) {
          vmBox(0f, 0.02f, -0.60f, 0.16f * flash, 0.16f * flash, 0.16f * flash, 1.0f, 0.78f, 0.22f, emissive = 1.0f, mesh = sphereMesh)
        }
      }

      WeaponType.KAR98K -> {
        val boltKick = sin((slot?.boltCycleProgress ?: 0f) * Math.PI).toFloat() * 0.08f
        // Walnut Wood Stock & Forend
        vmBox(0f, -0.015f, 0.02f, 0.058f, 0.082f, 0.56f, 0.44f, 0.26f, 0.13f)
        // Steel Receiver + Bolt Handle
        vmBox(0f, 0.028f, 0.02f, 0.052f, 0.052f, 0.24f, 0.24f, 0.26f, 0.28f)
        vmBox(0.045f, 0.032f, 0.05f + boltKick, 0.055f, 0.018f, 0.022f, 0.70f, 0.72f, 0.75f)
        // Long Rifle Barrel
        vmBox(0f, 0.028f, -0.44f, 0.022f, 0.022f, 0.44f, 0.15f, 0.16f, 0.18f, rotX = 90f, mesh = cylinderMesh)
        // 6x Sniper Scope Tube & Lens
        vmBox(0f, 0.082f, -0.02f, 0.044f, 0.044f, 0.30f, 0.12f, 0.13f, 0.15f, rotX = 90f, mesh = cylinderMesh)
        vmBox(0f, 0.082f, -0.16f, 0.054f, 0.054f, 0.06f, 0.14f, 0.36f, 0.62f, emissive = 0.35f, rotX = 90f, mesh = cylinderMesh)
        if (flash > 0.05f) {
          vmBox(0f, 0.03f, -0.68f, 0.22f * flash, 0.22f * flash, 0.22f * flash, 1.0f, 0.85f, 0.35f, emissive = 1.0f, mesh = sphereMesh)
        }
      }

      WeaponType.P1911 -> {
        val slideKick = recoil * 0.055f
        // Lower Frame & Grip
        vmBox(0f, -0.02f, 0.02f, 0.044f, 0.045f, 0.22f, 0.18f, 0.20f, 0.22f)
        vmBox(0f, -0.09f, 0.08f, 0.042f, 0.12f, 0.06f, 0.24f, 0.16f, 0.11f, rotX = 16f)
        // Brushed Steel Slide
        vmBox(0f, 0.022f, 0.02f + slideKick, 0.046f, 0.048f, 0.23f, 0.38f, 0.40f, 0.44f)
        // Front Sight Dot
        vmBox(0f, 0.052f, -0.08f + slideKick, 0.01f, 0.012f, 0.012f, 0.95f, 0.95f, 0.95f, emissive = 0.6f)
        if (flash > 0.05f) {
          vmBox(0f, 0.02f, -0.15f, 0.12f * flash, 0.12f * flash, 0.12f * flash, 1.0f, 0.78f, 0.24f, emissive = 1.0f, mesh = sphereMesh)
        }
      }

      WeaponType.M67_FRAG -> {
        // Olive-Drab Segmented Frag Body + Spoon + Pin Ring
        vmBox(0f, 0f, 0f, 0.12f, 0.14f, 0.12f, 0.26f, 0.36f, 0.20f, mesh = sphereMesh)
        vmBox(0f, 0.07f, 0f, 0.04f, 0.04f, 0.04f, 0.48f, 0.50f, 0.52f)
        vmBox(0.03f, 0.08f, 0f, 0.035f, 0.035f, 0.01f, 0.85f, 0.85f, 0.88f, emissive = 0.2f)
      }
    }
  }

  private fun drawCubeBox(
    cx: Float,
    cy: Float,
    cz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    mat: MaterialKind,
    r: Float,
    g: Float,
    b: Float,
    uvX: Float = 1f,
    uvY: Float = 1f,
    emissive: Float = 0f,
    rotY: Float = 0f,
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, cx, cy, cz)
    if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    val texId = textures[mat] ?: whiteTex
    drawSolidMesh(cubeMesh, texId, r, g, b, 1f, emissive, uvX, uvY)
  }

  private fun drawSphereObj(
    cx: Float,
    cy: Float,
    cz: Float,
    radius: Float,
    r: Float,
    g: Float,
    b: Float,
    emissive: Float,
    alpha: Float = 1f,
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, cx, cy, cz)
    val d = radius * 2f
    Matrix.scaleM(modelMatrix, 0, d, d, d)
    drawSolidMesh(sphereMesh, whiteTex, r, g, b, alpha, emissive, 1f, 1f)
  }

  private fun drawWorldMesh(
    mesh: GpuMesh,
    mat: MaterialKind,
    r: Float,
    g: Float,
    b: Float,
    a: Float,
    uvX: Float,
    uvY: Float,
    emissive: Float,
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    val texId = textures[mat] ?: whiteTex
    drawSolidMesh(mesh, texId, r, g, b, a, emissive, uvX, uvY)
  }

  private fun drawSolidMesh(
    mesh: GpuMesh,
    texId: Int,
    r: Float,
    g: Float,
    b: Float,
    a: Float,
    emissive: Float,
    uvX: Float,
    uvY: Float,
  ) {
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
    GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES20.glUniform4f(uTint, r, g, b, a)
    GLES20.glUniform2f(uUvScale, uvX, uvY)
    GLES20.glUniform1f(uEmissive, emissive)

    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
    GLES20.glUniform1i(uTex, 0)

    mesh.draw(aPos, aNormal, aUv)
  }

  private fun buildShaderProgram(): Int {
    val vsCode = """
      uniform mat4 uMvp;
      uniform mat4 uModel;
      uniform vec2 uUvScale;
      attribute vec3 aPos;
      attribute vec3 aNormal;
      attribute vec2 aUv;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      varying vec2 vUv;
      void main() {
        vec4 wp = uModel * vec4(aPos, 1.0);
        vWorldPos = wp.xyz;
        vWorldNormal = normalize(mat3(uModel) * aNormal);
        vUv = aUv * uUvScale;
        gl_Position = uMvp * vec4(aPos, 1.0);
      }
    """.trimIndent()

    val fsCode = """
      precision mediump float;
      uniform sampler2D uTex;
      uniform vec4 uTint;
      uniform float uEmissive;
      uniform vec3 uCamPos;
      uniform float uFogDensity;
      uniform float uEnableSpecular;
      uniform vec3 uMuzzleLightPos;
      uniform float uMuzzleLightIntensity;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      varying vec2 vUv;

      void main() {
        vec4 texColor = texture2D(uTex, vUv) * uTint;
        if (texColor.a < 0.02) discard;

        vec3 N = normalize(vWorldNormal);
        vec3 sunDir = normalize(vec3(0.32, 0.88, 0.35));
        float ndotl = max(dot(N, sunDir), 0.0);

        // Overhead warm industrial light + cool warehouse ambient bounce
        vec3 ambient = vec3(0.28, 0.31, 0.36);
        vec3 diffuse = vec3(0.86, 0.82, 0.74) * ndotl;

        // Secondary fill light from warehouse bay skylights
        vec3 fillDir = normalize(vec3(-0.4, 0.65, -0.5));
        float fill = max(dot(N, fillDir), 0.0) * 0.28;
        diffuse += vec3(0.45, 0.56, 0.72) * fill;

        // Dynamic muzzle flash point light
        if (uMuzzleLightIntensity > 0.01) {
          vec3 toLight = uMuzzleLightPos - vWorldPos;
          float d2 = dot(toLight, toLight) + 0.5;
          float atten = uMuzzleLightIntensity / d2;
          float mDiff = max(dot(N, normalize(toLight)), 0.0);
          diffuse += vec3(1.0, 0.72, 0.25) * mDiff * atten * 2.2;
        }

        vec3 lit = texColor.rgb * (ambient + diffuse);

        if (uEnableSpecular > 0.5) {
          vec3 V = normalize(uCamPos - vWorldPos);
          vec3 H = normalize(sunDir + V);
          float spec = pow(max(dot(N, H), 0.0), 24.0) * 0.22;
          lit += vec3(0.95, 0.90, 0.80) * spec;
        }

        // Emissive override (lamps, muzzle flash, holo dot, tracers)
        lit = mix(lit, texColor.rgb * 1.25, clamp(uEmissive, 0.0, 1.0));

        // Atmospheric warehouse distance fog
        float dist = length(uCamPos - vWorldPos);
        float fogFactor = 1.0 - exp(-pow(dist * uFogDensity, 1.55));
        fogFactor = clamp(fogFactor, 0.0, 0.92);
        vec3 fogColor = vec3(0.09, 0.11, 0.15);
        vec3 finalRgb = mix(lit, fogColor, fogFactor * (1.0 - uEmissive * 0.8));

        gl_FragColor = vec4(finalRgb, texColor.a);
      }
    """.trimIndent()

    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    return prog
  }

  private fun compileShader(type: Int, code: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, code)
    GLES20.glCompileShader(shader)
    return shader
  }
}
