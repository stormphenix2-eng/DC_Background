package com.dclauncher

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dclauncher.data.Actions
import com.dclauncher.data.AppEntry
import com.dclauncher.data.WallpaperMode
import com.dclauncher.settings.SettingsActivity
import com.dclauncher.system.SystemActions
import com.dclauncher.ui.LauncherRoot
import com.dclauncher.ui.LauncherTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Funktionen, die die Oberfläche beim Launcher auslösen kann. */
interface LauncherHost {
    fun perform(action: String, bounds: Rect? = null, stylus: Boolean = false)
    fun launch(app: AppEntry, bounds: Rect?)
    fun openSettings(page: String? = null)
    fun appInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun start(intent: Intent)
    fun webSearch(query: String)
    fun storeSearch(query: String)
    fun unlockHidden(onSuccess: () -> Unit)
    fun openClock()
}

class MainActivity : FragmentActivity(), LauncherHost {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        setContent { LauncherTheme { LauncherRoot(vm, this) } }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.messages.collect { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() } }
                launch {
                    combine(vm.overlay, vm.settings) { o, s ->
                        o != Overlay.NONE && s.wallpaperMode == WallpaperMode.SYSTEM && s.drawerBlur
                    }.distinctUntilChanged().collect { applyWindowBlur(it) }
                }
                launch {
                    vm.settings.map { it.inkLanguage }.distinctUntilChanged()
                        .collect { launcherApp.ink.prepare(it) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) vm.onHomePressed()
    }

    override fun onResume() {
        super.onResume()
        vm.refreshInfo()
    }

    override fun onStop() {
        super.onStop()
        vm.closeOverlays()
        vm.exitEdit()
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.isFromSource(android.view.InputDevice.SOURCE_STYLUS) || ev.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) {
            if (ev.actionMasked == MotionEvent.ACTION_HOVER_ENTER || ev.actionMasked == MotionEvent.ACTION_HOVER_MOVE) {
                vm.stylusHover.value = ev.eventTime
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun applyWindowBlur(active: Boolean) {
        if (Build.VERSION.SDK_INT < 31 || !windowManager.isCrossWindowBlurEnabled) return
        val lp = window.attributes
        if (active) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            lp.blurBehindRadius = 60
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            lp.blurBehindRadius = 0
        }
        window.attributes = lp
    }

    // ------------------------------------------------------------------------------- LauncherHost

    private fun optionsFor(bounds: Rect?): Bundle? = bounds?.let {
        ActivityOptions.makeScaleUpAnimation(window.decorView, it.left, it.top, it.width(), it.height()).toBundle()
    }

    override fun perform(action: String, bounds: Rect?, stylus: Boolean) {
        when (action) {
            Actions.NONE -> Unit
            Actions.DRAWER -> vm.openDrawer()
            Actions.SEARCH -> vm.openSearch(stylus)
            Actions.EDIT -> vm.enterEdit()
            Actions.SETTINGS -> openSettings()
            Actions.NOTIFICATIONS -> if (!SystemActions.notifications(this)) needAccessibility()
            Actions.QUICK_SETTINGS -> if (!SystemActions.quickSettings(this)) needAccessibility()
            Actions.LOCK -> if (!SystemActions.lock()) needAccessibility()
            Actions.RECENTS -> if (!SystemActions.recents()) needAccessibility()
            Actions.TORCH -> if (!SystemActions.toggleTorch(this)) vm.message("Keine Taschenlampe gefunden")
            else -> {
                val key = Actions.appKey(action)
                val app = key?.let { launcherApp.apps.get(it) }
                if (app != null) launch(app, bounds) else vm.message("App nicht gefunden")
            }
        }
    }

    private fun needAccessibility() {
        vm.message("Bitte „DC Launcher – Gesten“ in den Bedienungshilfen aktivieren")
        runCatching { SystemActions.openAccessibilitySettings(this) }
    }

    override fun launch(app: AppEntry, bounds: Rect?) {
        try {
            launcherApp.apps.launch(app, bounds, optionsFor(bounds))
        } catch (e: Exception) {
            vm.message("App konnte nicht gestartet werden")
        }
    }

    override fun openSettings(page: String?) {
        start(Intent(this, SettingsActivity::class.java).apply { page?.let { putExtra(SettingsActivity.EXTRA_PAGE, it) } })
    }

    override fun appInfo(app: AppEntry) {
        runCatching { launcherApp.apps.openAppInfo(app) }
    }

    override fun uninstall(app: AppEntry) = start(launcherApp.apps.uninstallIntent(app))

    override fun start(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            vm.message("Keine passende App gefunden")
        } catch (e: SecurityException) {
            vm.message("Keine Berechtigung")
        }
    }

    override fun webSearch(query: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, query)
        if (intent.resolveActivity(packageManager) != null) start(intent)
        else start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
    }

    override fun storeSearch(query: String) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(query) + "&c=apps"))
        if (market.resolveActivity(packageManager) != null) start(market)
        else start(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=" + Uri.encode(query))))
    }

    override fun openClock() = start(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    override fun unlockHidden(onSuccess: () -> Unit) {
        val allowed = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            onSuccess(); return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Versteckte Apps")
                .setSubtitle("Entsperren, um versteckte Apps anzuzeigen")
                .setAllowedAuthenticators(allowed)
                .build(),
        )
    }
}
