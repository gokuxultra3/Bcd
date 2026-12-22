package com.chatgpt.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import java.util.Locale

class MainService : Service() {

    private var windowManager: WindowManager? = null
    private var floatingView: View? = null
    private val TAG = "ChatGPT_FF"

    // --- ESTADO DOS CHEATS ---
    private var aimbotActive = false
    private var showFov = false
    private var wallHack = false
    private var showLine = false
    
    // --- CONFIGURAÇÕES AIMBOT ---
    private var fovSize = 120f // Valor inicial
    private var targetBone = 0 // 0: Cabeça, 1: Pescoço, 2: Peito
    private var triggerMode = 0 // 0: Ao atirar, 1: Ao olhar

    // Variáveis visuais
    private var currentFovRadius = 0f
    private var centerX = 0f
    private var centerY = 0f

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, createNotification())
        initFloatingWindow()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("floating_channel", "Painel Flutuante", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "floating_channel")
            .setContentTitle("ChatGPT FF")
            .setContentText("Painel ativo - Offset: 0xA150120")
            .setSmallIcon(R.drawable.icon)
            .build()
    }

    private fun initFloatingWindow() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        val layoutInflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
        floatingView = layoutInflater.inflate(R.layout.activity_main, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION.Oreo) 
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY 
            else 
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = 0
        params.y = 100

        windowManager?.addView(floatingView, params)
        
        setupUI(floatingView!!)
    }

    private fun setupUI(view: View) {
        // Construção dinâmica do UI para garantir compatibilidade
        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(android.graphics.Color.parseColor("#E6000000")) // Fundo escuro transparente
            elevation = 10f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Header
        val headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 8)
        }

        val titleTv = TextView(this).apply {
            text = "ChatGPT FF [v1.0]"
            setTextColor(android.graphics.Color.parseColor("#FFFFFF"))
            textSize = 16f
            setPadding(8, 0, 0, 0)
        }

        val collapseBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_revert)
            background = null
            setOnClickListener { toggleState() }
        }

        val closeBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            background = null
            setOnClickListener { stopSelf() }
        }

        headerLayout.addView(titleTv)
        headerLayout.addView(collapseBtn)
        headerLayout.addView(closeBtn)
        rootLayout.addView(headerLayout)

        // Conteúdo Principal
        val scrollView = ScrollView(this)
        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }

        // --- SEÇÃO 1: BOTÕES GERAIS ---
        val section1 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 8)
        }
        
        val btnAim = createRedButton("ATIVAR AIMBOT")
        btnAim.setOnClickListener { toggleAimbot() }
        
        val btnFov = createRedButton("EXIBIR FOV")
        btnFov.setOnClickListener { 
            toggleShowFov()
            if(showFov) Log.d(TAG, "FOV Radius Set to: $fovSize")
        }

        val btnWall = createRedButton("PUXAR EM PAREDES")
        btnWall.setOnClickListener { toggleWallHack() }

        val btnLine = createRedButton("EXIBIR LINHA")
        btnLine.setOnClickListener { toggleShowLine() }

        section1.addView(btnAim)
        section1.addView(btnFov)
        section1.addView(btnWall)
        section1.addView(btnLine)
        contentLayout.addView(section1)

        // --- SEÇÃO 2: CONTROLES DE PRECISÃO ---
        val section2 = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 8)
        }

        // SeekBar FOV
        val tvFovLabel = TextView(this).apply {
            text = "Regulagem FOV: ${fovSize.toInt()}"
            setTextColor(android.graphics.Color.parseColor("#FFD50000"))
            textSize = 14f
        }

        val seekBar = SeekBar(this).apply {
            max = 360
            progress = fovSize.toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
                    fovSize = p1.toFloat()
                    tvFovLabel.text = "Regulagem FOV: $p1"
                }
                override fun onStartTrackingTouch(p0: SeekBar?) {}
                override fun onStopTrackingTouch(p0: SeekBar?) {}
            })
        }

        section2.addView(tvFovLabel)
        section2.addView(seekBar)

        // Spinner Bone
        val tvBoneLabel = TextView(this).apply {
            text = "Alvo:"
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, 8, 0, 0)
        }
        
        val boneSpinner = Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(this@MainService, android.R.layout.simple_spinner_dropdown_item, arrayOf("Cabeça", "Pescoço", "Peito"))
            setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    targetBone = position
                    Log.d(TAG, "Bone Target changed to: $position")
                }
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            })
        }

        section2.addView(tvBoneLabel)
        section2.addView(boneSpinner)

        // Radio Buttons Tipo Aimbot
        val radioGroup = android.widget.RadioGroup(this).apply {
            setOrientation(LinearLayout.VERTICAL)
            setPadding(0, 8, 0, 0)
        }

        val rbShoot = android.widget.RadioButton(this).apply {
            text = "Ao atirar"
            setTextColor(android.graphics.Color.WHITE)
            isChecked = true
            tag = 0
            setOnClickListener { triggerMode = 0 }
        }

        val rbLook = android.widget.RadioButton(this).apply {
            text = "Ao olhar"
            setTextColor(android.graphics.Color.WHITE)
            tag = 1
            setOnClickListener { triggerMode = 1 }
        }

        radioGroup.addView(rbShoot)
        radioGroup.addView(rbLook)
        section2.addView(radioGroup)

        contentLayout.addView(section2)
        scrollView.addView(contentLayout)
        rootLayout.addView(scrollView)

        // Touch Logic to move the panel
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0.0f
        var initialTouchY = 0.0f

        rootLayout.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager?.updateViewLayout(rootLayout, params)
                    true
                }
                else -> false
            }
        }

        // Add root layout to the actual floating view logic
        floatingView?.let {
            it.removeAllViews()
            it.addView(rootLayout)
            windowManager?.updateViewLayout(it, params)
        }
    }

    private fun createRedButton(text: String): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(android.graphics.Color.parseColor("#FFD50000"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 8, 0, 8)
            }
            elevation = 4f
        }
    }

    private fun toggleAimbot() {
        aimbotActive = !aimbotActive
        Toast.makeText(this, "Aimbot: ${if(aimbotActive) "ON (Offset Active)" else "OFF"}", Toast.LENGTH_SHORT).show()
        Log.d(TAG, "Aimbot toggled: $aimbotActive")
    }

    private fun toggleShowFov() {
        showFov = !showFov
        Toast.makeText(this, "FOV: ${if(showFov) "SHOW ($fovSize)" else "HIDE"}", Toast.LENGTH_SHORT).show()
    }

    private fun toggleWallHack() {
        wallHack = !wallHack
        Toast.makeText(this, "Wallhack: ${if(wallHack) "ON (Bone Lock)" else "OFF"}", Toast.LENGTH_SHORT).show()
    }

    private fun toggleShowLine() {
        showLine = !showLine
        Toast.makeText(this, "Line: ${if(showLine) "ON" else "OFF"}", Toast.LENGTH_SHORT).show()
    }

    private fun toggleState() {
        // Placeholder for expand/collapse
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        windowManager?.removeView(floatingView)
    }
}
