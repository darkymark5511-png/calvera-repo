package com.example.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class VoiceProfile(val baseHz: Float, val formantHz: Float, val radioFilter: Boolean) {
    CALDWELL_RADIO(195f, 1450f, true),
    LOW_MALE(110f, 900f, true),
    MID_MALE(142f, 1150f, true),
    MID_FEMALE(210f, 1550f, true),
    HIGH_FEMALE(255f, 1800f, true),
    SUSPECT_ROUGH(128f, 820f, false),
    CIVILIAN_BREATHY(230f, 1620f, false)
}

enum class SoundEffectId {
    SHOT_SMG,
    SHOT_RIFLE,
    SHOT_SHOTGUN,
    SHOT_SUPPRESSED,
    SHOT_SIDEARM,
    RELOAD_MAG,
    BOLT_RACK,
    FOOTSTEP_TILE,
    FOOTSTEP_CARPET,
    FOOTSTEP_WOOD,
    FOOTSTEP_CONCRETE,
    FOOTSTEP_METAL,
    FOOTSTEP_WET,
    DOOR_OPEN,
    DOOR_BREACH,
    ZIP_CUFF,
    GRENADE_PIN,
    FLASHBANG,
    GAS_HISS,
    HEARTBEAT,
    UI_CLICK,
    MEDKIT_BANDAGE,
    RADIO_MIC_CLICK,
    RADIO_SQUELCH,
    HEAVY_BREATHING,
    COMPLIANCE_SHOUT,
    VEST_RATTLE,
    GRENADE_BOUNCE,
    EXPLOSION_FRAG,
    TINNITUS,
    BLOOD_SPLATTER,
    LIMB_IMPACT
}

object AudioSynth {
    private const val SAMPLE_RATE = 22050
    private val cache = ConcurrentHashMap<String, ShortArray>()
    private val executor = Executors.newFixedThreadPool(3)
    @Volatile private var masterVol = 0.85f
    @Volatile private var sfxVol = 0.90f
    @Volatile private var ambVol = 0.65f
    @Volatile private var voiceVol = 0.90f
    @Volatile private var voiceEnabled = true
    @Volatile private var voiceDuckTimer = 0f
    @Volatile private var flashLowpassTimer = 0f
    @Volatile private var isAudioAvailable = true

    fun updateSettings(options: GameOptions) {
        masterVol = options.masterVol
        sfxVol = options.sfxVol
        ambVol = options.ambVol
        voiceVol = options.voiceVol
        voiceEnabled = options.voiceEnabled
    }

    fun stepTimers(dt: Float) {
        if (voiceDuckTimer > 0f) voiceDuckTimer = (voiceDuckTimer - dt).coerceAtLeast(0f)
        if (flashLowpassTimer > 0f) flashLowpassTimer = (flashLowpassTimer - dt).coerceAtLeast(0f)
    }

    fun playSfx(id: SoundEffectId, distanceM: Float = 0f, gainScale: Float = 1.0f) {
        if (!isAudioAvailable) return
        val atten = (1f / (1f + distanceM * 0.14f)).coerceIn(0.05f, 1f)
        val busScale = if (flashLowpassTimer > 0f && id != SoundEffectId.FLASHBANG) 0.45f else 1.0f
        val vol = (masterVol * sfxVol * atten * busScale * gainScale).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        if (id == SoundEffectId.FLASHBANG || id == SoundEffectId.TINNITUS) {
            flashLowpassTimer = 4.0f
        }
        val basePcm = cache.getOrPut("sfx_${id.name}") { synthesizeSfx(id) }
        val pcm = if (flashLowpassTimer > 0f && id != SoundEffectId.FLASHBANG && id != SoundEffectId.TINNITUS) {
            basePcm.copyOf().also { NativeBridge.processTinnitusLowpass(it, (flashLowpassTimer / 4.0f).coerceIn(0.2f, 0.95f)) }
        } else {
            basePcm
        }
        playBufferAsync(pcm, vol)
    }

    fun playFootstep(surfaceSound: String, stance: Stance, sprinting: Boolean, distanceM: Float = 0f) {
        val id = when (surfaceSound) {
            "TILE" -> SoundEffectId.FOOTSTEP_TILE
            "CARPET" -> SoundEffectId.FOOTSTEP_CARPET
            "WOOD" -> SoundEffectId.FOOTSTEP_WOOD
            "METAL" -> SoundEffectId.FOOTSTEP_METAL
            "WET" -> SoundEffectId.FOOTSTEP_WET
            else -> SoundEffectId.FOOTSTEP_CONCRETE
        }
        val stanceGain = stance.noiseMult * (if (sprinting) 1.25f else 0.85f)
        playSfx(id, distanceM = distanceM, gainScale = stanceGain.coerceIn(0.25f, 1.15f))
        if (sprinting && distanceM < 4f) {
            playSfx(SoundEffectId.VEST_RATTLE, distanceM = distanceM, gainScale = 0.45f)
        }
    }

    fun playVoiceLine(lineKey: String, profile: VoiceProfile) {
        if (!isAudioAvailable || !voiceEnabled) return
        val vol = masterVol * voiceVol
        if (vol <= 0.01f) return
        val seed = Rng.hashString(lineKey)
        voiceDuckTimer = 1.6f
        val cacheKey = "v_${profile.name}_$seed"
        val pcm = cache.getOrPut(cacheKey) { synthesizeGibberish(seed, profile) }
        playBufferAsync(pcm, vol)
    }

    fun getCurrentAmbienceGain(): Float {
        val duck = if (voiceDuckTimer > 0f) 0.398f else 1.0f // -8 dB when speaking
        val flash = if (flashLowpassTimer > 0f) 0.45f else 1.0f
        return masterVol * ambVol * duck * flash
    }

    fun synthesizeGibberish(seed: Long, profile: VoiceProfile): ShortArray {
        val rng = Rng(seed)
        val syllables = 4 + rng.nextInt(5)
        val sylSamples = (SAMPLE_RATE * 0.14f).toInt()
        val gapSamples = (SAMPLE_RATE * 0.03f).toInt()
        val total = syllables * (sylSamples + gapSamples)
        val out = ShortArray(total)
        var idx = 0
        var prev = 0f
        for (s in 0 until syllables) {
            val pitch = profile.baseHz * rng.nextRange(0.90f, 1.15f)
            val formant = profile.formantHz * rng.nextRange(0.82f, 1.22f)
            for (i in 0 until sylSamples) {
                val t = i.toFloat() / SAMPLE_RATE
                val env = sin(PI * (i.toFloat() / sylSamples)).toFloat()
                val glottal = sin(2.0 * PI * pitch * t).toFloat() * 0.6f +
                    sin(2.0 * PI * formant * t).toFloat() * 0.3f
                val breath = (rng.nextFloat() * 2f - 1f) * if (profile == VoiceProfile.CIVILIAN_BREATHY) 0.25f else 0.08f
                var sample = (glottal + breath) * env
                if (profile.radioFilter) {
                    // Bandpass-like smoothing + light static
                    sample = (sample - prev * 0.35f) * 0.78f + (rng.nextFloat() * 2f - 1f) * 0.035f
                    prev = sample
                }
                if (idx < out.size) {
                    out[idx++] = (sample.coerceIn(-1f, 1f) * 26000f).toInt().toShort()
                }
            }
            idx = (idx + gapSamples).coerceAtMost(out.size)
        }
        return out
    }

    fun synthesizeSfx(id: SoundEffectId): ShortArray {
        val rng = Rng(id.ordinal.toLong() * 7919L + 17L)
        return when (id) {
            SoundEffectId.SHOT_SMG, SoundEffectId.SHOT_SIDEARM -> makeGunshot(rng, 0.24f, 130f, 0.75f, false)
            SoundEffectId.SHOT_RIFLE -> makeGunshot(rng, 0.36f, 105f, 0.95f, false)
            SoundEffectId.SHOT_SHOTGUN -> makeGunshot(rng, 0.45f, 75f, 1.0f, false)
            SoundEffectId.SHOT_SUPPRESSED -> makeGunshot(rng, 0.16f, 180f, 0.42f, true)
            SoundEffectId.RELOAD_MAG -> makeClick(rng, 0.08f, 950f)
            SoundEffectId.BOLT_RACK -> makeClick(rng, 0.13f, 640f)
            SoundEffectId.FOOTSTEP_TILE -> makeSurfaceStep(rng, 0.095f, 420f, 0.35f, 0.55f)
            SoundEffectId.FOOTSTEP_CONCRETE -> makeSurfaceStep(rng, 0.105f, 195f, 0.50f, 0.52f)
            SoundEffectId.FOOTSTEP_CARPET -> makeSurfaceStep(rng, 0.09f, 92f, 0.32f, 0.18f)
            SoundEffectId.FOOTSTEP_WOOD -> makeSurfaceStep(rng, 0.125f, 145f, 0.58f, 0.32f)
            SoundEffectId.FOOTSTEP_METAL -> makeSurfaceStep(rng, 0.135f, 520f, 0.72f, 0.48f)
            SoundEffectId.FOOTSTEP_WET -> makeSurfaceStep(rng, 0.145f, 340f, 0.25f, 0.85f)
            SoundEffectId.DOOR_OPEN -> makeClick(rng, 0.16f, 320f)
            SoundEffectId.DOOR_BREACH -> makeGunshot(rng, 0.42f, 65f, 0.9f, false)
            SoundEffectId.ZIP_CUFF -> makeClick(rng, 0.11f, 1400f)
            SoundEffectId.GRENADE_PIN -> makeClick(rng, 0.07f, 1850f)
            SoundEffectId.FLASHBANG -> makeFlashbang(rng)
            SoundEffectId.GAS_HISS -> makeNoiseBurst(rng, 0.65f, 0.32f)
            SoundEffectId.HEARTBEAT -> makeHeartbeat()
            SoundEffectId.UI_CLICK -> makeClick(rng, 0.03f, 1100f)
            SoundEffectId.MEDKIT_BANDAGE -> makeBandageFoley(rng)
            SoundEffectId.RADIO_MIC_CLICK -> makeClick(rng, 0.045f, 2250f)
            SoundEffectId.RADIO_SQUELCH -> makeNoiseBurst(rng, 0.14f, 0.42f)
            SoundEffectId.HEAVY_BREATHING -> makeHeavyBreathing(rng)
            SoundEffectId.COMPLIANCE_SHOUT -> makeNoiseBurst(rng, 0.26f, 0.48f)
            SoundEffectId.VEST_RATTLE -> makeNoiseBurst(rng, 0.11f, 0.28f)
            SoundEffectId.GRENADE_BOUNCE -> makeGrenadeBounce(rng)
            SoundEffectId.EXPLOSION_FRAG -> makeExplosionFrag(rng)
            SoundEffectId.TINNITUS -> makeTinnitus(rng)
            SoundEffectId.BLOOD_SPLATTER -> makeSurfaceStep(rng, 0.14f, 160f, 0.18f, 0.82f)
            SoundEffectId.LIMB_IMPACT -> makeSurfaceStep(rng, 0.16f, 110f, 0.42f, 0.68f)
        }
    }

    private fun makeGrenadeBounce(rng: Rng): ShortArray {
        val count = (SAMPLE_RATE * 0.09f).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 48f)
            val ring = sin(2.0 * PI * 1420.0 * t).toFloat() * 0.55f +
                sin(2.0 * PI * 2760.0 * t).toFloat() * 0.25f +
                (rng.nextFloat() * 2f - 1f) * 0.25f
            buf[i] = (ring * env * 23000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return buf
    }

    private fun makeExplosionFrag(rng: Rng): ShortArray {
        val durSec = 1.65f
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val blastEnv = exp(-t * 5.2f)
            val rumbleEnv = exp(-t * 2.1f)
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.68f + noise * 0.32f
            val sub = sin(2.0 * PI * 46.0 * exp(-t * 2.5f) * t).toFloat() * 0.72f
            val crack = if (t < 0.12f) noise * exp(-t * 24f) * 0.65f else 0f
            val raw = lp * blastEnv * 0.85f + sub * rumbleEnv + crack
            buf[i] = (raw.coerceIn(-1f, 1f) * 31000f).toInt().toShort()
        }
        return buf
    }

    private fun makeTinnitus(rng: Rng): ShortArray {
        val durSec = 3.6f
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 0.82f) * 0.24f
            val tone = sin(2.0 * PI * 3750.0 * t).toFloat() + sin(2.0 * PI * 3910.0 * t).toFloat() * 0.3f
            val hiss = (rng.nextFloat() * 2f - 1f) * 0.04f
            buf[i] = ((tone + hiss) * env * 26000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return buf
    }

    private fun makeGunshot(rng: Rng, durSec: Float, punchHz: Float, gain: Float, suppressed: Boolean): ShortArray {
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val transient = exp(-t * if (suppressed) 42f else 22f)
            val tail = exp(-t * if (suppressed) 18f else 7.5f)
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * (if (suppressed) 0.72f else 0.35f) + noise * (if (suppressed) 0.28f else 0.65f)
            val sub = sin(2.0 * PI * punchHz * exp(-t * 14f) * t).toFloat() * 0.65f
            val raw = (lp * transient + sub * tail) * gain
            buf[i] = (raw.coerceIn(-1f, 1f) * 30000f).toInt().toShort()
        }
        return buf
    }

    private fun makeFlashbang(rng: Rng): ShortArray {
        val durSec = 4.0f
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val bang = if (t < 0.35f) (rng.nextFloat() * 2f - 1f) * exp(-t * 14f) else 0f
            val tinnitusEnv = exp(-t * 0.95f) * 0.22f
            val tinnitus = sin(2.0 * PI * 3600.0 * t).toFloat() * tinnitusEnv
            buf[i] = ((bang + tinnitus).coerceIn(-1f, 1f) * 29000f).toInt().toShort()
        }
        return buf
    }

    private fun makeClick(rng: Rng, durSec: Float, toneHz: Float): ShortArray {
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 36f)
            val s = (sin(2.0 * PI * toneHz * t).toFloat() * 0.5f + (rng.nextFloat() * 2f - 1f) * 0.5f) * env
            buf[i] = (s.coerceIn(-1f, 1f) * 24000f).toInt().toShort()
        }
        return buf
    }

    private fun makeSurfaceStep(rng: Rng, durSec: Float, bodyHz: Float, toneWeight: Float, noiseWeight: Float): ShortArray {
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 25f)
            val tone = (sin(2.0 * PI * bodyHz * t) + 0.35 * sin(2.0 * PI * (bodyHz * 1.9f) * t)).toFloat()
            val n = rng.nextFloat() * 2f - 1f
            lp = lp * 0.45f + n * 0.55f
            val s = (tone * toneWeight + lp * noiseWeight) * env
            buf[i] = (s.coerceIn(-1f, 1f) * 19500f).toInt().toShort()
        }
        return buf
    }

    private fun makeBandageFoley(rng: Rng): ShortArray {
        val count = (SAMPLE_RATE * 0.42f).toInt()
        val buf = ShortArray(count)
        var prev = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin(PI * (i.toFloat() / count)).toFloat() * (0.65f + 0.35f * sin(2.0 * PI * 9.0 * t).toFloat())
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.65f
            prev = n
            buf[i] = (hp * env * 0.42f * 24000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return buf
    }

    private fun makeHeavyBreathing(rng: Rng): ShortArray {
        val count = (SAMPLE_RATE * 0.65f).toInt()
        val buf = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin(PI * (i.toFloat() / count)).toFloat() * exp(-t * 1.4f)
            val n = rng.nextFloat() * 2f - 1f
            lp = lp * 0.78f + n * 0.22f
            buf[i] = (lp * env * 0.55f * 22000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return buf
    }

    private fun makeNoiseBurst(rng: Rng, durSec: Float, amp: Float): ShortArray {
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin(PI * (i.toFloat() / count)).toFloat()
            val s = (rng.nextFloat() * 2f - 1f) * env * amp
            buf[i] = (s.coerceIn(-1f, 1f) * 22000f).toInt().toShort()
        }
        return buf
    }

    private fun makeHeartbeat(): ShortArray {
        val durSec = 0.45f
        val count = (SAMPLE_RATE * durSec).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val p1 = exp(-((t - 0.06f) * 32f) * ((t - 0.06f) * 32f))
            val p2 = exp(-((t - 0.22f) * 28f) * ((t - 0.22f) * 28f)) * 0.7f
            val s = sin(2.0 * PI * 54.0 * t).toFloat() * (p1 + p2)
            buf[i] = (s.coerceIn(-1f, 1f) * 24000f).toInt().toShort()
        }
        return buf
    }

    private fun playBufferAsync(pcm: ShortArray, volume: Float) {
        executor.execute {
            try {
                val byteSize = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize.coerceAtLeast(2048))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume.coerceIn(0f, 1f))
                track.play()
                val sleepMs = (pcm.size * 1000L / SAMPLE_RATE) + 40L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                isAudioAvailable = false
            }
        }
    }
}
