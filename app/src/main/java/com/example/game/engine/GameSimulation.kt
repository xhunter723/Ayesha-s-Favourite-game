package com.example.game.engine

import com.example.game.audio.NoOpSoundDispatcher
import com.example.game.audio.SoundDispatcher
import com.example.game.audio.SoundEffect
import com.example.game.model.BulletTracer
import com.example.game.model.DamageNumber
import com.example.game.model.EnemyId
import com.example.game.model.EnemyState
import com.example.game.model.GamePhase
import com.example.game.model.GraphicsQuality
import com.example.game.model.GrenadeEntity
import com.example.game.model.HitMarkerType
import com.example.game.model.HudSnapshot
import com.example.game.model.KillFeedEntry
import com.example.game.model.Particle
import com.example.game.model.ShellCasing
import com.example.game.model.SupplyPickup
import com.example.game.model.Vec3
import com.example.game.model.WeaponSlotState
import com.example.game.model.WeaponType
import com.example.game.world.WarehouseMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameSimulation(
  val map: WarehouseMap = WarehouseMap(),
  private val sound: SoundDispatcher = NoOpSoundDispatcher,
) {
  companion object {
    const val MATCH_DURATION_SEC = 300f
    const val STAND_EYE_HEIGHT = 1.72f
    const val CROUCH_EYE_HEIGHT = 1.05f
    const val PLAYER_RADIUS = 0.42f
    const val GRAVITY = -21.0f
    const val JUMP_VELOCITY = 7.35f
    const val BASE_FOV = 72f
  }

  // Match & Settings
  @Volatile var phase: GamePhase = GamePhase.LOBBY
  @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED
  @Volatile var touchSensitivity: Float = 1.0f
  var bestScore: Int = 0

  // Player state (Ayesha)
  var playerPos = Vec3(0f, 0f, 30f) // South spawn facing North (-Z)
  var playerVel = Vec3()
  var yawDegrees = 180f // 180° looks along -Z
  var pitchDegrees = 0f
  var currentEyeHeight = STAND_EYE_HEIGHT
  var currentFov = BASE_FOV
  var isGrounded = true
  var isCrouching = false
  var isSprinting = false
  var isAds = false
  var walkBobPhase = 0f
  var footstepAccum = 0f

  var health = 100
  var armor = 100
  var stamina = 100f

  // Camera recoil & shake
  var recoilPitchOffset = 0f
  var recoilYawOffset = 0f
  var screenShake = 0f
  var muzzleFlashTimer = 0f
  var damageFlashAlpha = 0f
  private var bannerText: String? = null
  private var bannerTimer = 0f

  // Match stats
  var score = 0
  var totalKills = 0
  var headshots = 0
  var shotsFired = 0
  var shotsHit = 0
  var mateenKills = 0
  var nidaKills = 0
  var matchTimeRemaining = MATCH_DURATION_SEC

  // Weapons
  var activeWeapon = WeaponType.M416
  val weaponSlots = mutableListOf<WeaponSlotState>()

  // Input flags (updated from UI / touch / keyboard thread-safely)
  @Volatile var moveForward = 0f // -1..1
  @Volatile var moveRight = 0f // -1..1
  @Volatile var sprintHeld = false
  @Volatile var fireHeld = false
  private var fireTriggeredOnce = false
  private var pendingJump = false

  // Entities
  val enemies = mutableListOf<EnemyState>()
  val grenades = mutableListOf<GrenadeEntity>()
  val tracers = mutableListOf<BulletTracer>()
  val casings = mutableListOf<ShellCasing>()
  val particles = mutableListOf<Particle>()
  val damageNumbers = mutableListOf<DamageNumber>()
  val killFeed = mutableListOf<KillFeedEntry>()
  val pickups = mutableListOf<SupplyPickup>()

  // Hit marker
  private var hitMarkerType = HitMarkerType.NONE
  private var hitMarkerTimer = 0f
  private var nextEntityId = 1L
  private var grenadeSeq = 1
  private val rng = Random(System.currentTimeMillis())

  // Latest view-projection matrix for 3D->2D damage number projection
  private val viewProjMatrix = FloatArray(16)
  @Volatile private var hasViewProj = false

  // Input mutex for look deltas
  private var pendingLookYaw = 0f
  private var pendingLookPitch = 0f
  private val lookLock = Any()

  @Volatile var currentFps = 60

  init {
    resetMatch(startPlaying = false)
  }

  fun resetMatch(startPlaying: Boolean) {
    playerPos = Vec3(0f, 0f, 30f)
    playerVel = Vec3()
    yawDegrees = 180f
    pitchDegrees = -2f
    currentEyeHeight = STAND_EYE_HEIGHT
    currentFov = BASE_FOV
    isGrounded = true
    isCrouching = false
    isSprinting = false
    isAds = false
    walkBobPhase = 0f
    footstepAccum = 0f

    health = 100
    armor = 100
    stamina = 100f
    recoilPitchOffset = 0f
    recoilYawOffset = 0f
    screenShake = 0f
    muzzleFlashTimer = 0f
    damageFlashAlpha = 0f
    bannerText = "MATCH STARTED — ELIMINATE MATEEN & NIDA"
    bannerTimer = 3.2f

    score = 0
    totalKills = 0
    headshots = 0
    shotsFired = 0
    shotsHit = 0
    mateenKills = 0
    nidaKills = 0
    matchTimeRemaining = MATCH_DURATION_SEC

    activeWeapon = WeaponType.M416
    weaponSlots.clear()
    for (w in WeaponType.entries) {
      weaponSlots += WeaponSlotState(
        type = w,
        magAmmo = w.magCapacity,
        reserveAmmo = w.initialReserve,
      )
    }

    enemies.clear()
    enemies += EnemyState(
      id = EnemyId.MATEEN,
      position = Vec3(-12f, 0f, -26f),
      yawDegrees = 10f,
      waypointIndex = 1,
    )
    enemies += EnemyState(
      id = EnemyId.NIDA,
      position = Vec3(12f, 0f, -26f),
      yawDegrees = -10f,
      waypointIndex = 2,
    )

    grenades.clear()
    tracers.clear()
    casings.clear()
    particles.clear()
    damageNumbers.clear()
    killFeed.clear()
    pickups.clear()
    map.supplyLocations.forEachIndexed { idx, loc ->
      pickups += SupplyPickup(id = idx, position = loc, active = true, bobPhase = idx * 1.4f)
    }

    hitMarkerType = HitMarkerType.NONE
    hitMarkerTimer = 0f
    fireHeld = false
    fireTriggeredOnce = false
    pendingJump = false

    phase = if (startPlaying) GamePhase.PLAYING else GamePhase.LOBBY
  }

  fun addLookDelta(deltaYawDeg: Float, deltaPitchDeg: Float) {
    synchronized(lookLock) {
      val adsScale = if (isAds && activeWeapon == WeaponType.KAR98K) 0.35f else if (isAds) 0.68f else 1.0f
      pendingLookYaw += deltaYawDeg * touchSensitivity * adsScale
      pendingLookPitch += deltaPitchDeg * touchSensitivity * adsScale
    }
  }

  fun triggerJump() {
    pendingJump = true
  }

  fun toggleCrouch() {
    isCrouching = !isCrouching
    if (isCrouching) sprintHeld = false
  }

  fun toggleAds() {
    if (activeWeapon == WeaponType.M67_FRAG) {
      isAds = false
      return
    }
    isAds = !isAds
    if (isAds) sprintHeld = false
  }

  fun applyAdsEnabled(enabled: Boolean) {
    isAds = if (activeWeapon == WeaponType.M67_FRAG) false else enabled
    if (isAds) sprintHeld = false
  }

  fun toggleSprint() {
    sprintHeld = !sprintHeld
    if (sprintHeld) {
      isCrouching = false
      isAds = false
    }
  }

  fun selectWeapon(weapon: WeaponType) {
    if (activeWeapon == weapon) return
    // Cancel active reload on old weapon
    val oldIdx = activeWeapon.slotIndex
    if (oldIdx in weaponSlots.indices && weaponSlots[oldIdx].isReloading) {
      weaponSlots[oldIdx] = weaponSlots[oldIdx].copy(isReloading = false, reloadProgress = 0f)
    }
    activeWeapon = weapon
    if (weapon == WeaponType.M67_FRAG) isAds = false
    sound.play(SoundEffect.RELOAD, 0.35f)
  }

  fun triggerSingleFire() {
    fireTriggeredOnce = true
  }

  fun triggerReload() {
    val idx = activeWeapon.slotIndex
    val slot = weaponSlots.getOrNull(idx) ?: return
    if (activeWeapon == WeaponType.M67_FRAG) return
    if (slot.isReloading || slot.magAmmo >= activeWeapon.magCapacity || slot.reserveAmmo <= 0) return
    weaponSlots[idx] = slot.copy(isReloading = true, reloadProgress = 0f)
    isAds = false
    sound.play(SoundEffect.RELOAD, 0.75f)
  }

  fun quickThrowGrenade() {
    val fragIdx = WeaponType.M67_FRAG.slotIndex
    val fragSlot = weaponSlots.getOrNull(fragIdx) ?: return
    if (fragSlot.magAmmo <= 0) {
      bannerText = "NO FRAG GRENADES LEFT"
      bannerTimer = 1.5f
      sound.play(SoundEffect.EMPTY_CLICK, 0.6f)
      return
    }
    throwFragGrenade()
  }

  fun updateViewProjMatrix(vp: FloatArray) {
    if (vp.size >= 16) {
      System.arraycopy(vp, 0, viewProjMatrix, 0, 16)
      hasViewProj = true
    }
  }

  fun step(rawDt: Float) {
    if (phase != GamePhase.PLAYING) return
    val dt = rawDt.coerceIn(0.001f, 0.05f)

    // Match timer
    matchTimeRemaining = (matchTimeRemaining - dt).coerceAtLeast(0f)
    if (matchTimeRemaining <= 0f) {
      phase = GamePhase.MATCH_OVER
      if (score > bestScore) bestScore = score
      return
    }

    // Apply look deltas
    synchronized(lookLock) {
      yawDegrees = (yawDegrees + pendingLookYaw) % 360f
      pitchDegrees = (pitchDegrees + pendingLookPitch).coerceIn(-82f, 82f)
      pendingLookYaw = 0f
      pendingLookPitch = 0f
    }

    // Smooth recoil recovery
    val recDecay = exp(-dt * 9.5f)
    recoilPitchOffset *= recDecay
    recoilYawOffset *= recDecay
    screenShake = (screenShake - dt * 2.5f).coerceAtLeast(0f)
    muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
    damageFlashAlpha = (damageFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
    if (bannerTimer > 0f) {
      bannerTimer -= dt
      if (bannerTimer <= 0f) bannerText = null
    }

    stepPlayerMovement(dt)
    stepWeapons(dt)
    stepEnemies(dt)
    stepGrenades(dt)
    stepPickups(dt)
    stepEffects(dt)
  }

  private fun exp(x: Float): Float = kotlin.math.exp(x.toDouble()).toFloat()

  private fun stepPlayerMovement(dt: Float) {
    val rad = Math.toRadians(yawDegrees.toDouble()).toFloat()
    val forwardX = sin(rad)
    val forwardZ = cos(rad)
    val rightX = -cos(rad)
    val rightZ = sin(rad)

    var wishX = forwardX * moveForward + rightX * moveRight
    var wishZ = forwardZ * moveForward + rightZ * moveRight
    val wishLen = sqrt(wishX * wishX + wishZ * wishZ)
    if (wishLen > 1f) {
      wishX /= wishLen
      wishZ /= wishLen
    }

    val isMoving = wishLen > 0.08f
    val wantsSprint = sprintHeld && isMoving && moveForward > 0.2f && !isCrouching && !isAds
    if (wantsSprint && stamina > 2f) {
      isSprinting = true
      stamina = (stamina - 22f * dt).coerceAtLeast(0f)
      if (stamina <= 0.5f) sprintHeld = false
    } else {
      isSprinting = false
      val regenRate = if (isMoving) 12f else 22f
      stamina = (stamina + regenRate * dt).coerceAtMost(100f)
    }

    val baseSpeed =
      when {
        isCrouching -> 3.25f
        isSprinting -> 8.55f
        else -> 5.65f
      }
    val adsMult = if (isAds) 0.62f else 1.0f
    val speed = baseSpeed * activeWeapon.moveSpeedMultiplier * adsMult

    val targetVx = wishX * speed
    val targetVz = wishZ * speed
    val accel = if (isGrounded) 14f else 4.5f
    val vx = playerVel.x + (targetVx - playerVel.x) * (accel * dt).coerceAtMost(1f)
    val vz = playerVel.z + (targetVz - playerVel.z) * (accel * dt).coerceAtMost(1f)

    var vy = playerVel.y
    if (pendingJump) {
      pendingJump = false
      if (isGrounded) {
        if (isCrouching) isCrouching = false
        vy = JUMP_VELOCITY
        isGrounded = false
        sound.play(SoundEffect.FOOTSTEP, 0.55f)
      }
    }
    vy += GRAVITY * dt

    val bodyHeight = if (isCrouching) 1.25f else 1.85f
    val (nextPos, groundedNow) =
      map.resolveCharacterMovement(
        pos = playerPos,
        vel = Vec3(vx, vy, vz),
        dt = dt,
        radius = PLAYER_RADIUS,
        height = bodyHeight,
      )

    if (groundedNow && !isGrounded && vy < -4f) {
      sound.play(SoundEffect.FOOTSTEP, 0.65f)
    }

    playerPos = nextPos
    playerVel = Vec3(vx, if (groundedNow && vy < 0f) 0f else vy, vz)
    isGrounded = groundedNow

    // Smooth eye height & FOV interpolation
    val targetEye = if (isCrouching) CROUCH_EYE_HEIGHT else STAND_EYE_HEIGHT
    currentEyeHeight += (targetEye - currentEyeHeight) * (12f * dt).coerceAtMost(1f)

    val targetFov = if (isAds) activeWeapon.adsFovDegrees else BASE_FOV
    currentFov += (targetFov - currentFov) * (14f * dt).coerceAtMost(1f)

    // Walk bob & footsteps
    val horizSpeed = sqrt(vx * vx + vz * vz)
    if (isGrounded && horizSpeed > 0.6f) {
      walkBobPhase += dt * horizSpeed * 1.95f
      footstepAccum += dt * horizSpeed
      val stepThreshold = if (isSprinting) 2.55f else 2.25f
      if (footstepAccum >= stepThreshold) {
        footstepAccum = 0f
        sound.play(SoundEffect.FOOTSTEP, if (isCrouching) 0.22f else 0.45f)
      }
    } else {
      walkBobPhase += dt * 1.2f
    }
  }

  private fun stepWeapons(dt: Float) {
    for (i in weaponSlots.indices) {
      val s = weaponSlots[i]
      val newCooldown = (s.fireCooldown - dt).coerceAtLeast(0f)
      val newRecoil = (s.recoilKick - dt * 5.2f).coerceAtLeast(0f)
      val newBolt =
        if (s.boltCycleProgress > 0f) {
          val next = s.boltCycleProgress + dt / 0.85f
          if (next >= 1f) 0f else next
        } else 0f

      var updated = s.copy(fireCooldown = newCooldown, recoilKick = newRecoil, boltCycleProgress = newBolt)
      if (updated.isReloading) {
        val dur = updated.type.reloadDurationSec.coerceAtLeast(0.1f)
        val prog = updated.reloadProgress + dt / dur
        if (prog >= 1f) {
          val needed = updated.type.magCapacity - updated.magAmmo
          val transfer = needed.coerceAtMost(updated.reserveAmmo)
          updated =
            updated.copy(
              magAmmo = updated.magAmmo + transfer,
              reserveAmmo = updated.reserveAmmo - transfer,
              isReloading = false,
              reloadProgress = 0f,
            )
        } else {
          updated = updated.copy(reloadProgress = prog)
        }
      }
      weaponSlots[i] = updated
    }

    val idx = activeWeapon.slotIndex
    val activeSlot = weaponSlots.getOrNull(idx) ?: return

    val wantsFire =
      if (activeWeapon.isAutomatic) {
        fireHeld || fireTriggeredOnce
      } else {
        fireTriggeredOnce
      }
    fireTriggeredOnce = false

    if (wantsFire && !activeSlot.isReloading && activeSlot.fireCooldown <= 0f) {
      if (activeWeapon == WeaponType.M67_FRAG) {
        if (activeSlot.magAmmo > 0) {
          throwFragGrenade()
        } else {
          sound.play(SoundEffect.EMPTY_CLICK, 0.5f)
        }
      } else if (activeSlot.magAmmo > 0) {
        fireBulletWeapon(idx, activeSlot)
      } else {
        sound.play(SoundEffect.EMPTY_CLICK, 0.5f)
        triggerReload()
      }
    }
  }

  private fun fireBulletWeapon(slotIdx: Int, slot: WeaponSlotState) {
    val w = slot.type
    val newMag = slot.magAmmo - 1
    weaponSlots[slotIdx] =
      slot.copy(
        magAmmo = newMag,
        fireCooldown = w.fireIntervalSec,
        recoilKick = 1.0f,
        boltCycleProgress = if (w == WeaponType.KAR98K && newMag > 0) 0.01f else 0f,
      )

    if (w == WeaponType.KAR98K) {
      sound.play(SoundEffect.KAR98K_FIRE, 1.0f)
      if (newMag > 0) sound.play(SoundEffect.KAR98K_BOLT, 0.55f)
    } else if (w == WeaponType.M416) {
      sound.play(SoundEffect.M416_FIRE, 0.9f)
    } else {
      sound.play(SoundEffect.P1911_FIRE, 0.85f)
    }

    shotsFired++
    muzzleFlashTimer = 0.065f

    // Compute camera eye & aim ray BEFORE applying recoil kick
    val eye = getEyePosition()
    val baseDir = getLookDirection()

    // Apply camera recoil kick after shot leaves barrel
    val adsMult = if (isAds) 0.65f else 1.0f
    recoilPitchOffset = (recoilPitchOffset + w.recoilPitch * adsMult).coerceAtMost(9f)
    recoilYawOffset += (rng.nextFloat() * 2f - 1f) * w.recoilYaw * adsMult
    val horizSpeed = sqrt(playerVel.x * playerVel.x + playerVel.z * playerVel.z)
    val moveSpread = horizSpeed * 0.0022f
    val crouchMult = if (isCrouching) 0.72f else 1.0f
    val spread = ((if (isAds) w.adsSpread else w.baseSpread) + moveSpread) * crouchMult

    val dir =
      Vec3(
        baseDir.x + (rng.nextFloat() * 2f - 1f) * spread,
        baseDir.y + (rng.nextFloat() * 2f - 1f) * spread,
        baseDir.z + (rng.nextFloat() * 2f - 1f) * spread,
      ).normalized()

    val hit = map.raycastShot(eye, dir, enemies)

    // Visual muzzle origin slightly forward-right-down of eye
    val right = Vec3(-cos(Math.toRadians(yawDegrees.toDouble()).toFloat()), 0f, sin(Math.toRadians(yawDegrees.toDouble()).toFloat()))
    val muzzleWorld = eye + baseDir * 0.75f + right * 0.18f + Vec3(0f, -0.14f, 0f)
    tracers += BulletTracer(muzzleWorld, hit.point, life = 0.09f, maxLife = 0.09f, isSniper = (w == WeaponType.KAR98K))

    // Shell casing ejection (skip Kar98k immediate or keep subtle)
    if (casings.size < 24) {
      casings += ShellCasing(
        position = muzzleWorld - baseDir * 0.25f,
        velocity = right * (1.8f + rng.nextFloat()) + Vec3(0f, 1.6f + rng.nextFloat(), 0f),
        rotDeg = rng.nextFloat() * 360f,
        life = 1.1f,
      )
    }

    if (hit.enemyId != null) {
      shotsHit++
      val dmg = if (hit.isHeadshot) w.headDamage else w.bodyDamage
      applyDamageToEnemy(hit.enemyId, dmg, hit.isHeadshot, w.displayName, hit.point)
    } else if (hit.hit) {
      // Concrete/metal spark particles
      spawnImpactParticles(hit.point, hit.normal, isBlood = false, count = if (graphicsQuality == GraphicsQuality.ULTRA_SMOOTH) 3 else 6)
    }

    if (newMag == 0 && slot.reserveAmmo > 0) {
      triggerReload()
    }
  }

  private fun throwFragGrenade() {
    val fragIdx = WeaponType.M67_FRAG.slotIndex
    val fragSlot = weaponSlots[fragIdx]
    if (fragSlot.magAmmo <= 0) return

    weaponSlots[fragIdx] = fragSlot.copy(magAmmo = fragSlot.magAmmo - 1, fireCooldown = 0.9f, recoilKick = 0.7f)
    sound.play(SoundEffect.GRENADE_THROW, 0.9f)

    val eye = getEyePosition()
    val dir = getLookDirection()
    val spawnPos = eye + dir * 0.65f
    val throwSpeed = 18.5f
    val vel = dir * throwSpeed + Vec3(0f, 3.8f, 0f)

    grenades += GrenadeEntity(
      id = grenadeSeq++,
      position = spawnPos,
      velocity = vel,
      fuseRemaining = 2.2f,
    )

    // If out of grenades and currently holding Frag, switch back to M416 automatically
    if (fragSlot.magAmmo - 1 <= 0 && activeWeapon == WeaponType.M67_FRAG) {
      activeWeapon = WeaponType.M416
    }
  }

  private fun stepGrenades(dt: Float) {
    val iter = grenades.iterator()
    while (iter.hasNext()) {
      val g = iter.next()
      val nextFuse = g.fuseRemaining - dt
      if (nextFuse <= 0f) {
        detonateGrenade(g.position)
        iter.remove()
        continue
      }

      var vx = g.velocity.x
      var vy = g.velocity.y + GRAVITY * dt
      var vz = g.velocity.z

      val nextPos = g.position + Vec3(vx * dt, vy * dt, vz * dt)
      var px = nextPos.x
      var py = nextPos.y
      var pz = nextPos.z
      var bounced = false

      // Floor bounce
      val floorY = map.supportHeightAt(px, pz, py + 0.1f, 0.14f)
      if (py <= floorY + 0.12f && vy < 0f) {
        py = floorY + 0.12f
        vy = -vy * 0.48f
        vx *= 0.72f
        vz *= 0.72f
        if (abs(vy) > 1.2f) bounced = true
      }

      // Arena wall bounce
      if (px < -WarehouseMap.HALF_W + 0.2f || px > WarehouseMap.HALF_W - 0.2f) {
        px = px.coerceIn(-WarehouseMap.HALF_W + 0.2f, WarehouseMap.HALF_W - 0.2f)
        vx = -vx * 0.55f
        bounced = true
      }
      if (pz < -WarehouseMap.HALF_L + 0.2f || pz > WarehouseMap.HALF_L - 0.2f) {
        pz = pz.coerceIn(-WarehouseMap.HALF_L + 0.2f, WarehouseMap.HALF_L - 0.2f)
        vz = -vz * 0.55f
        bounced = true
      }

      // Box obstacle bounce
      for (box in map.boxes) {
        if (!box.blocksBullets) continue
        if (px in (box.minX - 0.12f)..(box.maxX + 0.12f) &&
          py in (box.minY - 0.12f)..(box.maxY + 0.12f) &&
          pz in (box.minZ - 0.12f)..(box.maxZ + 0.12f)
        ) {
          val dxMin = abs(px - box.minX)
          val dxMax = abs(box.maxX - px)
          val dyMax = abs(box.maxY - py)
          val dzMin = abs(pz - box.minZ)
          val dzMax = abs(box.maxZ - pz)
          val m = minOf(dxMin, dxMax, dyMax, dzMin, dzMax)
          when (m) {
            dyMax -> {
              py = box.maxY + 0.12f
              vy = -vy * 0.45f
              vx *= 0.75f
              vz *= 0.75f
            }
            dxMin -> { px = box.minX - 0.13f; vx = -vx * 0.5f }
            dxMax -> { px = box.maxX + 0.13f; vx = -vx * 0.5f }
            dzMin -> { pz = box.minZ - 0.13f; vz = -vz * 0.5f }
            else -> { pz = box.maxZ + 0.13f; vz = -vz * 0.5f }
          }
          bounced = true
        }
      }

      if (bounced) sound.play(SoundEffect.GRENADE_BOUNCE, 0.5f)

      val idx = grenades.indexOf(g)
      if (idx >= 0) {
        grenades[idx] = g.copy(
          position = Vec3(px, py, pz),
          velocity = Vec3(vx, vy, vz),
          fuseRemaining = nextFuse,
          rotationDeg = g.rotationDeg + 260f * dt,
        )
      }
    }
  }

  private fun detonateGrenade(center: Vec3) {
    sound.play(SoundEffect.EXPLOSION, 1.0f)
    screenShake = (screenShake + 0.95f).coerceAtMost(1.2f)

    // Spawn dramatic fireball + smoke + sparks
    val maxP = graphicsQuality.maxParticles
    val burst = (maxP / 2).coerceIn(16, 48)
    for (i in 0 until burst) {
      val theta = rng.nextFloat() * 2f * PI.toFloat()
      val phi = rng.nextFloat() * PI.toFloat() * 0.75f
      val speed = 4f + rng.nextFloat() * 14f
      val vx = cos(theta) * sin(phi) * speed
      val vy = cos(phi) * speed + 2f
      val vz = sin(theta) * sin(phi) * speed
      val isFire = i % 3 != 0
      particles += Particle(
        position = center + Vec3(0f, 0.25f, 0f),
        velocity = Vec3(vx, vy, vz),
        r = if (isFire) 1.0f else 0.28f,
        g = if (isFire) (0.35f + rng.nextFloat() * 0.45f) else 0.28f,
        b = if (isFire) 0.08f else 0.28f,
        size = if (isFire) 0.32f else 0.48f,
        life = 0.45f + rng.nextFloat() * 0.45f,
        maxLife = 0.9f,
        gravity = if (isFire) -4f else 1.5f,
      )
    }

    // Radial damage to enemies
    val blastRadius = 9.5f
    for (enemy in enemies) {
      if (!enemy.isAlive) continue
      val enemyCenter = enemy.position + Vec3(0f, 0.9f, 0f)
      val dist = (enemyCenter - center).length()
      if (dist <= blastRadius) {
        val falloff = (1f - dist / blastRadius).coerceIn(0.15f, 1f)
        val dmg = (145f * falloff).toInt()
        applyDamageToEnemy(enemy.id, dmg, isHeadshot = false, weaponName = "M67 Frag", hitPos = enemyCenter)
      }
    }

    // Radial self-damage to Ayesha if she's inside blast radius (makes Health & Armor bars genuinely active!)
    val playerCenter = playerPos + Vec3(0f, 0.9f, 0f)
    val playerDist = (playerCenter - center).length()
    if (playerDist <= blastRadius * 0.75f) {
      val falloff = (1f - playerDist / (blastRadius * 0.75f)).coerceIn(0.1f, 1f)
      val rawDmg = (55f * falloff).toInt()
      applyPlayerDamage(rawDmg)
    }
  }

  private fun applyPlayerDamage(rawDmg: Int) {
    if (rawDmg <= 0) return
    val armorAbsorb = (rawDmg * 0.6f).toInt().coerceAtMost(armor)
    armor = (armor - armorAbsorb).coerceAtLeast(0)
    val hpDmg = rawDmg - armorAbsorb
    health = (health - hpDmg).coerceAtLeast(0)
    damageFlashAlpha = 0.75f
    if (health <= 0) {
      // Tactical respawn in South spawn without ending TDM session
      health = 100
      armor = 100
      playerPos = Vec3(0f, 0f, 30f)
      playerVel = Vec3()
      bannerText = "RESPAWNED — WATCH YOUR BLAST RADIUS!"
      bannerTimer = 2.4f
    }
  }

  private fun applyDamageToEnemy(
    enemyId: EnemyId,
    dmg: Int,
    isHeadshot: Boolean,
    weaponName: String,
    hitPos: Vec3,
  ) {
    val idx = enemies.indexOfFirst { it.id == enemyId }
    if (idx < 0) return
    val enemy = enemies[idx]
    if (!enemy.isAlive) return

    shotsHit += if (weaponName == "M67 Frag") 0 else 0 // already counted on hit
    hitMarkerType = if (isHeadshot) HitMarkerType.HEADSHOT else HitMarkerType.BODY
    hitMarkerTimer = 0.24f
    sound.play(if (isHeadshot) SoundEffect.HEADSHOT else SoundEffect.HITMARKER, 0.95f)

    damageNumbers += DamageNumber(
      id = nextEntityId++,
      worldPos = hitPos + Vec3(0f, 0.35f, 0f),
      amount = dmg,
      isHeadshot = isHeadshot,
      life = 0.85f,
      maxLife = 0.85f,
    )

    spawnImpactParticles(hitPos, Vec3(0f, 1f, 0f), isBlood = true, count = if (graphicsQuality == GraphicsQuality.ULTRA_SMOOTH) 4 else 8)

    val newHp = (enemy.health - dmg).coerceAtLeast(0)
    if (newHp <= 0) {
      enemies[idx] =
        enemy.copy(
          health = 0,
          isAlive = false,
          deathTimer = 0f,
          respawnTimer = 2.5f,
          hitFlashTimer = 0.2f,
        )
      totalKills++
      when (enemy.id) {
        EnemyId.MATEEN -> mateenKills++
        EnemyId.NIDA -> nidaKills++
      }
      if (isHeadshot) headshots++
      val pts = 100 + (if (isHeadshot) 50 else 0) + (if (weaponName == "M67 Frag") 25 else 0)
      score += pts
      if (score > bestScore) bestScore = score

      killFeed.add(
        0,
        KillFeedEntry(
          id = nextEntityId++,
          killer = "Ayesha",
          victim = enemy.id.displayName,
          weaponName = weaponName,
          isHeadshot = isHeadshot,
          victimId = enemy.id,
        ),
      )
      if (killFeed.size > 5) killFeed.removeAt(killFeed.lastIndex)

      bannerText =
        if (isHeadshot) "HEADSHOT! ${enemy.id.displayName.uppercase()} ELIMINATED (+$pts)"
        else "${enemy.id.displayName.uppercase()} ELIMINATED (+$pts)"
      bannerTimer = 1.6f
    } else {
      // Trigger startled dodge/sprint away from Ayesha!
      enemies[idx] =
        enemy.copy(
          health = newHp,
          hitFlashTimer = 0.16f,
          isFleeing = true,
          dodgeTimer = 1.1f,
          speedBoostTimer = 1.6f,
          strafeSign = if (rng.nextBoolean()) 1f else -1f,
        )
    }
  }

  private fun stepEnemies(dt: Float) {
    for (i in enemies.indices) {
      val e = enemies[i]
      if (!e.isAlive) {
        val nextDeath = (e.deathTimer + dt).coerceAtMost(1.0f)
        val nextRespawn = e.respawnTimer - dt
        if (nextRespawn <= 0f) {
          // Respawn at spawn point furthest from Ayesha
          val spawn = map.spawnPoints.maxByOrNull { it.horizontalDistSq(playerPos) } ?: Vec3(0f, 0f, -30f)
          val wp = rng.nextInt(map.runnerWaypoints.size)
          enemies[i] =
            EnemyState(
              id = e.id,
              position = spawn,
              yawDegrees = rng.nextFloat() * 360f,
              health = e.maxHealth,
              maxHealth = e.maxHealth,
              isAlive = true,
              waypointIndex = wp,
              strafeSign = if (rng.nextBoolean()) 1f else -1f,
            )
        } else {
          enemies[i] = e.copy(deathTimer = nextDeath, respawnTimer = nextRespawn)
        }
        continue
      }

      val distToPlayer = e.position.horizontalDist(playerPos)
      val playerAimDot = computePlayerAimDot(e.position)
      val threatened = distToPlayer < 17f || (distToPlayer < 28f && playerAimDot > 0.94f) || e.speedBoostTimer > 0f

      var wpIdx = e.waypointIndex
      var target = map.runnerWaypoints[wpIdx]

      // Pick waypoint furthest/evasive from player if fleeing, or advance patrol waypoint when reached
      if (e.position.horizontalDist(target) < 2.2f || (threatened && !e.isFleeing)) {
        wpIdx = pickSmartWaypoint(e, threatened)
        target = map.runnerWaypoints[wpIdx]
      }

      var dodgeTimer = e.dodgeTimer - dt
      var strafeSign = e.strafeSign
      if (dodgeTimer <= 0f) {
        dodgeTimer = 0.65f + rng.nextFloat() * 0.9f
        if (rng.nextFloat() < 0.65f) strafeSign = -strafeSign
      }

      val toTarget = Vec3(target.x - e.position.x, 0f, target.z - e.position.z).normalized()
      // Add lateral weaving perpendicular to target direction
      val perp = Vec3(-toTarget.z, 0f, toTarget.x)
      val weaveStrength = if (threatened) 0.58f else 0.22f
      var desiredDir = (toTarget + perp * (strafeSign * weaveStrength)).normalized()

      // Obstacle avoidance feeler rays so Mateen & Nida weave smoothly around containers!
      val eyePos = e.position + Vec3(0f, 0.95f, 0f)
      val forwardHit = map.raycastWorld(eyePos, desiredDir, 2.3f)
      if (forwardHit.hit && forwardHit.distance < 2.1f) {
        val leftDir = rotateY(desiredDir, 52f)
        val rightDir = rotateY(desiredDir, -52f)
        val leftHit = map.raycastWorld(eyePos, leftDir, 2.8f)
        val rightHit = map.raycastWorld(eyePos, rightDir, 2.8f)
        desiredDir = if (leftHit.distance > rightHit.distance) leftDir else rightDir
      }

      val baseSpeed = if (e.id == EnemyId.NIDA) 6.3f else 5.85f
      val speed = baseSpeed * (if (threatened) 1.28f else 1.0f)
      val vx = desiredDir.x * speed
      val vz = desiredDir.z * speed
      val vy = e.velocity.y + GRAVITY * dt

      val (nextPos, grounded) =
        map.resolveCharacterMovement(
          pos = e.position,
          vel = Vec3(vx, vy, vz),
          dt = dt,
          radius = 0.40f,
          height = 1.8f,
        )

      // If blocked/stuck, pick a new waypoint immediately
      val movedDist = nextPos.horizontalDist(e.position)
      if (movedDist < speed * dt * 0.15f) {
        wpIdx = pickSmartWaypoint(e, threatened = true)
      }

      val targetYaw = Math.toDegrees(atan2(desiredDir.x.toDouble(), desiredDir.z.toDouble())).toFloat()
      val smoothYaw = lerpAngle(e.yawDegrees, targetYaw, (dt * 9f).coerceAtMost(1f))

      enemies[i] =
        e.copy(
          position = nextPos,
          velocity = Vec3(vx, if (grounded && vy < 0f) 0f else vy, vz),
          yawDegrees = smoothYaw,
          animPhase = e.animPhase + dt * speed * 2.1f,
          hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f),
          dodgeTimer = dodgeTimer,
          strafeSign = strafeSign,
          waypointIndex = wpIdx,
          isFleeing = threatened,
          lastKnownPlayerDist = distToPlayer,
          speedBoostTimer = (e.speedBoostTimer - dt).coerceAtLeast(0f),
        )
    }
  }

  private fun pickSmartWaypoint(e: EnemyState, threatened: Boolean): Int {
    if (!threatened) {
      return rng.nextInt(map.runnerWaypoints.size)
    }
    // Choose from top 4 waypoints that keep distance from Ayesha while not being current
    val candidates =
      map.runnerWaypoints.indices
        .filter { it != e.waypointIndex && map.runnerWaypoints[it].horizontalDist(e.position) > 5f }
        .sortedByDescending { map.runnerWaypoints[it].horizontalDist(playerPos) }
        .take(5)
    return if (candidates.isNotEmpty()) candidates[rng.nextInt(candidates.size)] else rng.nextInt(map.runnerWaypoints.size)
  }

  private fun computePlayerAimDot(enemyPos: Vec3): Float {
    val toEnemy = (enemyPos + Vec3(0f, 1.1f, 0f) - getEyePosition()).normalized()
    return getLookDirection().dot(toEnemy)
  }

  private fun stepPickups(dt: Float) {
    for (i in pickups.indices) {
      val p = pickups[i]
      if (!p.active) {
        val rem = p.respawnTimer - dt
        pickups[i] =
          if (rem <= 0f) p.copy(active = true, respawnTimer = 0f, bobPhase = p.bobPhase + dt * 2.5f)
          else p.copy(respawnTimer = rem)
      } else {
        pickups[i] = p.copy(bobPhase = p.bobPhase + dt * 2.5f)
        if (playerPos.horizontalDist(p.position) < 1.35f && abs(playerPos.y - p.position.y) < 1.5f) {
          val needsResupply = health < 100 || armor < 100 || (weaponSlots.getOrNull(WeaponType.M67_FRAG.slotIndex)?.magAmmo ?: 0) < 3
          if (needsResupply) {
            health = (health + 35).coerceAtMost(100)
            armor = (armor + 35).coerceAtMost(100)
            // Also top up +1 Frag grenade & +30 M416 reserve
            val fragIdx = WeaponType.M67_FRAG.slotIndex
            val frag = weaponSlots[fragIdx]
            if (frag.magAmmo < 3) {
              weaponSlots[fragIdx] = frag.copy(magAmmo = (frag.magAmmo + 1).coerceAtMost(3))
            }
            val m4Idx = WeaponType.M416.slotIndex
            val m4 = weaponSlots[m4Idx]
            weaponSlots[m4Idx] = m4.copy(reserveAmmo = (m4.reserveAmmo + 30).coerceAtMost(120))
            pickups[i] = p.copy(active = false, respawnTimer = 18f)
            sound.play(SoundEffect.PICKUP, 0.85f)
            bannerText = "+35 HP / +35 ARMOR / +1 FRAG RESUPPLY"
            bannerTimer = 2.0f
          }
        }
      }
    }
  }

  private fun stepEffects(dt: Float) {
    if (hitMarkerTimer > 0f) {
      hitMarkerTimer = (hitMarkerTimer - dt).coerceAtLeast(0f)
      if (hitMarkerTimer <= 0f) hitMarkerType = HitMarkerType.NONE
    }

    tracers.removeAll { it.life - dt <= 0f }
    for (i in tracers.indices) {
      tracers[i] = tracers[i].copy(life = tracers[i].life - dt)
    }

    casings.removeAll { it.life - dt <= 0f }
    for (i in casings.indices) {
      val c = casings[i]
      val nv = c.velocity + Vec3(0f, GRAVITY * dt, 0f)
      var np = c.position + nv * dt
      var finalVy = nv.y
      if (np.y < 0.04f) {
        np = np.copy(y = 0.04f)
        finalVy = -nv.y * 0.35f
      }
      casings[i] = c.copy(position = np, velocity = nv.copy(y = finalVy), rotDeg = c.rotDeg + 420f * dt, life = c.life - dt)
    }

    particles.removeAll { it.life - dt <= 0f }
    for (i in particles.indices) {
      val p = particles[i]
      val nv = p.velocity + Vec3(0f, p.gravity * dt, 0f)
      particles[i] = p.copy(position = p.position + nv * dt, velocity = nv, life = p.life - dt)
    }

    damageNumbers.removeAll { it.life - dt <= 0f }
    for (i in damageNumbers.indices) {
      val d = damageNumbers[i]
      val wp = d.worldPos + Vec3(0f, dt * 1.15f, 0f)
      val (sx, sy, vis) = projectWorldPoint(wp)
      damageNumbers[i] = d.copy(worldPos = wp, life = d.life - dt, screenX = sx, screenY = sy, visible = vis)
    }

    killFeed.removeAll { it.timeRemaining - dt <= 0f }
    for (i in killFeed.indices) {
      killFeed[i] = killFeed[i].copy(timeRemaining = killFeed[i].timeRemaining - dt)
    }
  }

  private fun spawnImpactParticles(pos: Vec3, normal: Vec3, isBlood: Boolean, count: Int) {
    val maxP = graphicsQuality.maxParticles
    for (i in 0 until count) {
      if (particles.size >= maxP) break
      val spread = Vec3(rng.nextFloat() * 2f - 1f, rng.nextFloat() * 1.5f, rng.nextFloat() * 2f - 1f)
      val vel = (normal * 2.5f + spread * 2.2f)
      particles += Particle(
        position = pos,
        velocity = vel,
        r = if (isBlood) 0.85f else 0.95f,
        g = if (isBlood) 0.08f else 0.72f,
        b = if (isBlood) 0.10f else 0.25f,
        size = if (isBlood) 0.08f else 0.06f,
        life = 0.28f + rng.nextFloat() * 0.2f,
        maxLife = 0.48f,
        gravity = -12f,
      )
    }
  }

  private fun projectWorldPoint(p: Vec3): Triple<Float, Float, Boolean> {
    if (!hasViewProj) return Triple(-1f, -1f, false)
    val m = viewProjMatrix
    val cx = m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12]
    val cy = m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13]
    val cw = m[3] * p.x + m[7] * p.y + m[11] * p.z + m[15]
    if (cw <= 0.1f) return Triple(-1f, -1f, false)
    val ndcX = cx / cw
    val ndcY = cy / cw
    if (ndcX < -1.1f || ndcX > 1.1f || ndcY < -1.1f || ndcY > 1.1f) return Triple(-1f, -1f, false)
    val sx = (ndcX + 1f) * 0.5f
    val sy = (1f - ndcY) * 0.5f
    return Triple(sx, sy, true)
  }

  fun getEyePosition(): Vec3 {
    val bobY = if (isGrounded && (abs(playerVel.x) + abs(playerVel.z)) > 0.6f && !isAds) {
      sin(walkBobPhase) * (if (isSprinting) 0.055f else 0.03f)
    } else 0f
    return Vec3(playerPos.x, playerPos.y + currentEyeHeight + bobY, playerPos.z)
  }

  fun getEffectiveYawDeg(): Float = yawDegrees + recoilYawOffset

  fun getEffectivePitchDeg(): Float = (pitchDegrees + recoilPitchOffset).coerceIn(-85f, 85f)

  fun getLookDirection(): Vec3 {
    val yawRad = Math.toRadians(getEffectiveYawDeg().toDouble()).toFloat()
    val pitchRad = Math.toRadians(getEffectivePitchDeg().toDouble()).toFloat()
    val cosP = cos(pitchRad)
    return Vec3(
      sin(yawRad) * cosP,
      sin(pitchRad),
      cos(yawRad) * cosP,
    ).normalized()
  }

  fun buildHudSnapshot(): HudSnapshot {
    val mateen = enemies.firstOrNull { it.id == EnemyId.MATEEN }
    val nida = enemies.firstOrNull { it.id == EnemyId.NIDA }
    val speed = sqrt(playerVel.x * playerVel.x + playerVel.z * playerVel.z)
    val activeSlot = weaponSlots.getOrNull(activeWeapon.slotIndex)
    val baseSpreadPx = if (isAds) 6f else 14f
    val spreadPx =
      baseSpreadPx +
        speed * 1.4f +
        (activeSlot?.recoilKick ?: 0f) * 16f +
        (if (isCrouching) -3f else 0f)

    return HudSnapshot(
      phase = phase,
      health = health,
      maxHealth = 100,
      armor = armor,
      maxArmor = 100,
      stamina = stamina,
      maxStamina = 100f,
      score = score,
      totalKills = totalKills,
      headshots = headshots,
      shotsFired = shotsFired,
      shotsHit = shotsHit,
      mateenKills = mateenKills,
      nidaKills = nidaKills,
      matchTimeRemainingSec = matchTimeRemaining,
      activeWeapon = activeWeapon,
      weaponSlots = weaponSlots.toList(),
      isAds = isAds,
      isCrouching = isCrouching,
      isSprinting = isSprinting,
      isGrounded = isGrounded,
      hitMarkerType = hitMarkerType,
      hitMarkerAlpha = (hitMarkerTimer / 0.24f).coerceIn(0f, 1f),
      crosshairSpreadPx = spreadPx.coerceIn(4f, 44f),
      fps = currentFps,
      activeGrenadeFuse = grenades.minOfOrNull { it.fuseRemaining },
      killFeed = killFeed.toList(),
      damageNumbers = damageNumbers.filter { it.visible },
      mateenHealth = mateen?.health ?: 0,
      mateenAlive = mateen?.isAlive ?: false,
      nidaHealth = nida?.health ?: 0,
      nidaAlive = nida?.isAlive ?: false,
      graphicsQuality = graphicsQuality,
      touchSensitivity = touchSensitivity,
      bestScore = bestScore,
      damageFlashAlpha = damageFlashAlpha,
      screenFeedbackBanner = bannerText,
    )
  }

  private fun rotateY(v: Vec3, deg: Float): Vec3 {
    val r = Math.toRadians(deg.toDouble()).toFloat()
    val c = cos(r)
    val s = sin(r)
    return Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
  }

  private fun lerpAngle(a: Float, b: Float, t: Float): Float {
    var diff = (b - a) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return a + diff * t
  }
}
