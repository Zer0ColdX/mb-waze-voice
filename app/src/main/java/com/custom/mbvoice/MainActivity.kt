package com.custom.mbvoice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var speakerManager: SpeakerManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speakerManager = SpeakerManager(this)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT),
                101
            )
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        val infoText = TextView(this).apply {
            text = "1. Разреши Bluetooth достъп.\n2. Включи 'MB Waze Voice' в Настройки -> Достъпност.\n3. Тествай звука в колата, докато свири Music Register."
            textSize = 16f
            setPadding(0, 0, 0, 48)
        }

        val accButton = Button(this).apply {
            text = "Отвори Настройки -> Достъпност"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val testButton = Button(this).apply {
            text = "Тествай гласа в колата"
            setOnClickListener {
                speakerManager?.speakThroughCar("Внимание, камера за скорост напред")
            }
        }

        layout.addView(infoText)
        layout.addView(accButton)
        layout.addView(testButton)
        setContentView(layout)
    }

    override fun onDestroy() {
        speakerManager?.shutdown()
        super.onDestroy()
    }
}
