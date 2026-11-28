package com.khoa.khoafy.player

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import com.khoa.khoafy.data.AppSettings

object AudioEffectsManager {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var latestSettings: AppSettings = AppSettings()

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId == currentSessionId && equalizer != null) {
            applyCurrentSettingsLocked()
            return
        }
        releaseLocked()
        currentSessionId = audioSessionId

        runCatching {
            equalizer = Equalizer(0, audioSessionId)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    true, 1,
                    false, 0,
                    true
                ).build()
                val dp = DynamicsProcessing(0, audioSessionId, config)
                val mbcBand = DynamicsProcessing.MbcBand(
                    true,
                    20000f,
                    3.0f,
                    80.0f,
                    2.6f,
                    -22.0f,
                    6.0f,
                    -90.0f,
                    1.0f,
                    3.5f,
                    1.5f
                )
                dp.setMbcBandAllChannelsTo(0, mbcBand)
                val limiter = DynamicsProcessing.Limiter(
                    true,
                    true,
                    0,
                    1.0f,
                    50.0f,
                    10.0f,
                    -1.0f,
                    0.0f
                )
                dp.setLimiterAllChannelsTo(limiter)
                dynamicsProcessing = dp
            }
        }

        if (dynamicsProcessing == null) {
            runCatching {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            }
        }

        applyCurrentSettingsLocked()
    }

    @Synchronized
    fun applySettings(settings: AppSettings) {
        latestSettings = settings
        applyCurrentSettingsLocked()
    }

    private fun applyCurrentSettingsLocked() {
        val s = latestSettings

        equalizer?.let { eq ->
            runCatching {
                eq.enabled = s.eqEnabled
                if (s.eqEnabled) {
                    val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val uiBands = if (s.eqBandsDb.size == 5) s.eqBandsDb else listOf(0, 0, 0, 0, 0)
                    for (b in 0 until numBands) {
                        val mappedIdx = if (numBands == 1) 0 else ((b * (uiBands.size - 1)) / (numBands - 1)).coerceIn(0, uiBands.lastIndex)
                        val targetMb = (uiBands[mappedIdx] * 100).coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(b.toShort(), targetMb)
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dynamicsProcessing != null) {
            runCatching {
                dynamicsProcessing?.enabled = s.volumeNormalization
            }
        } else {
            loudnessEnhancer?.let { le ->
                runCatching {
                    le.setTargetGain(if (s.volumeNormalization) 350 else 0)
                    le.enabled = s.volumeNormalization
                }
            }
        }
    }

    @Synchronized
    fun release() {
        releaseLocked()
    }

    private fun releaseLocked() {
        runCatching { equalizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        currentSessionId = 0
    }
}
