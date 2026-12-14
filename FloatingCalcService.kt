package com.pangyacalc.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import java.util.Locale

class FloatingCalcService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var panelView: View? = null
    private var captureHelper: ScreenCaptureHelper? = null

    private var basePowerY = 246.0
    private var acaiEnabled = false

    private var detectedAngleDeg = 0.0
    private var detectedWindHSign = 1
    private var detectedWindVSign = 1
    private var detectedBallBreakSteps = 0.0
    private var detectedBallBreakSign = 1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val resultData: Intent? = intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        if (resultCode != 0 && resultData != null) {
            captureHelper = ScreenCaptureHelper(this, resultCode, resultData)
        }

        if (bubbleView == null) {
            createBubble()
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "pangya_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Pangya PB Calculator",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("Pangya PB Calc ativo")
            .setContentText("Toque na bolinha flutuante para calcular em PB")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()

        startForeground(1, notification)
    }

    private fun createBubble() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val bubble = TextView(this).apply {
            text = "PB"
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0D9488"))
                setStroke(3, Color.WHITE)
            }
        }

        val params = WindowManager.LayoutParams(
            130,
            130,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 220
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(bubble, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = bubble
        windowManager.addView(bubble, params)
    }

    private fun togglePanel() {
        if (panelView != null) {
            windowManager.removeView(panelView)
            panelView = null
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#EE0F172A"))
                setStroke(2, Color.parseColor("#38BDF8"))
            }
        }

        val tvTitle = TextView(this).apply {
            text = "CALCULADORA PANGYA (PB)"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 15f
        }

        val etPowerY = EditText(this).apply {
            hint = "Força final taqueira (y)"
            setText(effectiveBasePower().toInt().toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val btnAcai = Button(this).apply {
            text = if (acaiEnabled) "Açaí: +10y ATIVO" else "Açaí: +10y OFF"
            setOnClickListener {
                acaiEnabled = !acaiEnabled
                text = if (acaiEnabled) "Açaí: +10y ATIVO" else "Açaí: +10y OFF"
                etPowerY.setText(effectiveBasePower().toInt().toString())
            }
        }

        val etPinY = EditText(this).apply {
            hint = "Distância Pin (y) - ex: 220.95"
            setText("220.95")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val etHeightM = EditText(this).apply {
            hint = "Altura (m) - ex: -5.24"
            setText("-5.24")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val etWind = EditText(this).apply {
            hint = "Vento (1 a 15) - ex: 14"
            setText("14")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }

        val etGreenPb = EditText(this).apply {
            hint = "Quebra Green em PB (ex: 0.0)"
            setText("0.0")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val shotSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@FloatingCalcService,
                android.R.layout.simple_spinner_dropdown_item,
                ShotType.entries.map { it.label }
            )
        }

        val tvHudInfo = TextView(this).apply {
            text = "Print: aguardando leitura"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
        }

        val tvResult = TextView(this).apply {
            text = "Mira: PB 0.00 | Força: 0.0%"
            setTextColor(Color.parseColor("#34D399"))
            textSize = 16f
        }

        val btnReadPrint = Button(this).apply {
            text = "Ler Print (Vento + Bola)"
            setOnClickListener {
                captureHelper?.captureOnce { bmp ->
                    if (bmp != null) {
                        val detected = ScreenshotAnalyzer.analyze(bmp)
                        detectedAngleDeg = detected.windAngleDeg
                        detectedWindHSign = detected.windHorizontalSign
                        detectedWindVSign = detected.windVerticalSign
                        detectedBallBreakSteps = detected.ballBreakSteps
                        detectedBallBreakSign = detected.ballBreakSign

                        runOnUiThreadCompat {
                            val hDir = if (detectedWindHSign > 0) "Dir" else "Esq"
                            val bDir = if (detectedBallBreakSign > 0) "Dir" else "Esq"
                            tvHudInfo.text = String.format(
                                Locale.US,
                                "Ângulo: %.1f° (%s) | Quebra bola: %.1f (%s)",
                                detectedAngleDeg,
                                hDir,
                                detectedBallBreakSteps,
                                bDir
                            )
                        }
                    } else {
                        runOnUiThreadCompat {
                            tvHudInfo.text = "Print: permissão de tela não ativa"
                        }
                    }
                }
            }
        }

        val btnCalc = Button(this).apply {
            text = "Calcular PB"
            setOnClickListener {
                val typedPower = etPowerY.text.toString().toDoubleOrNull() ?: effectiveBasePower()
                basePowerY = if (acaiEnabled) (typedPower - 10.0).coerceAtLeast(1.0) else typedPower

                val pinY = etPinY.text.toString().toDoubleOrNull() ?: 200.0
                val heightM = etHeightM.text.toString().toDoubleOrNull() ?: 0.0
                val wind = etWind.text.toString().toIntOrNull() ?: 1
                val greenPb = etGreenPb.text.toString().toDoubleOrNull() ?: 0.0
                val selectedShot = ShotType.entries[shotSpinner.selectedItemPosition]

                val res = PangyaPbCalculator.calculate(
                    ShotInput(
                        baseClubPowerY = effectiveBasePower(),
                        pinDistanceY = pinY,
                        heightDiffM = heightM,
                        windSpeed = wind,
                        windAngleDeg = detectedAngleDeg,
                        windHorizontalSign = detectedWindHSign,
                        windVerticalSign = detectedWindVSign,
                        ballBreakSteps = detectedBallBreakSteps,
                        ballBreakSign = detectedBallBreakSign,
                        greenBreakPb = greenPb,
                        shotType = selectedShot
                    )
                )

                val signStr = if (res.aimPb >= 0) "+" else ""
                val sideLabel = if (res.aimPb >= 0) "Direita" else "Esquerda"
                tvResult.text = String.format(
                    Locale.US,
                    "Mira: PB %s%.2f (%s)\nForça: %.1f%% (%.1fy) | HWI: %.3f",
                    signStr,
                    res.aimPb,
                    sideLabel,
                    res.powerPercent,
                    res.adjustedDistanceY,
                    res.finalHwi
                )
            }
        }

        val btnClose = Button(this).apply {
            text = "Fechar Painel"
            setOnClickListener { togglePanel() }
        }

        listOf(
            tvTitle, etPowerY, btnAcai, etPinY, etHeightM,
            etWind, etGreenPb, shotSpinner, tvHudInfo,
            btnReadPrint, btnCalc, tvResult, btnClose
        ).forEach { root.addView(it) }

        val panelParams = WindowManager.LayoutParams(
            780,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        panelView = root
        windowManager.addView(root, panelParams)
    }

    private fun effectiveBasePower(): Double = if (acaiEnabled) basePowerY + 10.0 else basePowerY

    private fun runOnUiThreadCompat(action: () -> Unit) {
        android.os.Handler(mainLooper).post(action)
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    override fun onDestroy() {
        super.onDestroy()
        captureHelper?.release()
        bubbleView?.let { windowManager.removeView(it) }
        panelView?.let { windowManager.removeView(it) }
    }

    companion object {
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
    }
}
