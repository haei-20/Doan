package com.example.drivingassistant.service

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.example.drivingassistant.data.model.WarningSeverity
import java.util.Locale

class WarningNotifier(
    context: Context
) : TextToSpeech.OnInitListener, WarningPlayer {

    private val appContext = context.applicationContext

    private val textToSpeech =
        TextToSpeech(appContext, this)

    private var ttsReady = false

    // Tắt thì chỉ rung, không đọc (theo Cài đặt của người dùng)
    override var voiceEnabled = true

    private val lastWarningTimes =
        mutableMapOf<String, Long>()

    override fun onInit(status: Int) {

        if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            return
        }

        val vietnameseResult =
            textToSpeech.setLanguage(
                Locale.forLanguageTag("vi-VN")
            )

        if (
            vietnameseResult == TextToSpeech.LANG_MISSING_DATA ||
            vietnameseResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            val defaultResult =
                textToSpeech.setLanguage(
                    Locale.getDefault()
                )

            ttsReady =
                defaultResult != TextToSpeech.LANG_MISSING_DATA &&
                        defaultResult != TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            ttsReady = true
        }
    }

    // Mặc định cooldownMs (5000 ms) khai báo ở WarningPlayer
    override fun notifyWarning(
        warningKey: String,
        message: String,
        severity: WarningSeverity,
        cooldownMs: Long
    ): Boolean {

        val currentTime =
            SystemClock.elapsedRealtime()

        val lastTime =
            lastWarningTimes[warningKey] ?: 0L

        if (currentTime - lastTime < cooldownMs) {
            return false
        }

        lastWarningTimes[warningKey] = currentTime

        if (ttsReady && voiceEnabled) {
            // Cảnh báo nguy hiểm ngắt câu đang đọc;
            // thông báo thường (biển báo...) đọc nối tiếp, không cắt ngang nhau
            textToSpeech.speak(
                message,
                if (severity == WarningSeverity.DANGER) {
                    TextToSpeech.QUEUE_FLUSH
                } else {
                    TextToSpeech.QUEUE_ADD
                },
                null,
                warningKey
            )
        }

        if (severity == WarningSeverity.DANGER) {
            vibrate(severity)
        }

        return true
    }

    private fun vibrate(
        severity: WarningSeverity
    ) {
        val vibrator: Vibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

                val vibratorManager =
                    appContext.getSystemService(
                        Context.VIBRATOR_MANAGER_SERVICE
                    ) as VibratorManager

                vibratorManager.defaultVibrator

            } else {

                @Suppress("DEPRECATION")
                appContext.getSystemService(
                    Context.VIBRATOR_SERVICE
                ) as Vibrator
            }

        if (!vibrator.hasVibrator()) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            when (severity) {

                WarningSeverity.ATTENTION -> {
                    vibrator.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(
                                0,
                                650
                            ),
                            intArrayOf(
                                0,
                                255
                            ),
                            -1
                        )
                    )
                }

                WarningSeverity.DANGER -> {
                    vibrator.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(
                                0,
                                550,
                                450,
                                550
                            ),
                            intArrayOf(
                                0,
                                255,
                                0,
                                255
                            ),
                            -1
                        )
                    )
                }
            }

        } else {

            @Suppress("DEPRECATION")
            when (severity) {

                WarningSeverity.ATTENTION -> {
                    vibrator.vibrate(
                        longArrayOf(
                            0,
                            650
                        ),
                        -1
                    )
                }

                WarningSeverity.DANGER -> {
                    vibrator.vibrate(
                        longArrayOf(
                            0,
                            550,
                            450,
                            550
                        ),
                        -1
                    )
                }
            }
        }
    }

    override fun release() {
        textToSpeech.stop()
        textToSpeech.shutdown()
    }
}