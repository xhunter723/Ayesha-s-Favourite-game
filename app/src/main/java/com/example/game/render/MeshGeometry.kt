package com.example.game.render

import android.opengl.GLES20
import com.example.game.world.RampCollider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GpuMesh(vertices: FloatArray, indices: ShortArray) {
  val indexCount = indices.size
  private val vboId: Int
  private val iboId: Int

  init {
    val ids = IntArray(2)
    GLES20.glGenBuffers(2, ids, 0)
    vboId = ids[0]
    iboId = ids[1]

    val vBuf: FloatBuffer =
      ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    vBuf.put(vertices).position(0)

    val iBuf: ShortBuffer =
      ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
    iBuf.put(indices).position(0)

    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES20.GL_STATIC_DRAW)

    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, iboId)
    GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES20.GL_STATIC_DRAW)

    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
  }

  fun draw(posHandle: Int, normalHandle: Int, uvHandle: Int) {
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, iboId)

    val stride = 8 * 4
    GLES20.glEnableVertexAttribArray(posHandle)
    GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, 0)

    GLES20.glEnableVertexAttribArray(normalHandle)
    GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)

    GLES20.glEnableVertexAttribArray(uvHandle)
    GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)

    GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
  }
}

object MeshFactory {

  /** Unit cube centered at origin (-0.5..0.5 on each axis). */
  fun createCube(): GpuMesh {
    val v = floatArrayOf(
      // Front (+Z)
      -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f,
      0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f,
      0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f,
      -0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 0f, 0f,
      // Back (-Z)
      0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 0f, 1f,
      -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f,
      -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 1f, 0f,
      0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0f, 0f,
      // Left (-X)
      -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, 0f, 1f,
      -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, 1f, 1f,
      -0.5f, 0.5f, 0.5f, -1f, 0f, 0f, 1f, 0f,
      -0.5f, 0.5f, -0.5f, -1f, 0f, 0f, 0f, 0f,
      // Right (+X)
      0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0f, 1f,
      0.5f, -0.5f, -0.5f, 1f, 0f, 0f, 1f, 1f,
      0.5f, 0.5f, -0.5f, 1f, 0f, 0f, 1f, 0f,
      0.5f, 0.5f, 0.5f, 1f, 0f, 0f, 0f, 0f,
      // Top (+Y)
      -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0f, 1f,
      0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 1f, 1f,
      0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 1f, 0f,
      -0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 0f, 0f,
      // Bottom (-Y)
      -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0f, 1f,
      0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 1f, 1f,
      0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 1f, 0f,
      -0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 0f, 0f,
    )
    val idx = ShortArray(36)
    for (f in 0 until 6) {
      val b = (f * 4).toShort()
      val o = f * 6
      idx[o + 0] = b
      idx[o + 1] = (b + 1).toShort()
      idx[o + 2] = (b + 2).toShort()
      idx[o + 3] = b
      idx[o + 4] = (b + 2).toShort()
      idx[o + 5] = (b + 3).toShort()
    }
    return GpuMesh(v, idx)
  }

  fun createTiledFloor(halfW: Float, halfL: Float, y: Float, normalY: Float, tileU: Float, tileV: Float): GpuMesh {
    val v =
      if (normalY > 0f) {
        floatArrayOf(
          -halfW, y, halfL, 0f, 1f, 0f, 0f, tileV,
          halfW, y, halfL, 0f, 1f, 0f, tileU, tileV,
          halfW, y, -halfL, 0f, 1f, 0f, tileU, 0f,
          -halfW, y, -halfL, 0f, 1f, 0f, 0f, 0f,
        )
      } else {
        floatArrayOf(
          -halfW, y, -halfL, 0f, -1f, 0f, 0f, 0f,
          halfW, y, -halfL, 0f, -1f, 0f, tileU, 0f,
          halfW, y, halfL, 0f, -1f, 0f, tileU, tileV,
          -halfW, y, halfL, 0f, -1f, 0f, 0f, tileV,
        )
      }
    val idx = shortArrayOf(0, 1, 2, 0, 2, 3)
    return GpuMesh(v, idx)
  }

  fun createRampMesh(ramp: RampCollider): GpuMesh {
    val x0 = ramp.minX
    val x1 = ramp.maxX
    val z0 = ramp.minZ
    val z1 = ramp.maxZ
    val yAtZ0 = if (ramp.risesAlongPosZ) ramp.yLow else ramp.yHigh
    val yAtZ1 = if (ramp.risesAlongPosZ) ramp.yHigh else ramp.yLow
    val yBot = ramp.yLow

    // Compute slope normal
    val dz = z1 - z0
    val dy = yAtZ1 - yAtZ0
    val len = sqrt(dz * dz + dy * dy)
    val ny = dz / len
    val nz = -dy / len

    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun addQuad(
      ax: Float, ay: Float, az: Float,
      bx: Float, by: Float, bz: Float,
      cx: Float, cy: Float, cz: Float,
      dx: Float, dyP: Float, dzP: Float,
      nx: Float, nyP: Float, nzP: Float,
    ) {
      val base = (verts.size / 8).toShort()
      verts.addAll(listOf(ax, ay, az, nx, nyP, nzP, 0f, 2f))
      verts.addAll(listOf(bx, by, bz, nx, nyP, nzP, 2f, 2f))
      verts.addAll(listOf(cx, cy, cz, nx, nyP, nzP, 2f, 0f))
      verts.addAll(listOf(dx, dyP, dzP, nx, nyP, nzP, 0f, 0f))
      indices.addAll(listOf(base, (base + 1).toShort(), (base + 2).toShort(), base, (base + 2).toShort(), (base + 3).toShort()))
    }

    // Sloped deck top
    addQuad(x0, yAtZ1, z1, x1, yAtZ1, z1, x1, yAtZ0, z0, x0, yAtZ0, z0, 0f, ny, nz)
    // Back vertical face at high end
    if (ramp.risesAlongPosZ) {
      addQuad(x0, yBot, z1, x1, yBot, z1, x1, yAtZ1, z1, x0, yAtZ1, z1, 0f, 0f, 1f)
    } else {
      addQuad(x1, yBot, z0, x0, yBot, z0, x0, yAtZ0, z0, x1, yAtZ0, z0, 0f, 0f, -1f)
    }
    // Side triangles
    val sBase = (verts.size / 8).toShort()
    verts.addAll(listOf(x0, yBot, z0, -1f, 0f, 0f, 0f, 1f))
    verts.addAll(listOf(x0, yBot, z1, -1f, 0f, 0f, 1f, 1f))
    verts.addAll(listOf(x0, yAtZ1, z1, -1f, 0f, 0f, 1f, 0f))
    verts.addAll(listOf(x0, yAtZ0, z0, -1f, 0f, 0f, 0f, 0f))
    indices.addAll(listOf(sBase, (sBase + 1).toShort(), (sBase + 2).toShort(), sBase, (sBase + 2).toShort(), (sBase + 3).toShort()))

    val rBase = (verts.size / 8).toShort()
    verts.addAll(listOf(x1, yBot, z1, 1f, 0f, 0f, 0f, 1f))
    verts.addAll(listOf(x1, yBot, z0, 1f, 0f, 0f, 1f, 1f))
    verts.addAll(listOf(x1, yAtZ0, z0, 1f, 0f, 0f, 1f, 0f))
    verts.addAll(listOf(x1, yAtZ1, z1, 1f, 0f, 0f, 0f, 0f))
    indices.addAll(listOf(rBase, (rBase + 1).toShort(), (rBase + 2).toShort(), rBase, (rBase + 2).toShort(), (rBase + 3).toShort()))

    return GpuMesh(verts.toFloatArray(), indices.toShortArray())
  }

  /** Unit cylinder along Y axis (-0.5..0.5, radius 0.5). */
  fun createCylinder(segments: Int = 14): GpuMesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    for (i in 0..segments) {
      val a = (i.toFloat() / segments) * (2f * PI.toFloat())
      val nx = cos(a)
      val nz = sin(a)
      val px = nx * 0.5f
      val pz = nz * 0.5f
      val u = i.toFloat() / segments
      verts.addAll(listOf(px, -0.5f, pz, nx, 0f, nz, u, 1f))
      verts.addAll(listOf(px, 0.5f, pz, nx, 0f, nz, u, 0f))
    }
    for (i in 0 until segments) {
      val b = (i * 2).toShort()
      indices.addAll(listOf(b, (b + 2).toShort(), (b + 3).toShort(), b, (b + 3).toShort(), (b + 1).toShort()))
    }
    // Top & bottom cap centers
    val topCenter = (verts.size / 8).toShort()
    verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
    val botCenter = (verts.size / 8).toShort()
    verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f))

    val capStart = (verts.size / 8).toShort()
    for (i in 0..segments) {
      val a = (i.toFloat() / segments) * (2f * PI.toFloat())
      val px = cos(a) * 0.5f
      val pz = sin(a) * 0.5f
      verts.addAll(listOf(px, 0.5f, pz, 0f, 1f, 0f, cos(a) * 0.5f + 0.5f, sin(a) * 0.5f + 0.5f))
      verts.addAll(listOf(px, -0.5f, pz, 0f, -1f, 0f, cos(a) * 0.5f + 0.5f, sin(a) * 0.5f + 0.5f))
    }
    for (i in 0 until segments) {
      val t0 = (capStart + i * 2).toShort()
      val t1 = (capStart + (i + 1) * 2).toShort()
      indices.addAll(listOf(topCenter, t1, t0))
      val b0 = (t0 + 1).toShort()
      val b1 = (t1 + 1).toShort()
      indices.addAll(listOf(botCenter, b0, b1))
    }
    return GpuMesh(verts.toFloatArray(), indices.toShortArray())
  }

  /** Unit sphere radius 0.5 centered at origin. */
  fun createSphere(stacks: Int = 10, slices: Int = 14): GpuMesh {
    val verts = ArrayList<Float>()
    val indices = ArrayList<Short>()
    for (i in 0..stacks) {
      val v = i.toFloat() / stacks
      val phi = v * PI.toFloat()
      val y = cos(phi) * 0.5f
      val r = sin(phi) * 0.5f
      val ny = cos(phi)
      val nr = sin(phi)
      for (j in 0..slices) {
        val u = j.toFloat() / slices
        val theta = u * 2f * PI.toFloat()
        val x = cos(theta) * r
        val z = sin(theta) * r
        verts.addAll(listOf(x, y, z, cos(theta) * nr, ny, sin(theta) * nr, u, v))
      }
    }
    val row = slices + 1
    for (i in 0 until stacks) {
      for (j in 0 until slices) {
        val a = (i * row + j).toShort()
        val b = ((i + 1) * row + j).toShort()
        val c = ((i + 1) * row + j + 1).toShort()
        val d = (i * row + j + 1).toShort()
        indices.addAll(listOf(a, b, c, a, c, d))
      }
    }
    return GpuMesh(verts.toFloatArray(), indices.toShortArray())
  }
}
