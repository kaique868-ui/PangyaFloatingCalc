package com.pangyacalc.overlay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }

        tvStatus = TextView(this).apply {
            text = "Pangya PB Calc\n1. Permita sobreposição na tela\n2. Inicie a bolinha flutuante com captura"
            textSize = 16f
        }

        val btnOverlayPerm = Button(this).apply {
            text = "1. Permitir Sobrepor Outros Apps"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    tvStatus.text = "Permissão de sobreposição já ativa!"
                }
            }
        }

        val btnStart = Button(this).apply {
            text = "2. Ativar Calculadora Flutuante"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    tvStatus.text = "Ative primeiro a permissão de sobreposição."
                    return@setOnClickListener
                }
                startActivityForResult(
                    ScreenCaptureHelper.createIntent(this@MainActivity),
                    ScreenCaptureHelper.REQUEST_CODE
                )
            }
        }

        layout.addView(tvStatus)
        layout.addView(btnOverlayPerm)
        layout.addView(btnStart)
        setContentView(layout)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == ScreenCaptureHelper.REQUEST_CODE && resultCode == Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(this, FloatingCalcService::class.java).apply {
                putExtra(FloatingCalcService.EXTRA_RESULT_CODE, resultCode)
                putExtra(FloatingCalcService.EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            tvStatus.text = "Bolinha flutuante ativa! Abra o Pangya Mobile."
        }
    }
}
