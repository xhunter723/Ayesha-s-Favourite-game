package com.example.game.model

import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
  operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)

  operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)

  operator fun times(s: Float) = Vec3(x * s, y * s, z * s)

  fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z

  fun lengthSq() = x * x + y * y + z * z

  fun length() = sqrt(lengthSq())

  fun normalized(): Vec3 {
    val len = length()
    return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 0f)
  }

  fun horizontalDistSq(o: Vec3): Float {
    val dx = x - o.x
    val dz = z - o.z
    return dx * dx + dz * dz
  }

  fun horizontalDist(o: Vec3) = sqrt(horizontalDistSq(o))
}

enum class GraphicsQuality(
  val label: String,
  val subtitle: String,
  val renderScale: Float,
  val enableShadows: Boolean,
  val enableSpecular: Boolean,
  val maxParticles: Int,
  val fogDensity: Float,
) {
  ULTRA_SMOOTH(
    label = "Ultra Smooth",
    subtitle = "Prioritize 60 FPS on mobile",
    renderScale = 0.72f,
    enableShadows = false,
    enableSpecular = false,
    maxParticles = 36,
    fogDensity = 0.015f,
  ),
  BALANCED(
    label = "Balanced",
    subtitle = "Crisp visuals & steady FPS",
    renderScale = 0.88f,
    enableShadows = true,
    enableSpecular = true,
    maxParticles = 70,
    fogDensity = 0.014f,
  ),
  HIGH(
    label = "High",
    subtitle = "Full native res & max detail",
    renderScale = 1.0f,
    enableShadows = true,
    enableSpecular = true,
    maxParticles = 120,
    fogDensity = 0.013f,
  ),
}

enum class WeaponType(
  val slotIndex: Int,
  val displayName: String,
  val shortTag: String,
  val isAutomatic: Boolean,
  val magCapacity: Int,
  val initialReserve: Int,
  val fireIntervalSec: Float,
  val reloadDurationSec: Float,
  val bodyDamage: Int,
  val headDamage: Int,
  val adsFovDegrees: Float,
  val baseSpread: Float,
  val adsSpread: Float,
  val recoilPitch: Float,
  val recoilYaw: Float,
  val moveSpeedMultiplier: Float,
  val scopeLabel: String,
) {
  M416(
    slotIndex = 0,
    displayName = "M416",
    shortTag = "5.56 AR",
    isAutomatic = true,
    magCapacity = 30,
    initialReserve = 120,
    fireIntervalSec = 0.092f,
    reloadDurationSec = 1.85f,
    bodyDamage = 26,
    headDamage = 60,
    adsFovDegrees = 52f,
    baseSpread = 0.018f,
    adsSpread = 0.004f,
    recoilPitch = 1.45f,
    recoilYaw = 0.45f,
    moveSpeedMultiplier = 0.96f,
    scopeLabel = "HOLO",
  ),
  KAR98K(
    slotIndex = 1,
    displayName = "Kar98k",
    shortTag = "7.62 SR",
    isAutomatic = false,
    magCapacity = 5,
    initialReserve = 30,
    fireIntervalSec = 1.15f,
    reloadDurationSec = 2.85f,
    bodyDamage = 75,
    headDamage = 180,
    adsFovDegrees = 19f,
    baseSpread = 0.035f,
    adsSpread = 0.0005f,
    recoilPitch = 4.2f,
    recoilYaw = 0.6f,
    moveSpeedMultiplier = 0.90f,
    scopeLabel = "6x SCOPE",
  ),
  P1911(
    slotIndex = 2,
    displayName = "P1911",
    shortTag = ".45 HG",
    isAutomatic = false,
    magCapacity = 12,
    initialReserve = 48,
    fireIntervalSec = 0.19f,
    reloadDurationSec = 1.35f,
    bodyDamage = 24,
    headDamage = 52,
    adsFovDegrees = 58f,
    baseSpread = 0.014f,
    adsSpread = 0.005f,
    recoilPitch = 1.8f,
    recoilYaw = 0.35f,
    moveSpeedMultiplier = 1.03f,
    scopeLabel = "IRON",
  ),
  M67_FRAG(
    slotIndex = 3,
    displayName = "M67 Frag",
    shortTag = "FRAG",
    isAutomatic = false,
    magCapacity = 3,
    initialReserve = 0,
    fireIntervalSec = 0.9f,
    reloadDurationSec = 0f,
    bodyDamage = 140,
    headDamage = 140,
    adsFovDegrees = 68f,
    baseSpread = 0f,
    adsSpread = 0f,
    recoilPitch = 0.8f,
    recoilYaw = 0f,
    moveSpeedMultiplier = 1.05f,
    scopeLabel = "FUSE 2.2s",
  ),
}

data class WeaponSlotState(
  val type: WeaponType,
  val magAmmo: Int,
  val reserveAmmo: Int,
  val isReloading: Boolean = false,
  val reloadProgress: Float = 0f,
  val boltCycleProgress: Float = 0f, // > 0 when cycling Kar98k bolt
  val recoilKick: Float = 0f,
  val fireCooldown: Float = 0f,
)

enum class EnemyId(
  val displayName: String,
  val primaryRgb: Triple<Float, Float, Float>,
  val accentRgb: Triple<Float, Float, Float>,
) {
  MATEEN("Mateen", Triple(0.14f, 0.42f, 0.88f), Triple(0.08f, 0.16f, 0.32f)),
  NIDA("Nida", Triple(0.84f, 0.15f, 0.24f), Triple(0.95f, 0.96f, 0.98f)),
}

data class EnemyState(
  val id: EnemyId,
  val position: Vec3,
  val velocity: Vec3 = Vec3(),
  val yawDegrees: Float = 0f,
  val health: Int = 100,
  val maxHealth: Int = 100,
  val isAlive: Boolean = true,
  val deathTimer: Float = 0f,
  val respawnTimer: Float = 0f,
  val animPhase: Float = 0f,
  val hitFlashTimer: Float = 0f,
  val dodgeTimer: Float = 0f,
  val strafeSign: Float = 1f,
  val waypointIndex: Int = 0,
  val isFleeing: Boolean = false,
  val lastKnownPlayerDist: Float = 99f,
  val speedBoostTimer: Float = 0f,
)

data class GrenadeEntity(
  val id: Int,
  val position: Vec3,
  val velocity: Vec3,
  val fuseRemaining: Float = 2.2f,
  val rotationDeg: Float = 0f,
  val active: Boolean = true,
)

data class BulletTracer(
  val start: Vec3,
  val end: Vec3,
  val life: Float,
  val maxLife: Float,
  val isSniper: Boolean,
)

data class ShellCasing(
  val position: Vec3,
  val velocity: Vec3,
  val rotDeg: Float,
  val life: Float,
)

data class Particle(
  val position: Vec3,
  val velocity: Vec3,
  val r: Float,
  val g: Float,
  val b: Float,
  val size: Float,
  val life: Float,
  val maxLife: Float,
  val gravity: Float,
)

data class DamageNumber(
  val id: Long,
  val worldPos: Vec3,
  val amount: Int,
  val isHeadshot: Boolean,
  val life: Float,
  val maxLife: Float,
  val screenX: Float = -1f,
  val screenY: Float = -1f,
  val visible: Boolean = false,
)

data class KillFeedEntry(
  val id: Long,
  val killer: String,
  val victim: String,
  val weaponName: String,
  val isHeadshot: Boolean,
  val victimId: EnemyId?,
  val timeRemaining: Float = 5.5f,
)

data class SupplyPickup(
  val id: Int,
  val position: Vec3,
  val active: Boolean = true,
  val respawnTimer: Float = 0f,
  val bobPhase: Float = 0f,
)

enum class HitMarkerType {
  NONE,
  BODY,
  HEADSHOT,
}

enum class GamePhase {
  LOBBY,
  PLAYING,
  PAUSED,
  MATCH_OVER,
}

data class HudSnapshot(
  val phase: GamePhase = GamePhase.LOBBY,
  val health: Int = 100,
  val maxHealth: Int = 100,
  val armor: Int = 100,
  val maxArmor: Int = 100,
  val stamina: Float = 100f,
  val maxStamina: Float = 100f,
  val score: Int = 0,
  val totalKills: Int = 0,
  val headshots: Int = 0,
  val shotsFired: Int = 0,
  val shotsHit: Int = 0,
  val mateenKills: Int = 0,
  val nidaKills: Int = 0,
  val matchTimeRemainingSec: Float = 300f,
  val activeWeapon: WeaponType = WeaponType.M416,
  val weaponSlots: List<WeaponSlotState> = emptyList(),
  val isAds: Boolean = false,
  val isCrouching: Boolean = false,
  val isSprinting: Boolean = false,
  val isGrounded: Boolean = true,
  val hitMarkerType: HitMarkerType = HitMarkerType.NONE,
  val hitMarkerAlpha: Float = 0f,
  val crosshairSpreadPx: Float = 14f,
  val fps: Int = 60,
  val activeGrenadeFuse: Float? = null,
  val killFeed: List<KillFeedEntry> = emptyList(),
  val damageNumbers: List<DamageNumber> = emptyList(),
  val mateenHealth: Int = 100,
  val mateenAlive: Boolean = true,
  val nidaHealth: Int = 100,
  val nidaAlive: Boolean = true,
  val graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED,
  val touchSensitivity: Float = 1.0f,
  val bestScore: Int = 0,
  val damageFlashAlpha: Float = 0f,
  val screenFeedbackBanner: String? = null,
)
