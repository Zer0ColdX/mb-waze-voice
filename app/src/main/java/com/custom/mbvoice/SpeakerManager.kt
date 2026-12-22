package com.custom.mbvoice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class SpeakerManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isSpeaking = false
    private var pendingText: String? = null

    private val scoReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val state = intent?.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
            if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED && pendingText != null) {
                val textToSpeak = pendingText ?: return
                pendingText = null
                // Изчакваме 1.2 сек. след като COMAND отвори линията, за да не изяде първата дума
                handler.postDelayed({
                    playTts(textToSpeak)
                }, 1200)
            }
        }
    }

    init {
        val filter = IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(scoReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            appContext.registerReceiver(scoReceiver, filter)
        }

        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale("bg", "BG"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setSpeechRate(0.95f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        releaseBluetoothChannel()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        releaseBluetoothChannel()
                    }
                })
                isTtsReady = true
            }
        }
    }

    fun speakThroughCar(text: String) {
        if (!isTtsReady || isSpeaking) return
        isSpeaking = true
        pendingText = text

        openBluetoothHfp()

        // Резервен таймер: ако колата не върне CONNECTED сигнал до 2.5 сек., произнасяме директно
        handler.postDelayed({
            val fallbackText = pendingText
            if (fallbackText != null) {
                pendingText = null
                playTts(fallbackText)
            }
        }, 2500)
    }

    private fun playTts(text: String) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        tts?.setAudioAttributes(attrs)

        val params = Bundle()
        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_VOICE_CALL)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "MB_WAZE_ALERT")

        // Аварийно освобождаване на канала след 6 сек., за да не държи музиката намалена
        handler.postDelayed({
            if (isSpeaking) releaseBluetoothChannel()
        }, 6000)
    }

    private fun openBluetoothHfp() {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val scoDevice = audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                }
                if (scoDevice != null) {
                    audioManager.setCommunicationDevice(scoDevice)
                }
            }
            @Suppress("DEPRECATION")
            audioManager.startBluetoothSco()
            @Suppress("DEPRECATION")
            audioManager.isBluetoothScoOn = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun releaseBluetoothChannel() {
        handler.postDelayed({
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                }
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = false
                @Suppress("DEPRECATION")
                audioManager.stopBluetoothSco()
                audioManager.mode = AudioManager.MODE_NORMAL
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isSpeaking = false
                pendingText = null
            }
        }, 400)
    }

    fun shutdown() {
        try {
            appContext.unregisterReceiver(scoReceiver)
        } catch (_: Exception) {}
        tts?.stop()
        tts?.shutdown()
    }
}

