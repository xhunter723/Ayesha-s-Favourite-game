package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
  M416_FIRE,
  KAR98K_FIRE,
  KAR98K_BOLT,
  P1911_FIRE,
  RELOAD,
  EMPTY_CLICK,
  HITMARKER,
  HEADSHOT,
  GRENADE_THROW,
  GRENADE_BOUNCE,
  EXPLOSION,
  FOOTSTEP,
  PICKUP,
}

interface SoundDispatcher {
  fun play(effect: SoundEffect, volume: Float = 1.0f)
}

object NoOpSoundDispatcher : SoundDispatcher {
  override fun play(effect: SoundEffect, volume: Float) = Unit
}

class TacticalAudioEngine(private val context: Context) : SoundDispatcher {
  private val sampleRate = 22050
  private var soundPool: SoundPool? = null
  private val soundIds = HashMap<SoundEffect, Int>()
  @Volatile private var isReady = false
  @Volatile var isMuted = false

  fun initializeAsync() {
    if (soundPool != null) return
    val attrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attrs).build()
    soundPool = pool

    Thread {
      try {
        val dir = File(context.cacheDir, "tactical_sfx").apply { mkdirs() }
        for (effect in SoundEffect.entries) {
          val file = File(dir, "${effect.name.lowercase()}.wav")
          val pcm = synthesizeEffect(effect)
          writeWavFile(file, pcm, sampleRate)
          val id = pool.load(file.absolutePath, 1)
          soundIds[effect] = id
        }
        isReady = true
      } catch (_: Throwable) {
        isReady = false
      }
    }.start()
  }

  override fun play(effect: SoundEffect, volume: Float) {
    if (isMuted || !isReady) return
    val pool = soundPool ?: return
    val id = soundIds[effect] ?: return
    val rate =
      when (effect) {
        SoundEffect.M416_FIRE,
        SoundEffect.FOOTSTEP -> 0.96f + Random.nextFloat() * 0.08f
        else -> 1.0f
      }
    val v = volume.coerceIn(0f, 1f)
    pool.play(id, v, v, 1, 0, rate)
  }

  fun release() {
    isReady = false
    soundPool?.release()
    soundPool = null
    soundIds.clear()
  }

  private fun synthesizeEffect(effect: SoundEffect): ShortArray {
    val rng = Random(effect.ordinal * 7919 + 42)
    return when (effect) {
      SoundEffect.M416_FIRE -> {
        val n = (sampleRate * 0.16f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val punch = sin(2.0 * PI * (190.0 * exp(-t * 28.0) + 65.0) * t).toFloat() * exp(-t * 36f)
          val crack = (rng.nextFloat() * 2f - 1f) * exp(-t * 26f)
          val tail = (rng.nextFloat() * 2f - 1f) * 0.25f * exp(-t * 11f)
          clampSample((punch * 0.55f + crack * 0.75f + tail) * 0.85f)
        }
      }
      SoundEffect.KAR98K_FIRE -> {
        val n = (sampleRate * 0.42f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val boom = sin(2.0 * PI * (140.0 * exp(-t * 16.0) + 42.0) * t).toFloat() * exp(-t * 11f)
          val crack = (rng.nextFloat() * 2f - 1f) * exp(-t * 18f)
          val echo = (rng.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 5.2f)
          clampSample((boom * 0.75f + crack * 0.8f + echo) * 0.92f)
        }
      }
      SoundEffect.KAR98K_BOLT -> {
        val n = (sampleRate * 0.26f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val click1 = if (t < 0.05f) (rng.nextFloat() * 2f - 1f) * exp(-t * 70f) else 0f
          val slide =
            if (t in 0.06f..0.15f) sin(2.0 * PI * 1450.0 * t).toFloat() * 0.25f else 0f
          val lock =
            if (t > 0.16f) sin(2.0 * PI * 2100.0 * t).toFloat() * exp(-(t - 0.16f) * 55f) else 0f
          clampSample((click1 + slide + lock) * 0.7f)
        }
      }
      SoundEffect.P1911_FIRE -> {
        val n = (sampleRate * 0.14f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val snap = sin(2.0 * PI * (240.0 * exp(-t * 32.0) + 80.0) * t).toFloat() * exp(-t * 38f)
          val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 30f)
          clampSample((snap * 0.6f + noise * 0.7f) * 0.85f)
        }
      }
      SoundEffect.RELOAD -> {
        val n = (sampleRate * 0.30f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val c1 = sin(2.0 * PI * 1100.0 * t).toFloat() * exp(-t * 60f)
          val c2 =
            if (t > 0.14f) sin(2.0 * PI * 1700.0 * t).toFloat() * exp(-(t - 0.14f) * 45f) else 0f
          clampSample((c1 * 0.55f + c2 * 0.65f) * 0.75f)
        }
      }
      SoundEffect.EMPTY_CLICK -> {
        val n = (sampleRate * 0.06f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          clampSample(sin(2.0 * PI * 2400.0 * t).toFloat() * exp(-t * 95f) * 0.65f)
        }
      }
      SoundEffect.HITMARKER -> {
        val n = (sampleRate * 0.065f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val tick = sin(2.0 * PI * 1850.0 * t).toFloat() * exp(-t * 68f)
          val crisp = (rng.nextFloat() * 2f - 1f) * 0.25f * exp(-t * 80f)
          clampSample((tick + crisp) * 0.78f)
        }
      }
      SoundEffect.HEADSHOT -> {
        val n = (sampleRate * 0.18f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val ping =
            (sin(2.0 * PI * 2650.0 * t) + 0.6 * sin(2.0 * PI * 3980.0 * t)).toFloat() *
              exp(-t * 22f)
          val crunch = (rng.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 50f)
          clampSample((ping * 0.55f + crunch) * 0.85f)
        }
      }
      SoundEffect.GRENADE_THROW -> {
        val n = (sampleRate * 0.18f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val whoosh = (rng.nextFloat() * 2f - 1f) * sin(PI * (t / 0.18f)).toFloat() * 0.5f
          val pin = sin(2.0 * PI * 3200.0 * t).toFloat() * exp(-t * 60f) * 0.45f
          clampSample(whoosh + pin)
        }
      }
      SoundEffect.GRENADE_BOUNCE -> {
        val n = (sampleRate * 0.08f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          clampSample(sin(2.0 * PI * 920.0 * t).toFloat() * exp(-t * 48f) * 0.6f)
        }
      }
      SoundEffect.EXPLOSION -> {
        val n = (sampleRate * 0.75f).toInt()
        var lp = 0f
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val sub = sin(2.0 * PI * (95.0 * exp(-t * 6.0) + 28.0) * t).toFloat() * exp(-t * 4.5f)
          val white = rng.nextFloat() * 2f - 1f
          lp = lp * 0.72f + white * 0.28f
          val blast = lp * exp(-t * 3.8f)
          clampSample((sub * 0.85f + blast * 0.9f) * 0.96f)
        }
      }
      SoundEffect.FOOTSTEP -> {
        val n = (sampleRate * 0.07f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val thud = sin(2.0 * PI * 115.0 * t).toFloat() * exp(-t * 55f)
          val grit = (rng.nextFloat() * 2f - 1f) * 0.2f * exp(-t * 70f)
          clampSample((thud * 0.45f + grit) * 0.55f)
        }
      }
      SoundEffect.PICKUP -> {
        val n = (sampleRate * 0.22f).toInt()
        ShortArray(n) { i ->
          val t = i.toFloat() / sampleRate
          val freq = if (t < 0.1f) 780.0 else 1180.0
          clampSample(sin(2.0 * PI * freq * t).toFloat() * exp(-t * 14f) * 0.6f)
        }
      }
    }
  }

  private fun clampSample(v: Float): Short {
    val s = (v.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt()
    return s.toShort()
  }

  private fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int) {
    val dataSize = samples.size * 2
    val out = ByteArrayOutputStream(44 + dataSize)
    fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
    fun writeIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
      out.write((v shr 16) and 0xFF)
      out.write((v shr 24) and 0xFF)
    }
    fun writeShortLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
    }

    writeStr("RIFF")
    writeIntLE(36 + dataSize)
    writeStr("WAVE")
    writeStr("fmt ")
    writeIntLE(16)
    writeShortLE(1) // PCM
    writeShortLE(1) // Mono
    writeIntLE(sampleRate)
    writeIntLE(sampleRate * 2)
    writeShortLE(2)
    writeShortLE(16)
    writeStr("data")
    writeIntLE(dataSize)
    for (s in samples) {
      writeShortLE(s.toInt())
    }
    FileOutputStream(file).use { it.write(out.toByteArray()) }
  }
}
