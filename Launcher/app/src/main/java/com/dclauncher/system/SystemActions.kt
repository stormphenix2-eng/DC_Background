package com.dclauncher.system

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/** Bedienungshilfe nur für globale Aktionen (Sperren, letzte Apps …). Liest keine Inhalte. */
class LauncherAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: LauncherAccessibilityService? = null
            private set
    }
}

object SystemActions {
    val accessibilityEnabled: Boolean get() = LauncherAccessibilityService.instance != null

    private fun global(action: Int): Boolean =
        LauncherAccessibilityService.instance?.performGlobalAction(action) ?: false

    fun lock(): Boolean = global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    fun recents(): Boolean = global(AccessibilityService.GLOBAL_ACTION_RECENTS)

    @SuppressLint("WrongConstant")
    private fun statusBar(context: Context, method: String): Boolean = runCatching {
        val service = context.getSystemService("statusbar") ?: return false
        Class.forName("android.app.StatusBarManager").getMethod(method).invoke(service)
        true
    }.getOrDefault(false)

    fun notifications(context: Context): Boolean =
        statusBar(context, "expandNotificationsPanel") || global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)

    fun quickSettings(context: Context): Boolean =
        statusBar(context, "expandSettingsPanel") || global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ------------------------------------------------------------------ Taschenlampe
    private var torchOn = false
    private var torchCallbackRegistered = false

    fun toggleTorch(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(CameraManager::class.java)
        if (!torchCallbackRegistered) {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
            }, Handler(Looper.getMainLooper()))
            torchCallbackRegistered = true
        }
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        cm.setTorchMode(id, !torchOn)
        torchOn = !torchOn
        true
    }.getOrDefault(false)
}
