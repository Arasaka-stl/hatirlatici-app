package org.hatirlatici.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.hatirlatici.AppContainer
import org.hatirlatici.R
import org.hatirlatici.ui.common.GeceNavBar
import org.hatirlatici.ui.common.NavTab
import androidx.compose.material3.MaterialTheme
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import org.hatirlatici.ui.history.HistoryScreen
import org.hatirlatici.ui.history.HistoryViewModel
import org.hatirlatici.ui.onboarding.OnboardingScreen
import org.hatirlatici.ui.onboarding.PermissionState
import org.hatirlatici.ui.reminders.RemindersScreen
import org.hatirlatici.ui.reminders.RemindersViewModel
import org.hatirlatici.ui.settings.SettingsScreen
import org.hatirlatici.ui.settings.SettingsViewModel
import org.hatirlatici.ui.today.TodayScreen
import org.hatirlatici.ui.today.TodayViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

object Routes {
    const val TODAY = "today"
    const val REMINDERS = "reminders"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ONBOARDING = "onboarding"
    const val EDIT = "edit/{id}?template={template}"
    fun edit(id: Long, template: Int = -1) = "edit/$id?template=$template"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(container: AppContainer, startOnboarding: Boolean, openAdd: androidx.compose.runtime.MutableState<Boolean>? = null) {
    val ctx = LocalContext.current
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    var permissions by remember { mutableStateOf(PermissionState.read(ctx)) }
    LifecycleResumeEffect(Unit) {
        permissions = PermissionState.read(ctx)
        onPauseOrDispose {}
    }
    val todayVm: TodayViewModel = viewModel(factory = appViewModelFactory { TodayViewModel(it.repository, it.settings, it.engine, it.clock) })
    LifecycleResumeEffect(Unit) {
        todayVm.refreshDate()
        onPauseOrDispose {}
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabs = listOf(
        NavTab(Routes.TODAY, R.string.tab_today),
        NavTab(Routes.REMINDERS, R.string.tab_reminders),
        NavTab(Routes.HISTORY, R.string.tab_history),
    )
    val showChrome = route in tabs.map { it.route }
    var showTemplates by remember { mutableStateOf(false) }
    // The widget's + asks for the "Ne hatırlatayım?" sheet (not during onboarding).
    androidx.compose.runtime.LaunchedEffect(openAdd?.value) {
        if (openAdd?.value == true) {
            if (!startOnboarding) showTemplates = true
            openAdd.value = false
        }
    }
    val openSettings = { nav.navigate(Routes.SETTINGS) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showChrome) GeceNavBar(
                tabs, route,
                onSelect = { r -> nav.navigate(r) { popUpTo(Routes.TODAY); launchSingleTop = true } },
                onAdd = { showTemplates = true },
            )
        },
    ) { padding ->
        NavHost(nav, startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.TODAY, modifier = Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(permissions, org.hatirlatici.ui.onboarding.Oem.of().takeIf { it != org.hatirlatici.ui.onboarding.Oem.OTHER }, { permissions = PermissionState.read(ctx) }) {
                    scope.launch { container.settings.setOnboardingDone() }
                    nav.navigate(Routes.TODAY) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                }
            }
            composable(Routes.TODAY) {
                TodayScreen(todayVm, !permissions.allGranted(), onFixPermissions = { nav.navigate(Routes.SETTINGS) }, onSettings = openSettings)
            }
            composable(Routes.REMINDERS) {
                val vm: RemindersViewModel = viewModel(factory = appViewModelFactory { RemindersViewModel(it.repository, it.scheduler, it.clock) { it.engine.onChange() } })
                RemindersScreen(
                    vm, onOpen = { id -> nav.navigate(Routes.edit(id)) },
                    onTemplate = { i -> nav.navigate(Routes.edit(0, i)) }, onBlank = { nav.navigate(Routes.edit(0)) },
                    onSettings = openSettings,
                )
            }
            composable(Routes.HISTORY) {
                val vm: HistoryViewModel = viewModel(factory = appViewModelFactory { HistoryViewModel(it.repository, it.engine, it.clock) })
                HistoryScreen(vm, LocalDate.now(container.clock), onSettings = openSettings)
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = appViewModelFactory { SettingsViewModel(it.settings, it.repository, it.scheduler, it.engine) })
                SettingsScreen(vm, permissions, { permissions = PermissionState.read(ctx) }, onBack = { nav.popBackStack() })
            }
            composable(
                Routes.EDIT,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("template") { type = NavType.IntType; defaultValue = -1 },
                ),
            ) { entry ->
                val vm: EditReminderViewModel = viewModel(factory = appViewModelFactory { EditReminderViewModel(it.repository, it.scheduler, it.clock) { it.engine.onChange() } })
                EditReminderScreen(
                    vm, entry.arguments?.getLong("id") ?: 0L, entry.arguments?.getInt("template") ?: -1,
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }

    if (showTemplates) {
        ModalBottomSheet(onDismissRequest = { showTemplates = false }) {
            TemplateSheet(
                onTemplate = { i -> showTemplates = false; nav.navigate(Routes.edit(0, i)) },
                onBlank = { showTemplates = false; nav.navigate(Routes.edit(0)) },
            )
        }
    }
}

