package org.hatirlatici.compat

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.TemplateSheet
import org.hatirlatici.ui.alarm.AlarmScreen
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import org.hatirlatici.ui.onboarding.OnboardingScreen
import org.hatirlatici.ui.onboarding.Oem
import org.hatirlatici.ui.onboarding.PermissionState
import org.hatirlatici.ui.settings.SettingsScreen
import org.hatirlatici.ui.settings.SettingsViewModel
import org.hatirlatici.ui.theme.HatirlaticiTheme
import org.hatirlatici.ui.today.TodayScreen
import org.hatirlatici.ui.today.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalTime

/**
 * Renders the main screens on a small phone, in English and Turkish, with normal and big system text, to
 * build/screens (uploaded by CI) so layouts can be checked by eye. Fails only if a screen crashes.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotsTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private var fontScale = 1f
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @After fun tearDown() = scope.cancel()

    private val screen = androidx.compose.runtime.mutableStateOf<(@Composable () -> Unit)?>(null)

    private fun start() = compose.setContent {
        val base = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, fontScale),
        ) { HatirlaticiTheme { Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background)) { screen.value?.invoke() } } }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        screen.value = content
        compose.waitForIdle()
        Thread.sleep(200)
        compose.waitForIdle()
        // Draw the window by hand: Robolectric never produces a real frame for captureToImage().
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        val dir = File("build/screens").apply { mkdirs() }
        val lang = RuntimeEnvironment.getQualifiers().substringBefore('-')
        File(dir, "${name}_${lang}_x$fontScale.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun all() {
        val d = TestDeps(scope, tmp.root)
        runBlocking {
            d.repo.upsert(d.reminder(LocalTime.of(7, 30), LocalTime.of(21, 0)).copy(stockCount = 23))
            d.repo.upsert(d.reminder(LocalTime.of(12, 0)).copy(title = "Vitamin D", persistentAlarm = true))
        }
        start()
        val today = TodayViewModel(d.repo, d.settings, d.engine, d.clock)
        shoot("today") { TodayScreen(today, true, onFixPermissions = {}, onSettings = {}) }
        shoot("edit") { EditReminderScreen(EditReminderViewModel(d.repo, d.scheduler, d.clock), 0L, 0) {} }
        shoot("settings") { SettingsScreen(SettingsViewModel(d.settings, d.repo, d.scheduler, d.engine), PermissionState(false, true, false, false, false), {}, {}) }
        shoot("onboarding") { OnboardingScreen(PermissionState(false, true, true, false, false), Oem.XIAOMI, {}, {}) }
        shoot("templates") { TemplateSheet(onTemplate = {}, onBlank = {}) }
        shoot("alarm") { AlarmScreen(null, "09:00", {}, {}, "Vitamin D") }
        d.close()
    }

    @Config(qualifiers = "en-w360dp-h1400dp")
    @Test fun english() = all()

    @Config(qualifiers = "tr-w360dp-h1400dp")
    @Test fun turkish() = all()

    @Config(qualifiers = "en-w320dp-h1600dp")
    @Test fun english_bigText_smallPhone() { fontScale = 1.6f; all() }

    @Config(qualifiers = "tr-w320dp-h1600dp")
    @Test fun turkish_bigText_smallPhone() { fontScale = 1.6f; all() }
}
