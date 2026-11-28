package com.example.bubblelauncher

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.example.bubblelauncher.databinding.BubbleFloatingBinding
import com.example.bubblelauncher.databinding.BubblePanelBinding
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class BubbleService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private var bubbleBinding: BubbleFloatingBinding? = null
    private var panelBinding: BubblePanelBinding? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelVisible = false
    private var apps: List<AppInfo> = emptyList()

    private val panelAdapter = BubblePanelAdapter { app ->
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show()
        }
        hidePanel()
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_BUBBLE_APPS) refreshApps()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        createChannel()
        startForegroundNotification()
        showBubble()
        refreshApps()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf(); return START_NOT_STICKY
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf(); return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        hidePanel()
        bubbleBinding?.root?.let { runCatching { wm.removeView(it) } }
        bubbleBinding = null
        super.onDestroy()
    }

    private fun refreshApps() {
        Thread {
            val selected = Prefs.getBubbleApps(this)
            val pm = packageManager
            val loaded = selected.mapNotNull { pkg ->
                val launch = pm.getLaunchIntentForPackage(pkg) ?: return@mapNotNull null
                val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
                AppInfo(pkg, pm.getApplicationLabel(info).toString(), runCatching { pm.getApplicationIcon(info) }.getOrNull(), true)
            }.sortedBy { it.label.lowercase() }
            val b = panelBinding
            if (b != null) b.root.post { apps = loaded; updatePanel(b) } else apps = loaded
        }.start()
    }

    private fun showBubble() {
        if (bubbleBinding != null) return
        val binding = BubbleFloatingBinding.inflate(LayoutInflater.from(this))
        bubbleBinding = binding
        val params = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = 0; y = dp(120)
        }
        bubbleParams = params
        binding.root.setOnTouchListener(BubbleTouchListener())
        wm.addView(binding.root, params)
    }

    private fun togglePanel() { if (panelVisible) hidePanel() else showPanel() }

    private fun showPanel() {
        if (panelVisible) return
        val binding = BubblePanelBinding.inflate(LayoutInflater.from(this))
        panelBinding = binding
        binding.rvBubbleApps.layoutManager = GridLayoutManager(this, 3)
        binding.rvBubbleApps.adapter = panelAdapter
        updatePanel(binding)
        val bp = bubbleParams
        val params = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = (bp?.x ?: 0) + dp(8); y = (bp?.y ?: dp(120)) + dp(64)
        }
        panelParams = params
        wm.addView(binding.root, params)
        panelVisible = true
        refreshApps()
    }

    private fun hidePanel() {
        panelBinding?.root?.let { runCatching { wm.removeView(it) } }
        panelBinding = null; panelParams = null; panelVisible = false
    }

    private fun updatePanel(b: BubblePanelBinding) {
        panelAdapter.submitList(apps)
        val empty = apps.isEmpty()
        b.rvBubbleApps.visibility = if (empty) View.GONE else View.VISIBLE
        b.tvEmpty.visibility = if (empty) View.VISIBLE else View.GONE
    }

    private fun repositionPanel() {
        val p = panelBinding?.root ?: return; val params = panelParams ?: return; val bp = bubbleParams ?: return
        params.x = bp.x + dp(8); params.y = bp.y + dp(64)
        runCatching { wm.updateViewLayout(p, params) }
    }

    private fun overlayParams(w: Int, h: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(w, h, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
    }

    private fun startForegroundNotification() {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), pendingFlags())
        val stop = PendingIntent.getService(this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP), pendingFlags())
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bubble_grid)
            .setContentTitle(getString(R.string.bubble_notification_title))
            .setContentText(getString(R.string.bubble_notification_text))
            .setContentIntent(open).setOngoing(true)
            .addAction(0, getString(R.string.bubble_stop), stop)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(NOTIF_ID, n)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, getString(R.string.bubble_notification_channel), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun pendingFlags(): Int = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private inner class BubbleTouchListener : View.OnTouchListener {
        private var ix = 0; private var iy = 0; private var tx = 0f; private var ty = 0f; private var moved = false
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val p = bubbleParams ?: return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { ix = p.x; iy = p.y; tx = e.rawX; ty = e.rawY; moved = false; return true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                    if (!moved && (abs(dx) > dp(6) || abs(dy) > dp(6))) moved = true
                    if (moved) {
                        val maxX = max(0, resources.displayMetrics.widthPixels - v.width)
                        val maxY = max(0, resources.displayMetrics.heightPixels - v.height)
                        p.x = min(maxX, max(0, ix + dx)); p.y = min(maxY, max(0, iy + dy))
                        wm.updateViewLayout(v, p); if (panelVisible) repositionPanel()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) { v.performClick(); togglePanel() }
                    else { p.x = if (p.x + v.width / 2 < resources.displayMetrics.widthPixels / 2) 0 else max(0, resources.displayMetrics.widthPixels - v.width); wm.updateViewLayout(v, p); if (panelVisible) repositionPanel() }
                    return true
                }
            }
            return false
        }
    }

    companion object {
        private const val CHANNEL = "bubble_mode"
        private const val NOTIF_ID = 1001
        private const val ACTION_STOP = "com.example.bubblelauncher.STOP"
        private const val PREFS_NAME = "bubble_launcher"
        private const val KEY_BUBBLE_APPS = "bubble_apps"

        fun start(context: android.content.Context) {
            val i = Intent(context, BubbleService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i) else context.startService(i)
        }

        fun stop(context: android.content.Context) { context.stopService(Intent(context, BubbleService::class.java)) }
    }
}
