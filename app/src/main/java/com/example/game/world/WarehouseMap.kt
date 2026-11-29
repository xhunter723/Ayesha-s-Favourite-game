package com.example.game.world

import com.example.game.model.EnemyId
import com.example.game.model.EnemyState
import com.example.game.model.Vec3
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class MaterialKind {
  CONCRETE_FLOOR,
  WAREHOUSE_WALL,
  CONTAINER_BLUE,
  CONTAINER_RED,
  CONTAINER_OLIVE,
  CONTAINER_AMBER,
  WOOD_CRATE,
  STEEL_BEAM,
  CATWALK_DECK,
  CONCRETE_BARRIER,
  BARREL_HAZARD,
  CEILING_LAMP,
  SKYLIGHT,
}

data class BoxCollider(
  val minX: Float,
  val minY: Float,
  val minZ: Float,
  val maxX: Float,
  val maxY: Float,
  val maxZ: Float,
  val material: MaterialKind,
  val isWalkableTop: Boolean = true,
  val blocksBullets: Boolean = true,
  val blocksMovement: Boolean = true,
) {
  val centerX get() = (minX + maxX) * 0.5f
  val centerY get() = (minY + maxY) * 0.5f
  val centerZ get() = (minZ + maxZ) * 0.5f
  val sizeX get() = maxX - minX
  val sizeY get() = maxY - minY
  val sizeZ get() = maxZ - minZ
}

/**
 * Walkable sloped ramp connecting ground (yLow) to elevated catwalk (yHigh) along X or Z axis.
 */
data class RampCollider(
  val minX: Float,
  val maxX: Float,
  val minZ: Float,
  val maxZ: Float,
  val yLow: Float,
  val yHigh: Float,
  val risesAlongPosZ: Boolean, // true => at minZ height=yLow, at maxZ height=yHigh; false => inverse
  val material: MaterialKind = MaterialKind.CATWALK_DECK,
) {
  fun heightAt(x: Float, z: Float): Float {
    val tRaw = (z - minZ) / (maxZ - minZ)
    val t = tRaw.coerceIn(0f, 1f)
    return if (risesAlongPosZ) yLow + (yHigh - yLow) * t else yHigh - (yHigh - yLow) * t
  }

  fun containsXZ(x: Float, z: Float, margin: Float = 0.15f): Boolean {
    return x >= minX - margin && x <= maxX + margin && z >= minZ - margin && z <= maxZ + margin
  }
}

data class RayHit(
  val hit: Boolean,
  val distance: Float,
  val point: Vec3,
  val normal: Vec3,
  val enemyId: EnemyId? = null,
  val isHeadshot: Boolean = false,
)

class WarehouseMap {
  companion object {
    const val HALF_W = 28f
    const val HALF_L = 36f
    const val ROOF_Y = 13.5f
    const val CATWALK_Y = 3.2f
  }

  val boxes = mutableListOf<BoxCollider>()
  val ramps = mutableListOf<RampCollider>()
  val lightPositions = mutableListOf<Vec3>()
  val runnerWaypoints = mutableListOf<Vec3>()
  val spawnPoints = mutableListOf<Vec3>()
  val supplyLocations = listOf(
    Vec3(-23.5f, 0f, -29f),
    Vec3(23.5f, 0f, 29f),
    Vec3(0f, 0f, 0f),
  )

  init {
    buildArena()
  }

  private fun buildArena() {
    // 1. Perimeter Industrial Warehouse Walls (not rendered as boxes inside, handled explicitly + visual wall boxes)
    val wallThick = 1.2f
    // North (-Z) & South (+Z) walls
    boxes += BoxCollider(-HALF_W - wallThick, 0f, -HALF_L - wallThick, HALF_W + wallThick, ROOF_Y, -HALF_L, MaterialKind.WAREHOUSE_WALL, isWalkableTop = false)
    boxes += BoxCollider(-HALF_W - wallThick, 0f, HALF_L, HALF_W + wallThick, ROOF_Y, HALF_L + wallThick, MaterialKind.WAREHOUSE_WALL, isWalkableTop = false)
    // West (-X) & East (+X) walls
    boxes += BoxCollider(-HALF_W - wallThick, 0f, -HALF_L, -HALF_W, ROOF_Y, HALF_L, MaterialKind.WAREHOUSE_WALL, isWalkableTop = false)
    boxes += BoxCollider(HALF_W, 0f, -HALF_L, HALF_W + wallThick, ROOF_Y, HALF_L, MaterialKind.WAREHOUSE_WALL, isWalkableTop = false)

    // 2. Heavy Steel Roof Support Pillars along warehouse grid
    val pillarXs = listOf(-17f, 17f)
    val pillarZs = listOf(-24f, -8f, 8f, 24f)
    for (px in pillarXs) {
      for (pz in pillarZs) {
        boxes += BoxCollider(px - 0.55f, 0f, pz - 0.55f, px + 0.55f, ROOF_Y, pz + 0.55f, MaterialKind.STEEL_BEAM, isWalkableTop = false)
      }
    }

    // 3. Elevated Catwalk Structures (West & East galleries + Ramps)
    // West Catwalk Deck (X: -27.6..-22.0, Z: -20..20, Y: 3.0..3.2)
    boxes += BoxCollider(-27.8f, 2.95f, -20f, -22.0f, CATWALK_Y, 20f, MaterialKind.CATWALK_DECK)
    // West Catwalk Support Posts
    for (z in listOf(-19f, -7f, 7f, 19f)) {
      boxes += BoxCollider(-22.4f, 0f, z - 0.25f, -22.0f, 2.95f, z + 0.25f, MaterialKind.STEEL_BEAM, isWalkableTop = false)
    }
    // West Catwalk Ramps (North end rises from -28..-20, South end rises from 28..20)
    ramps += RampCollider(-27.4f, -22.2f, -28.5f, -20.0f, 0f, CATWALK_Y, risesAlongPosZ = true)
    ramps += RampCollider(-27.4f, -22.2f, 20.0f, 28.5f, 0f, CATWALK_Y, risesAlongPosZ = false)
    // West Catwalk Guardrail posts (visual low rail that doesn't block shooting over)
    boxes += BoxCollider(-22.15f, CATWALK_Y, -19.5f, -22.0f, CATWALK_Y + 0.85f, -6f, MaterialKind.STEEL_BEAM, isWalkableTop = false, blocksBullets = false)
    boxes += BoxCollider(-22.15f, CATWALK_Y, 6f, -22.0f, CATWALK_Y + 0.85f, 19.5f, MaterialKind.STEEL_BEAM, isWalkableTop = false, blocksBullets = false)

    // East Catwalk Deck (X: 22.0..27.8, Z: -20..20, Y: 3.0..3.2)
    boxes += BoxCollider(22.0f, 2.95f, -20f, 27.8f, CATWALK_Y, 20f, MaterialKind.CATWALK_DECK)
    for (z in listOf(-19f, -7f, 7f, 19f)) {
      boxes += BoxCollider(22.0f, 0f, z - 0.25f, 22.4f, 2.95f, z + 0.25f, MaterialKind.STEEL_BEAM, isWalkableTop = false)
    }
    ramps += RampCollider(22.2f, 27.4f, -28.5f, -20.0f, 0f, CATWALK_Y, risesAlongPosZ = true)
    ramps += RampCollider(22.2f, 27.4f, 20.0f, 28.5f, 0f, CATWALK_Y, risesAlongPosZ = false)
    boxes += BoxCollider(22.0f, CATWALK_Y, -19.5f, 22.15f, CATWALK_Y + 0.85f, -6f, MaterialKind.STEEL_BEAM, isWalkableTop = false, blocksBullets = false)
    boxes += BoxCollider(22.0f, CATWALK_Y, 6f, 22.15f, CATWALK_Y + 0.85f, 19.5f, MaterialKind.STEEL_BEAM, isWalkableTop = false, blocksBullets = false)

    // 4. Shipping Containers (PUBG TDM Warehouse iconic layout)
    // Center-West Blue Container + Stacked Olive Container on top
    addContainer(cx = -7.5f, cz = -5.5f, w = 3.2f, h = 3.1f, l = 8.4f, MaterialKind.CONTAINER_BLUE)
    addContainer(cx = -7.5f, cz = -5.5f, yBase = 3.1f, w = 3.2f, h = 3.0f, l = 8.4f, material = MaterialKind.CONTAINER_OLIVE)

    // Center-East Red Container + Stacked Amber Container on top
    addContainer(cx = 7.5f, cz = 5.5f, w = 3.2f, h = 3.1f, l = 8.4f, MaterialKind.CONTAINER_RED)
    addContainer(cx = 7.5f, cz = 5.5f, yBase = 3.1f, w = 3.2f, h = 3.0f, l = 8.4f, material = MaterialKind.CONTAINER_AMBER)

    // North-West Olive Container (angled lane divider)
    addContainer(cx = -10.5f, cz = -19.5f, w = 7.8f, h = 3.1f, l = 3.2f, MaterialKind.CONTAINER_OLIVE)
    // North-East Blue Container
    addContainer(cx = 10.5f, cz = -18.5f, w = 3.2f, h = 3.1f, l = 8.0f, MaterialKind.CONTAINER_BLUE)

    // South-West Red Container
    addContainer(cx = -11.0f, cz = 18.5f, w = 3.2f, h = 3.1f, l = 8.0f, MaterialKind.CONTAINER_RED)
    // South-East Olive Container
    addContainer(cx = 10.5f, cz = 19.5f, w = 7.8f, h = 3.1f, l = 3.2f, MaterialKind.CONTAINER_OLIVE)

    // Side Flank Containers
    addContainer(cx = -15.5f, cz = 2.0f, w = 3.0f, h = 3.1f, l = 7.2f, MaterialKind.CONTAINER_AMBER)
    addContainer(cx = 15.5f, cz = -2.0f, w = 3.0f, h = 3.1f, l = 7.2f, MaterialKind.CONTAINER_BLUE)

    // 5. Central Sniper / Cover Platform & Crates (Middle Lane)
    addCrate(cx = 0f, cz = 0f, w = 3.4f, h = 1.45f, l = 3.4f, MaterialKind.WOOD_CRATE)
    addCrate(cx = 0f, cz = 0f, yBase = 1.45f, w = 1.7f, h = 1.25f, l = 1.7f, material = MaterialKind.WOOD_CRATE)

    // Mid-lane waist-high Concrete Jersey Barriers for crouch peek battles
    addBarrier(cx = -3.8f, cz = 6.5f, w = 3.4f, h = 1.15f, l = 0.75f)
    addBarrier(cx = 3.8f, cz = -6.5f, w = 3.4f, h = 1.15f, l = 0.75f)
    addBarrier(cx = 0f, cz = -14.5f, w = 4.5f, h = 1.15f, l = 0.8f)
    addBarrier(cx = 0f, cz = 14.5f, w = 4.5f, h = 1.15f, l = 0.8f)

    // Spawn Cover Crates & Barriers (South Spawn - Player side & North Spawn - Enemy side)
    addCrate(cx = -4.5f, cz = 26.5f, w = 2.4f, h = 1.6f, l = 2.4f, MaterialKind.WOOD_CRATE)
    addCrate(cx = 4.5f, cz = 26.5f, w = 2.4f, h = 1.6f, l = 2.4f, MaterialKind.WOOD_CRATE)
    addBarrier(cx = 0f, cz = 25.0f, w = 4.2f, h = 1.1f, l = 0.75f)

    addCrate(cx = -4.5f, cz = -26.5f, w = 2.4f, h = 1.6f, l = 2.4f, MaterialKind.WOOD_CRATE)
    addCrate(cx = 4.5f, cz = -26.5f, w = 2.4f, h = 1.6f, l = 2.4f, MaterialKind.WOOD_CRATE)
    addBarrier(cx = 0f, cz = -25.0f, w = 4.2f, h = 1.1f, l = 0.75f)

    // Scattered Tactical Crates & Hazard Barrels
    addCrate(cx = -12.5f, cz = -11.5f, w = 1.8f, h = 1.4f, l = 1.8f, MaterialKind.WOOD_CRATE)
    addCrate(cx = 12.5f, cz = 11.5f, w = 1.8f, h = 1.4f, l = 1.8f, MaterialKind.WOOD_CRATE)
    addCrate(cx = -2.8f, cz = -9.5f, w = 1.5f, h = 1.25f, l = 1.5f, MaterialKind.WOOD_CRATE)
    addCrate(cx = 2.8f, cz = 9.5f, w = 1.5f, h = 1.25f, l = 1.5f, MaterialKind.WOOD_CRATE)

    // Hazard barrels
    addCrate(cx = -14.5f, cz = 8.5f, w = 0.95f, h = 1.35f, l = 0.95f, MaterialKind.BARREL_HAZARD)
    addCrate(cx = 14.5f, cz = -8.5f, w = 0.95f, h = 1.35f, l = 0.95f, MaterialKind.BARREL_HAZARD)
    addCrate(cx = -19.5f, cz = -14.5f, w = 0.95f, h = 1.35f, l = 0.95f, MaterialKind.BARREL_HAZARD)
    addCrate(cx = 19.5f, cz = 14.5f, w = 0.95f, h = 1.35f, l = 0.95f, MaterialKind.BARREL_HAZARD)

    // 6. Overhead Industrial Ceiling Lamps (Point Lights)
    val lampZs = listOf(-24f, -8f, 8f, 24f)
    val lampXs = listOf(-10f, 10f)
    for (lx in lampXs) {
      for (lz in lampZs) {
        lightPositions += Vec3(lx, ROOF_Y - 1.4f, lz)
      }
    }

    // 7. Runner Navigation Waypoints across open warehouse lanes
    runnerWaypoints += listOf(
      Vec3(0f, 0f, -29f),
      Vec3(-14f, 0f, -29f),
      Vec3(14f, 0f, -29f),
      Vec3(-19.5f, 0f, -18f),
      Vec3(19.5f, 0f, -18f),
      Vec3(-3.5f, 0f, -11.5f),
      Vec3(3.5f, 0f, -11.5f),
      Vec3(-12.5f, 0f, -2.5f),
      Vec3(12.5f, 0f, 2.5f),
      Vec3(-3.5f, 0f, 11.5f),
      Vec3(3.5f, 0f, 11.5f),
      Vec3(-19.5f, 0f, 18f),
      Vec3(19.5f, 0f, 18f),
      Vec3(-14f, 0f, 29f),
      Vec3(14f, 0f, 29f),
      Vec3(0f, 0f, 29f),
      // Catwalk waypoints so runners can even flank on catwalks occasionally!
      Vec3(-24.8f, CATWALK_Y, -10f),
      Vec3(-24.8f, CATWALK_Y, 10f),
      Vec3(24.8f, CATWALK_Y, -10f),
      Vec3(24.8f, CATWALK_Y, 10f),
    )

    spawnPoints += listOf(
      Vec3(-13f, 0f, -31f),
      Vec3(13f, 0f, -31f),
      Vec3(0f, 0f, -31f),
      Vec3(-19.5f, 0f, -22f),
      Vec3(19.5f, 0f, -22f),
      Vec3(-19.5f, 0f, 22f),
      Vec3(19.5f, 0f, 22f),
      Vec3(-14f, 0f, 30f),
      Vec3(14f, 0f, 30f),
    )
  }

  private fun addContainer(
    cx: Float,
    cz: Float,
    w: Float,
    h: Float,
    l: Float,
    material: MaterialKind,
    yBase: Float = 0f,
  ) {
    boxes += BoxCollider(
      minX = cx - w * 0.5f,
      minY = yBase,
      minZ = cz - l * 0.5f,
      maxX = cx + w * 0.5f,
      maxY = yBase + h,
      maxZ = cz + l * 0.5f,
      material = material,
    )
  }

  private fun addCrate(
    cx: Float,
    cz: Float,
    w: Float,
    h: Float,
    l: Float,
    material: MaterialKind,
    yBase: Float = 0f,
  ) {
    boxes += BoxCollider(
      minX = cx - w * 0.5f,
      minY = yBase,
      minZ = cz - l * 0.5f,
      maxX = cx + w * 0.5f,
      maxY = yBase + h,
      maxZ = cz + l * 0.5f,
      material = material,
    )
  }

  private fun addBarrier(cx: Float, cz: Float, w: Float, h: Float, l: Float) {
    boxes += BoxCollider(
      minX = cx - w * 0.5f,
      minY = 0f,
      minZ = cz - l * 0.5f,
      maxX = cx + w * 0.5f,
      maxY = h,
      maxZ = cz + l * 0.5f,
      material = MaterialKind.CONCRETE_BARRIER,
    )
  }

  /**
   * Computes ground/platform/ramp floor height directly under (x, z) given current footY.
   */
  fun supportHeightAt(x: Float, z: Float, currentFootY: Float, radius: Float): Float {
    var bestY = 0f
    // Check ramps
    for (ramp in ramps) {
      if (ramp.containsXZ(x, z, margin = radius * 0.45f)) {
        val ry = ramp.heightAt(x, z)
        if (ry <= currentFootY + 0.75f && ry > bestY) {
          bestY = ry
        }
      }
    }
    // Check walkable box tops
    for (box in boxes) {
      if (!box.blocksMovement || !box.isWalkableTop) continue
      if (
        x + radius > box.minX &&
          x - radius < box.maxX &&
          z + radius > box.minZ &&
          z - radius < box.maxZ
      ) {
        if (box.maxY <= currentFootY + 0.55f && box.maxY > bestY) {
          bestY = box.maxY
        }
      }
    }
    return bestY
  }

  /**
   * Resolves horizontal & vertical movement with smooth sliding along AABBs, ramps, and arena walls.
   */
  fun resolveCharacterMovement(
    pos: Vec3,
    vel: Vec3,
    dt: Float,
    radius: Float,
    height: Float,
    allowStepUp: Boolean = true,
  ): Pair<Vec3, Boolean> {
    var nx = pos.x + vel.x * dt
    var nz = pos.z + vel.z * dt
    var ny = pos.y + vel.y * dt

    // Arena clamp
    nx = nx.coerceIn(-HALF_W + radius, HALF_W - radius)
    nz = nz.coerceIn(-HALF_L + radius, HALF_L - radius)

    val stepAllowance = if (allowStepUp) 0.52f else 0.1f

    // Horizontal AABB collision (2 passes for corner smoothness)
    for (pass in 0 until 2) {
      for (box in boxes) {
        if (!box.blocksMovement) continue
        // Skip if character is safely above or below box
        if (ny + height <= box.minY + 0.05f) continue
        if (pos.y >= box.maxY - stepAllowance && box.isWalkableTop) continue
        if (ny >= box.maxY - 0.05f) continue

        val closestX = nx.coerceIn(box.minX, box.maxX)
        val closestZ = nz.coerceIn(box.minZ, box.maxZ)
        val dx = nx - closestX
        val dz = nz - closestZ
        val distSq = dx * dx + dz * dz

        if (distSq < radius * radius) {
          if (distSq > 1e-6f) {
            val dist = sqrt(distSq)
            val push = radius - dist
            nx += (dx / dist) * push
            nz += (dz / dist) * push
          } else {
            // Center inside AABB — push out along shallowest axis
            val penLeft = abs(nx - box.minX)
            val penRight = abs(box.maxX - nx)
            val penFront = abs(nz - box.minZ)
            val penBack = abs(box.maxZ - nz)
            val minPen = min(min(penLeft, penRight), min(penFront, penBack))
            when (minPen) {
              penLeft -> nx = box.minX - radius
              penRight -> nx = box.maxX + radius
              penFront -> nz = box.minZ - radius
              else -> nz = box.maxZ + radius
            }
          }
        }
      }
    }

    // Vertical floor/ramp support check
    val supportY = supportHeightAt(nx, nz, max(pos.y, ny), radius)
    var grounded = false
    if (ny <= supportY + 0.02f && vel.y <= 0.1f) {
      ny = supportY
      grounded = true
    }

    // Ceiling clamp
    if (ny + height > ROOF_Y - 0.3f) {
      ny = ROOF_Y - 0.3f - height
    }

    return Vec3(nx, ny, nz) to grounded
  }

  /**
   * Raycasts against world boxes (walls, containers, crates, pillars).
   */
  fun raycastWorld(origin: Vec3, dir: Vec3, maxDistance: Float = 140f): RayHit {
    var closestDist = maxDistance
    var closestNormal = Vec3(0f, 1f, 0f)
    var didHit = false

    val invDx = if (abs(dir.x) > 1e-6f) 1f / dir.x else 1e6f
    val invDy = if (abs(dir.y) > 1e-6f) 1f / dir.y else 1e6f
    val invDz = if (abs(dir.z) > 1e-6f) 1f / dir.z else 1e6f

    // Floor plane y = 0
    if (dir.y < -1e-5f && origin.y > 0f) {
      val tFloor = -origin.y / dir.y
      if (tFloor in 0.01f..closestDist) {
        closestDist = tFloor
        closestNormal = Vec3(0f, 1f, 0f)
        didHit = true
      }
    }
    // Roof plane y = ROOF_Y
    if (dir.y > 1e-5f && origin.y < ROOF_Y) {
      val tRoof = (ROOF_Y - origin.y) / dir.y
      if (tRoof in 0.01f..closestDist) {
        closestDist = tRoof
        closestNormal = Vec3(0f, -1f, 0f)
        didHit = true
      }
    }

    for (box in boxes) {
      if (!box.blocksBullets) continue
      val t1 = (box.minX - origin.x) * invDx
      val t2 = (box.maxX - origin.x) * invDx
      val t3 = (box.minY - origin.y) * invDy
      val t4 = (box.maxY - origin.y) * invDy
      val t5 = (box.minZ - origin.z) * invDz
      val t6 = (box.maxZ - origin.z) * invDz

      val tminX = min(t1, t2)
      val tmaxX = max(t1, t2)
      val tminY = min(t3, t4)
      val tmaxY = max(t3, t4)
      val tminZ = min(t5, t6)
      val tmaxZ = max(t5, t6)

      val tEnter = max(max(tminX, tminY), tminZ)
      val tExit = min(min(tmaxX, tmaxY), tmaxZ)

      if (tExit >= max(0.01f, tEnter) && tEnter < closestDist && tEnter > 0f) {
        closestDist = tEnter
        didHit = true
        closestNormal =
          when (tEnter) {
            tminX -> Vec3(if (dir.x > 0f) -1f else 1f, 0f, 0f)
            tminY -> Vec3(0f, if (dir.y > 0f) -1f else 1f, 0f)
            else -> Vec3(0f, 0f, if (dir.z > 0f) -1f else 1f)
          }
      }
    }

    val hitPoint = origin + dir * closestDist
    return RayHit(didHit, closestDist, hitPoint, closestNormal)
  }

  /**
   * Raycasts against world geometry AND alive enemies (head sphere + torso/legs capsule/cylinder).
   */
  fun raycastShot(origin: Vec3, dir: Vec3, enemies: List<EnemyState>): RayHit {
    val worldHit = raycastWorld(origin, dir, 140f)
    var bestDist = worldHit.distance
    var bestHit = worldHit

    for (enemy in enemies) {
      if (!enemy.isAlive) continue

      // Head hitbox sphere: center at (pos.x, pos.y + 1.58, pos.z), radius 0.24f
      val headCenter = Vec3(enemy.position.x, enemy.position.y + 1.58f, enemy.position.z)
      val tHead = intersectRaySphere(origin, dir, headCenter, 0.24f)
      if (tHead != null && tHead in 0.05f..bestDist) {
        bestDist = tHead
        val hp = origin + dir * tHead
        bestHit = RayHit(
          hit = true,
          distance = tHead,
          point = hp,
          normal = (hp - headCenter).normalized(),
          enemyId = enemy.id,
          isHeadshot = true,
        )
      }

      // Torso + legs AABB hitbox around enemy position (y: 0.0..1.42, radius 0.38)
      val tBody = intersectRayAabb(
        origin,
        dir,
        enemy.position.x - 0.38f,
        enemy.position.y,
        enemy.position.z - 0.38f,
        enemy.position.x + 0.38f,
        enemy.position.y + 1.42f,
        enemy.position.z + 0.38f,
      )
      if (tBody != null && tBody in 0.05f..bestDist) {
        bestDist = tBody
        val bp = origin + dir * tBody
        bestHit = RayHit(
          hit = true,
          distance = tBody,
          point = bp,
          normal = Vec3(0f, 1f, 0f),
          enemyId = enemy.id,
          isHeadshot = false,
        )
      }
    }

    return bestHit
  }

  fun hasLineOfSight(a: Vec3, b: Vec3): Boolean {
    val delta = b - a
    val dist = delta.length()
    if (dist < 0.05f) return true
    val dir = delta * (1f / dist)
    val hit = raycastWorld(a, dir, dist)
    return !hit.hit || hit.distance >= dist - 0.15f
  }

  private fun intersectRaySphere(origin: Vec3, dir: Vec3, center: Vec3, radius: Float): Float? {
    val oc = origin - center
    val b = oc.dot(dir)
    val c = oc.dot(oc) - radius * radius
    val disc = b * b - c
    if (disc < 0f) return null
    val sqrtD = sqrt(disc)
    val t1 = -b - sqrtD
    if (t1 > 0.02f) return t1
    val t2 = -b + sqrtD
    return if (t2 > 0.02f) t2 else null
  }

  private fun intersectRayAabb(
    origin: Vec3,
    dir: Vec3,
    minX: Float,
    minY: Float,
    minZ: Float,
    maxX: Float,
    maxY: Float,
    maxZ: Float,
  ): Float? {
    val invDx = if (abs(dir.x) > 1e-6f) 1f / dir.x else 1e6f
    val invDy = if (abs(dir.y) > 1e-6f) 1f / dir.y else 1e6f
    val invDz = if (abs(dir.z) > 1e-6f) 1f / dir.z else 1e6f

    val t1 = (minX - origin.x) * invDx
    val t2 = (maxX - origin.x) * invDx
    val t3 = (minY - origin.y) * invDy
    val t4 = (maxY - origin.y) * invDy
    val t5 = (minZ - origin.z) * invDz
    val t6 = (maxZ - origin.z) * invDz

    val tEnter = max(max(min(t1, t2), min(t3, t4)), min(t5, t6))
    val tExit = min(min(max(t1, t2), max(t3, t4)), max(t5, t6))
    return if (tExit >= max(0.01f, tEnter) && tEnter > 0f) tEnter else null
  }
}
