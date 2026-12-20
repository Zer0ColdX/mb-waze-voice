package com.custom.mbvoice

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WazeAlertService : AccessibilityService() {

    private var speakerManager: SpeakerManager? = null
    private var lastAlertPhrase = ""
    private var lastAlertTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        speakerManager = SpeakerManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow ?: return
        val texts = mutableListOf<String>()
        collectTexts(rootNode, texts)

        val fullScreenText = texts.joinToString(" ").lowercase()
        val phraseToSpeak = detectAlertPhrase(fullScreenText) ?: return

        val now = System.currentTimeMillis()
        if (phraseToSpeak == lastAlertPhrase && (now - lastAlertTime) < 45_000) {
            return
        }

        lastAlertPhrase = phraseToSpeak
        lastAlertTime = now
        speakerManager?.speakThroughCar(phraseToSpeak)
    }

    private fun detectAlertPhrase(screenText: String): String? {
        return when {
            screenText.contains("средна скорост") -> "Внимание, зона за средна скорост"
            screenText.contains("камера") -> "Внимание, камера за скорост"
            screenText.contains("полиция") -> "Внимание, полиция напред"
            screenText.contains("опасност") -> "Внимание, опасност на пътя"
            screenText.contains("ремонт") -> "Внимание, пътен ремонт напред"
            screenText.contains("задръстване") -> "Внимание, задръстване напред"
            screenText.contains("спрял автомобил") -> "Внимание, спрял автомобил на пътя"
            else -> null
        }
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, list: MutableList<String>) {
        if (node == null) return
        node.text?.let {
            val str = it.toString().trim()
            if (str.isNotEmpty() && str.length < 60) {
                list.add(str)
            }
        }
        for (i in 0 until node.childCount) {
            collectTexts(node.getChild(i), list)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        speakerManager?.shutdown()
        super.onDestroy()
    }
}
