package com.example.bubblelauncher

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.bubblelauncher.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val adapter = AppAdapter(
        onToggle = { app, selected -> toggleApp(app, selected) },
        onLaunch = { app -> launchApp(app.packageName) },
    )
    private var apps: List<AppInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.rvApps.adapter = adapter
        binding.switchBubble.isChecked = Prefs.isBubbleEnabled(this)
        binding.switchBubble.setOnCheckedChangeListener { _, checked -> onBubbleToggle(checked) }

        loadApps()
    }

    override fun onResume() {
        super.onResume()
        val enabled = Prefs.isBubbleEnabled(this)
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        if (enabled && !hasPermission) {
            Prefs.setBubbleEnabled(this, false)
            binding.switchBubble.isChecked = false
        } else {
            binding.switchBubble.isChecked = enabled
        }
    }

    private fun loadApps() {
        binding.progress.visibility = View.VISIBLE
        Thread {
            val selected = Prefs.getBubbleApps(this)
            val pm = packageManager
            val loaded = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .asSequence()
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .distinctBy { it.packageName }
                .map { info ->
                    AppInfo(
                        packageName = info.packageName,
                        label = pm.getApplicationLabel(info).toString(),
                        icon = runCatching { pm.getApplicationIcon(info) }.getOrNull(),
                        selected = info.packageName in selected,
                    )
                }
                .sortedBy { it.label.lowercase() }
                .toList()
            runOnUiThread {
                apps = loaded
                adapter.submitList(apps)
                binding.progress.visibility = View.GONE
            }
        }.start()
    }

    private fun toggleApp(app: AppInfo, selected: Boolean) {
        val current = Prefs.getBubbleApps(this).toMutableSet()
        if (selected) current.add(app.packageName) else current.remove(app.packageName)
        Prefs.setBubbleApps(this, current)
        apps = apps.map { if (it.packageName == app.packageName) it.copy(selected = selected) else it }
        adapter.submitList(apps)
        if (Prefs.isBubbleEnabled(this) && canDrawOverlays()) BubbleService.start(this)
    }

    private fun launchApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show()
    }

    private fun onBubbleToggle(checked: Boolean) {
        if (checked) {
            if (!canDrawOverlays()) {
                binding.switchBubble.isChecked = false
                Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_LONG).show()
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
                return
            }
            Prefs.setBubbleEnabled(this, true)
            BubbleService.start(this)
        } else {
            Prefs.setBubbleEnabled(this, false)
            BubbleService.stop(this)
        }
    }

    private fun canDrawOverlays(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
}
