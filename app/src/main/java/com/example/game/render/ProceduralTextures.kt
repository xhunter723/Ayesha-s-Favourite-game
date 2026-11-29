package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.world.MaterialKind

object ProceduralTextures {

  fun loadAllTextures(): Map<MaterialKind, Int> {
    val map = HashMap<MaterialKind, Int>()
    map[MaterialKind.CONCRETE_FLOOR] = uploadBitmap(createConcreteFloorBitmap())
    map[MaterialKind.WAREHOUSE_WALL] = uploadBitmap(createWarehouseWallBitmap())
    map[MaterialKind.CONTAINER_BLUE] = uploadBitmap(createContainerBitmap(Color.rgb(34, 88, 152), Color.rgb(22, 58, 104), "AYESHA"))
    map[MaterialKind.CONTAINER_RED] = uploadBitmap(createContainerBitmap(Color.rgb(162, 46, 46), Color.rgb(108, 28, 28), "CARGO"))
    map[MaterialKind.CONTAINER_OLIVE] = uploadBitmap(createContainerBitmap(Color.rgb(74, 94, 58), Color.rgb(48, 64, 36), "TDM-04"))
    map[MaterialKind.CONTAINER_AMBER] = uploadBitmap(createContainerBitmap(Color.rgb(186, 122, 34), Color.rgb(128, 80, 18), "SUPPLY"))
    map[MaterialKind.WOOD_CRATE] = uploadBitmap(createWoodCrateBitmap())
    map[MaterialKind.STEEL_BEAM] = uploadBitmap(createSteelBitmap())
    map[MaterialKind.CATWALK_DECK] = uploadBitmap(createCatwalkBitmap())
    map[MaterialKind.CONCRETE_BARRIER] = uploadBitmap(createBarrierBitmap())
    map[MaterialKind.BARREL_HAZARD] = uploadBitmap(createBarrelBitmap())
    map[MaterialKind.CEILING_LAMP] = uploadBitmap(createSolidBitmap(Color.rgb(255, 232, 185)))
    map[MaterialKind.SKYLIGHT] = uploadBitmap(createSolidBitmap(Color.rgb(48, 62, 82)))
    return map
  }

  fun createSolidWhiteTexture(): Int = uploadBitmap(createSolidBitmap(Color.WHITE))

  private fun uploadBitmap(bmp: Bitmap): Int {
    val texIds = IntArray(1)
    GLES20.glGenTextures(1, texIds, 0)
    val id = texIds[0]
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    bmp.recycle()
    return id
  }

  private fun createSolidBitmap(color: Int): Bitmap {
    val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(color)
    return bmp
  }

  private fun createConcreteFloorBitmap(): Bitmap {
    val s = 256
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(74, 78, 84))

    val paint = Paint()
    // Subtle concrete aggregate noise
    var seed = 1337
    for (i in 0 until 1800) {
      seed = (seed * 1103515245 + 12345) and 0x7fffffff
      val x = (seed % s).toFloat()
      seed = (seed * 1103515245 + 12345) and 0x7fffffff
      val y = (seed % s).toFloat()
      val shade = 62 + (seed % 32)
      paint.color = Color.rgb(shade, shade + 2, shade + 5)
      c.drawRect(x, y, x + 3f, y + 3f, paint)
    }

    // Concrete tile expansion seams
    paint.color = Color.rgb(42, 46, 52)
    paint.strokeWidth = 4f
    c.drawLine(0f, 0f, s.toFloat(), 0f, paint)
    c.drawLine(0f, 0f, 0f, s.toFloat(), paint)
    c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), paint)
    c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, paint)

    // Subtle highlight edge
    paint.color = Color.rgb(92, 96, 104)
    paint.strokeWidth = 1.5f
    c.drawLine(3f, 3f, s.toFloat(), 3f, paint)
    return bmp
  }

  private fun createWarehouseWallBitmap(): Bitmap {
    val s = 256
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(58, 64, 72))
    val p = Paint()

    // Vertical corrugated ribs
    for (x in 0 until s step 16) {
      p.color = Color.rgb(46, 51, 58)
      c.drawRect(x.toFloat(), 0f, (x + 6).toFloat(), s.toFloat(), p)
      p.color = Color.rgb(72, 79, 88)
      c.drawRect((x + 6).toFloat(), 0f, (x + 9).toFloat(), s.toFloat(), p)
    }
    // Lower concrete dado band
    p.color = Color.rgb(76, 78, 82)
    c.drawRect(0f, s * 0.72f, s.toFloat(), s.toFloat(), p)

    // Hazard amber stripe
    p.color = Color.rgb(212, 148, 28)
    c.drawRect(0f, s * 0.69f, s.toFloat(), s * 0.73f, p)
    return bmp
  }

  private fun createContainerBitmap(baseColor: Int, shadowColor: Int, label: String): Bitmap {
    val s = 256
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(baseColor)
    val p = Paint()

    // Corrugated steel ribs
    for (x in 0 until s step 16) {
      p.color = shadowColor
      c.drawRect(x.toFloat(), 12f, (x + 7).toFloat(), (s - 12).toFloat(), p)
    }
    // Steel top/bottom frame rails
    p.color = shadowColor
    c.drawRect(0f, 0f, s.toFloat(), 16f, p)
    c.drawRect(0f, (s - 16).toFloat(), s.toFloat(), s.toFloat(), p)

    // Stenciled cargo ID plate
    p.color = Color.argb(210, 240, 242, 245)
    p.textSize = 26f
    p.isFakeBoldText = true
    c.drawText(label, 28f, 64f, p)
    return bmp
  }

  private fun createWoodCrateBitmap(): Bitmap {
    val s = 256
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(142, 102, 58))
    val p = Paint()

    // Wood planks
    p.color = Color.rgb(118, 82, 44)
    for (y in 0 until s step 32) {
      c.drawRect(0f, y.toFloat(), s.toFloat(), (y + 3).toFloat(), p)
    }
    // Outer wooden frame
    p.style = Paint.Style.STROKE
    p.strokeWidth = 22f
    p.color = Color.rgb(96, 66, 34)
    c.drawRect(11f, 11f, (s - 11).toFloat(), (s - 11).toFloat(), p)
    // Diagonal brace
    p.strokeWidth = 18f
    c.drawLine(18f, 18f, (s - 18).toFloat(), (s - 18).toFloat(), p)
    return bmp
  }

  private fun createSteelBitmap(): Bitmap {
    val s = 128
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(66, 74, 86))
    val p = Paint()
    p.color = Color.rgb(48, 54, 64)
    p.strokeWidth = 4f
    c.drawLine(0f, s * 0.25f, s.toFloat(), s * 0.25f, p)
    c.drawLine(0f, s * 0.75f, s.toFloat(), s * 0.75f, p)
    p.color = Color.rgb(96, 106, 120)
    for (y in 16 until s step 32) {
      c.drawCircle(16f, y.toFloat(), 3.5f, p)
      c.drawCircle((s - 16).toFloat(), y.toFloat(), 3.5f, p)
    }
    return bmp
  }

  private fun createCatwalkBitmap(): Bitmap {
    val s = 128
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(54, 62, 72))
    val p = Paint()
    p.color = Color.rgb(86, 98, 112)
    p.strokeWidth = 3f
    for (i in 0 until s step 16) {
      c.drawLine(i.toFloat(), 0f, (i + 16).toFloat(), s.toFloat(), p)
      c.drawLine((i + 16).toFloat(), 0f, i.toFloat(), s.toFloat(), p)
    }
    return bmp
  }

  private fun createBarrierBitmap(): Bitmap {
    val s = 128
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(122, 126, 130))
    val p = Paint()
    // Warning chevrons on top band
    p.color = Color.rgb(225, 165, 25)
    c.drawRect(0f, 0f, s.toFloat(), 26f, p)
    p.color = Color.rgb(30, 32, 36)
    for (x in -32 until s step 32) {
      c.drawLine(x.toFloat(), 0f, (x + 20).toFloat(), 26f, p)
    }
    return bmp
  }

  private fun createBarrelBitmap(): Bitmap {
    val s = 128
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Color.rgb(156, 44, 34))
    val p = Paint()
    p.color = Color.rgb(225, 175, 42)
    c.drawRect(0f, 44f, s.toFloat(), 84f, p)
    p.color = Color.rgb(38, 38, 42)
    c.drawRect(0f, 36f, s.toFloat(), 44f, p)
    c.drawRect(0f, 84f, s.toFloat(), 92f, p)
    return bmp
  }
}
