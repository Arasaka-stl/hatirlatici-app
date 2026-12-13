package org.hatirlatici.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import org.hatirlatici.alarm.AlarmService
import org.hatirlatici.container
import org.hatirlatici.ui.theme.HatirlaticiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(org.hatirlatici.locale.AppLanguage.wrap(newBase))

    /** Set when the home-screen widget's + opened the app: show "Ne hatırlatayım?". */
    private val openAdd = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openAdd.value = intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true && savedInstanceState == null
        // Always-dark app: light icons on transparent bars, whatever the phone's own theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // Opening the app re-arms every alarm once per process (heals anything the OS dropped); rotating the
        // screen or coming back from another app doesn't redo it.
        if (!container.alarmsHealed) {
            container.alarmsHealed = true
            lifecycleScope.launch { container.engine.rescheduleAll() }
        }
        lifecycleScope.launch {
            val onboarded = container.settings.onboardingDone.first()
            setContent { HatirlaticiTheme { AppRoot(container, startOnboarding = !onboarded, openAdd = openAdd) } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD, false)) openAdd.value = true
    }

    override fun onResume() {
        super.onResume()
        // An alarm is ringing: opening the app brings up its screen, so it can always be stopped from here.
        AlarmService.ringingScreen()?.let { startActivity(it) }
    }

    companion object {
        const val EXTRA_OPEN_ADD = "open_add"
    }
}
