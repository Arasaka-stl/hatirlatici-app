package org.hatirlatici.promo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.hatirlatici.AppContainer
import org.hatirlatici.HatirlaticiApp
import org.hatirlatici.R
import org.hatirlatici.data.backup.BackupData
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import org.hatirlatici.ui.TemplateSheet
import org.hatirlatici.ui.alarm.AlarmScreen
import org.hatirlatici.ui.common.GeceNavBar
import org.hatirlatici.ui.common.NavTab
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import org.hatirlatici.ui.history.HistoryScreen
import org.hatirlatici.ui.history.HistoryViewModel
import org.hatirlatici.ui.onboarding.Oem
import org.hatirlatici.ui.onboarding.OnboardingScreen
import org.hatirlatici.ui.onboarding.PermissionState
import org.hatirlatici.ui.reminders.RemindersScreen
import org.hatirlatici.ui.reminders.RemindersViewModel
import org.hatirlatici.ui.settings.SettingsScreen
import org.hatirlatici.ui.settings.SettingsViewModel
import org.hatirlatici.ui.theme.Gece
import org.hatirlatici.ui.theme.HatirlaticiTheme
import org.hatirlatici.ui.today.TodayScreen
import org.hatirlatici.ui.today.TodayViewModel
import org.hatirlatici.widget.ColumnWidget
import org.hatirlatici.widget.ColumnWidgetSmall
import org.hatirlatici.widget.DayWidget
import org.hatirlatici.widget.NextWidget
import org.hatirlatici.widget.RingWidget
import org.hatirlatici.widget.TodayWidget
import org.hatirlatici.widget.invalidateWidgetData
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone

/**
 * Promo screenshots: the real screens and widgets, filled with neutral demo data, on a 1080×2400 phone
 * (360×800 dp at 3×). Written to build/promo; the promo workflow publishes them to the promo-shots branch.
 * Run alone: ./gradlew :app:testDebugUnitTest --tests '*PromoShotsTest*'
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalGlanceApi::class)
class PromoShotsTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @After fun tearDown() = scope.cancel()

    private val zone = ZoneId.of("Europe/Istanbul")
    private val today = LocalDate.of(2026, 12, 16) // a Wednesday
    private val clock = Clock.fixed(today.atTime(14, 12).atZone(zone).toInstant(), zone)
    private val app = ApplicationProvider.getApplicationContext<HatirlaticiApp>()
    private val lang get() = RuntimeEnvironment.getQualifiers().substringBefore('-')
    private val tr get() = lang == "tr"
    private fun t(trText: String, en: String) = if (tr) trText else en

    private val screen = mutableStateOf<(@Composable () -> Unit)?>(null)

    private fun setup(): AppContainer {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        val ds = PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "s.preferences_pb") }
        val c = AppContainer(app, clock = clock, inMemoryDb = true, dataStore = ds)
        app.container = c
        runBlocking { seed(c) }
        invalidateWidgetData()
        return c
    }

    private suspend fun seed(c: AppContainer) {
        val cats = c.repository.categories().associateBy { it.key }
        val start = LocalDate.of(2026, 11, 1)
        fun r(title: String, cat: String, vararg times: LocalTime) = Reminder(
            title = title, categoryId = cats.getValue(cat).id, recurrence = Recurrence.Daily, times = times.toList(),
            startDate = start, endDate = null, pausedUntil = null, persistentAlarm = false, dose = null, note = null, stockCount = null,
        )
        val repo = c.repository
        repo.upsert(
            r(t("Tansiyon ilacı", "Blood pressure pill"), "medication", LocalTime.of(8, 0), LocalTime.of(20, 0))
                .copy(dose = t("1 tablet", "1 tablet"), stockCount = 24, persistentAlarm = true, note = t("Tok karnına", "After a meal")),
        )
        repo.upsert(r("Omega-3", "vitamin", LocalTime.of(9, 0)).copy(dose = t("1 kapsül", "1 capsule"), stockCount = 5))
        repo.upsert(r(t("Su iç", "Drink water"), "other", LocalTime.of(11, 0), LocalTime.of(16, 0)))
        repo.upsert(r(t("D vitamini", "Vitamin D"), "vitamin", LocalTime.of(14, 0)).copy(dose = "1000 IU", stockCount = 52, persistentAlarm = true))
        repo.upsert(
            r(t("Yürüyüş", "Walk"), "sport", LocalTime.of(18, 30))
                .copy(recurrence = Recurrence.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), note = t("30 dk tempolu", "30 min, brisk")),
        )
        repo.upsert(
            r(t("Faturayı öde", "Pay the bill"), "other", LocalTime.of(10, 0))
                .copy(recurrence = Recurrence.Once, startDate = LocalDate.of(2026, 12, 18)),
        )
        val reminders = repo.allReminders()
        val logs = mutableListOf<DoseLog>()
        val now = Instant.now(clock)
        for (rem in reminders) {
            var d = rem.startDate
            while (d.isBefore(today)) {
                if (RecurrenceRules.isScheduledOn(rem, d)) for (slot in rem.times) {
                    val skip = when (rem.times.size) {
                        2 -> (rem.id == reminders[0].id && (d == LocalDate.of(2026, 11, 20) || (d == LocalDate.of(2026, 12, 3) && slot.hour == 20))) ||
                            (rem.id != reminders[0].id && d.dayOfMonth % 9 == 0 && slot.hour == 16)
                        else -> d.dayOfMonth == 11 && d.monthValue == 11
                    }
                    if (!skip) logs += DoseLog(rem.id, d, slot, DoseStatus.DONE, 0, now)
                }
                d = d.plusDays(1)
            }
        }
        // Today: morning doses done, the 14:00 one ringing now.
        fun todayLog(i: Int, h: Int, m: Int, s: DoseStatus) { logs += DoseLog(reminders[i].id, today, LocalTime.of(h, m), s, 0, now) }
        todayLog(0, 8, 0, DoseStatus.DONE)
        todayLog(1, 9, 0, DoseStatus.DONE)
        todayLog(2, 11, 0, DoseStatus.DONE)
        todayLog(3, 14, 0, DoseStatus.PENDING)
        repo.replaceAll(BackupData(categories = repo.categories(), reminders = reminders, logs = logs))
    }

    private val tabs = listOf(
        NavTab("today", R.string.tab_today),
        NavTab("reminders", R.string.tab_reminders),
        NavTab("history", R.string.tab_history),
    )

    /** A phone screen: room for the status bar on top (drawn later), the app's own bottom bar when [tab] is set. */
    @Composable
    private fun Phone(tab: String?, content: @Composable () -> Unit) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(STATUS_DP.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                if (tab != null) GeceNavBar(tabs, tab, {}, {})
                Spacer(Modifier.fillMaxWidth().height(NAV_DP.dp).background(if (tab != null) Gece.NavBg else Color.Transparent))
            }
        }
    }

    private fun start() = compose.setContent { HatirlaticiTheme { Box(Modifier.fillMaxSize()) { screen.value?.invoke() } } }

    private fun out(name: String) = File(File("build/promo").apply { mkdirs() }, "${name}_$lang.png")

    private fun save(bmp: Bitmap, f: File) = f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        screen.value = content
        repeat(3) { compose.waitForIdle(); Thread.sleep(300) }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bmp)) }
        save(bmp, out(name))
    }

    private fun appScreens(c: AppContainer) {
        start()
        val today = TodayViewModel(c.repository, c.settings, c.engine, c.clock)
        shoot("01_today") { Phone("today") { TodayScreen(today, false, onFixPermissions = {}, onSettings = {}) } }
        shoot("02_add_sheet") {
            Box(Modifier.fillMaxSize()) {
                Phone("today") { TodayScreen(today, false, onFixPermissions = {}, onSettings = {}) }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
                Surface(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        BottomSheetDefaults.DragHandle()
                        TemplateSheet(onTemplate = {}, onBlank = {})
                        Spacer(Modifier.height((NAV_DP + 8).dp))
                    }
                }
            }
        }
        shoot("03_edit") { Phone(null) { EditReminderScreen(EditReminderViewModel(c.repository, c.scheduler, c.clock), 1L, -1) {} } }
        shoot("04_reminders") {
            Phone("reminders") { RemindersScreen(RemindersViewModel(c.repository, c.scheduler, c.clock), {}, {}, {}, onSettings = {}) }
        }
        shoot("05_history") { Phone("history") { HistoryScreen(HistoryViewModel(c.repository, c.engine, c.clock), today = this.today, onSettings = {}) } }
        val vitD = runBlocking { c.repository.get(4L) }
        shoot("06_alarm") { Phone(null) { AlarmScreen(vitD, "14:00", {}, {}) } }
        val allOk = PermissionState(true, true, true, true, true)
        shoot("07_settings") { Phone(null) { SettingsScreen(SettingsViewModel(c.settings, c.repository, c.scheduler, c.engine), allOk, {}, {}) } }
        shoot("08_onboarding") { Phone(null) { OnboardingScreen(PermissionState(true, true, false, false, false), Oem.HONOR, {}, {}) } }
    }

    private fun widgets() {
        val density = app.resources.displayMetrics.density
        val list: List<Triple<String, GlanceAppWidget, DpSize>> = listOf(
            Triple("w1_halka_2x2", RingWidget(), DpSize(160.dp, 160.dp)),
            Triple("w2_siradaki_4x1", NextWidget(), DpSize(336.dp, 80.dp)),
            Triple("w3_cizelge_4x2", TodayWidget(), DpSize(336.dp, 170.dp)),
            Triple("w4_tam_gun_4x4", DayWidget(), DpSize(336.dp, 352.dp)),
            Triple("w5_sutun_2x4", ColumnWidget(), DpSize(160.dp, 352.dp)),
            Triple("w6_sutun_2x3", ColumnWidgetSmall(), DpSize(160.dp, 262.dp)),
        )
        for ((name, widget, size) in list) {
            runCatching {
                invalidateWidgetData()
                val rv = runBlocking { withTimeout(30_000) { widget.compose(app, size = size) } }
                val w = (size.width.value * density).toInt()
                val h = (size.height.value * density).toInt()
                val host = FrameLayout(app)
                val v = rv.apply(app, host)
                host.addView(v, FrameLayout.LayoutParams(w, h))
                host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                host.layout(0, 0, w, h)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                host.draw(Canvas(bmp))
                save(bmp, out(name))
            }.onFailure { e ->
                File(File("build/promo").apply { mkdirs() }, "${name}_${lang}_ERROR.txt").writeText(e.stackTraceToString())
            }
        }
    }

    private fun launcherIcon() {
        val d = androidx.core.content.ContextCompat.getDrawable(app, R.mipmap.ic_launcher) ?: return
        val px = 512
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, px, px)
        d.draw(Canvas(bmp))
        save(bmp, File(File("build/promo").apply { mkdirs() }, "app_icon.png"))
    }

    @Config(qualifiers = "tr-w360dp-h800dp-xxhdpi")
    @Test fun turkish() {
        val c = setup()
        appScreens(c)
        widgets()
        runCatching { launcherIcon() }
        c.db.close()
    }

    @Config(qualifiers = "en-w360dp-h800dp-xxhdpi")
    @Test fun english() {
        val c = setup()
        appScreens(c)
        widgets()
        c.db.close()
    }

    /** Long versions of the scrolling screens, for slow pans in the video. */
    @Config(qualifiers = "tr-w360dp-h1500dp-xxhdpi")
    @Test fun turkish_long() {
        val c = setup()
        start()
        shoot("long_edit") { Phone(null) { EditReminderScreen(EditReminderViewModel(c.repository, c.scheduler, c.clock), 1L, -1) {} } }
        shoot("long_settings") {
            Phone(null) { SettingsScreen(SettingsViewModel(c.settings, c.repository, c.scheduler, c.engine), PermissionState(true, true, true, true, true), {}, {}) }
        }
        c.db.close()
    }

    companion object {
        const val STATUS_DP = 32
        const val NAV_DP = 20
    }
}
