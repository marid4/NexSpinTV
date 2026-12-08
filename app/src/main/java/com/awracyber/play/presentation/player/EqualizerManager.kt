package com.awracyber.play.presentation.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import com.awracyber.play.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class EqPreset(
    val name: String,
    val bandsDb: List<Int>
)

@Singleton
class EqualizerManager @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var audioEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var attachedSessionId: Int = 0

    val bandLabels = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")

    val reverbNames = listOf(
        0 to "Off",
        PresetReverb.PRESET_SMALLROOM.toInt() to "Small Room",
        PresetReverb.PRESET_MEDIUMROOM.toInt() to "Medium Room",
        PresetReverb.PRESET_LARGEROOM.toInt() to "Large Room",
        PresetReverb.PRESET_MEDIUMHALL.toInt() to "Medium Hall",
        PresetReverb.PRESET_LARGEHALL.toInt() to "Large Hall",
        PresetReverb.PRESET_PLATE.toInt() to "Plate"
    )

    val presets: List<EqPreset> = listOf(
        EqPreset("Flat", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
        EqPreset("Bass Boost", listOf(8, 7, 5, 3, 1, 0, 0, 0, 0, 0)),
        EqPreset("Treble Boost", listOf(0, 0, 0, 0, 0, 2, 4, 6, 7, 8)),
        EqPreset("Vocal", listOf(-3, -2, -1, 1, 4, 5, 4, 2, 0, -1)),
        EqPreset("Rock", listOf(5, 4, 2, 0, -1, 1, 3, 4, 5, 5)),
        EqPreset("Pop", listOf(-1, 1, 3, 4, 3, 0, -1, 1, 3, 4)),
        EqPreset("Jazz", listOf(4, 3, 1, 2, -2, -2, 0, 2, 3, 4)),
        EqPreset("Classical", listOf(5, 4, 3, 1, -1, -1, 0, 2, 4, 5)),
        EqPreset("EDM", listOf(7, 6, 3, 0, -2, 1, 3, 5, 6, 7)),
        EqPreset("Hip-Hop", listOf(7, 6, 4, 1, -1, -1, 1, 2, 3, 4)),
        EqPreset("R&B / Soul", listOf(5, 6, 3, 1, -1, 1, 3, 3, 2, 2)),
        EqPreset("Acoustic", listOf(3, 2, 1, 1, 2, 2, 3, 3, 2, 1)),
        EqPreset("Metal", listOf(6, 4, 0, -2, -1, 1, 4, 6, 5, 4)),
        EqPreset("Cyberpunk Neon", listOf(8, 6, 2, -2, 0, 3, 5, 7, 8, 6)),
        EqPreset("Late Night", listOf(-4, -2, 0, 2, 3, 3, 2, 1, -1, -3))
    )

    fun attachAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == attachedSessionId) return
        attachedSessionId = sessionId
        runCatching {
            audioEqualizer?.release()
            audioEqualizer = Equalizer(0, sessionId)
        }
        runCatching {
            bassBoost?.release()
            bassBoost = BassBoost(0, sessionId)
        }
        runCatching {
            virtualizer?.release()
            virtualizer = Virtualizer(0, sessionId)
        }
        runCatching {
            loudnessEnhancer?.release()
            loudnessEnhancer = LoudnessEnhancer(sessionId)
        }
        runCatching {
            presetReverb?.release()
            presetReverb = PresetReverb(0, sessionId)
        }
        scope.launch {
            val s = settingsRepository.settings.first()
            applyToHardware(s.eqEnabled, s.eqBandLevelsDb)
            applyDspEffects(
                bassStrength = s.bassBoostStrength,
                virtualizerStrength = s.virtualizerStrength,
                loudnessMb = s.loudnessGainMb,
                reverbPreset = s.reverbPreset
            )
        }
    }

    fun applyToHardware(enabled: Boolean, bandsDb: List<Int>) {
        val eq = audioEqualizer ?: return
        runCatching {
            eq.enabled = enabled
            if (!enabled) return
            val numHwBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            for (hwIdx in 0 until numHwBands) {
                val mappedIdx = ((hwIdx.toFloat() / numHwBands.coerceAtLeast(1)) * 10f)
                    .roundToInt()
                    .coerceIn(0, 9)
                val db = bandsDb.getOrElse(mappedIdx) { 0 }.coerceIn(-12, 12)
                val milliBel = (db * 100).coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(hwIdx.toShort(), milliBel)
            }
        }
    }

    fun applyDspEffects(
        bassStrength: Int,
        virtualizerStrength: Int,
        loudnessMb: Int,
        reverbPreset: Int
    ) {
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = bassStrength > 0
                if (bb.strengthSupported && bassStrength > 0) {
                    bb.setStrength(bassStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { vz ->
                vz.enabled = virtualizerStrength > 0
                if (vz.strengthSupported && virtualizerStrength > 0) {
                    vz.setStrength(virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                le.enabled = loudnessMb > 0
                if (loudnessMb > 0) {
                    le.setTargetGain(loudnessMb.coerceIn(0, 1000))
                }
            }
        }
        runCatching {
            presetReverb?.let { pr ->
                pr.enabled = reverbPreset > 0
                if (reverbPreset > 0) {
                    pr.preset = reverbPreset.toShort()
                }
            }
        }
    }
}
