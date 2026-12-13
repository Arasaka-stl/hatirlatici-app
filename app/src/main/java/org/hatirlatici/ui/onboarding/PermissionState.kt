package org.hatirlatici.ui.onboarding

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

data class PermissionState(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val batteryExempt: Boolean,
    val overlay: Boolean = true,
) {
    fun allGranted(): Boolean = notifications && exactAlarms && fullScreen && batteryExempt && overlay

    companion object {
        fun read(context: Context): PermissionState {
            val am = context.getSystemService(AlarmManager::class.java)
            val nm = context.getSystemService(NotificationManager::class.java)
            val pm = context.getSystemService(PowerManager::class.java)
            return PermissionState(
                notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms(),
                fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || nm.canUseFullScreenIntent(),
                batteryExempt = pm.isIgnoringBatteryOptimizations(context.packageName),
                // Low-RAM ("Go") phones can't grant this at all: don't ask for something that can't be given.
                overlay = Settings.canDrawOverlays(context) || isLowRam(context),
            )
        }
    }
}

fun isHonorOrHuawei(manufacturer: String = Build.MANUFACTURER): Boolean = Oem.of(manufacturer) == Oem.HONOR

private fun isLowRam(context: Context): Boolean =
    context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true

/**
 * Phone makers that stop background apps on their own, beyond Android's battery optimisation. Each gets its
 * own short guide and a button to its "auto-start / app launch" screen.
 */
enum class Oem {
    HONOR, XIAOMI, SAMSUNG, OPPO, VIVO, OTHER;

    companion object {
        fun of(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND): Oem {
            val m = (manufacturer + " " + brand).lowercase()
            return when {
                "honor" in m || "huawei" in m -> HONOR
                "xiaomi" in m || "redmi" in m || "poco" in m -> XIAOMI
                "samsung" in m -> SAMSUNG
                "oppo" in m || "realme" in m || "oneplus" in m -> OPPO
                "vivo" in m || "iqoo" in m -> VIVO
                else -> OTHER
            }
        }
    }
}

object PermissionIntents {
    private fun pkg(context: Context) = Uri.parse("package:${context.packageName}")

    fun exactAlarms(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(context)) else null

    fun fullScreen(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg(context)) else null

    fun overlay(context: Context): Intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg(context))

    fun battery(context: Context): Intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(context))

    /** The direct "allow" dialog first; some phones hide it, then the full list, then the app's own page. */
    fun batteryAll(context: Context): List<Intent> = listOf(
        battery(context),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    fun notifications(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** Honor/Huawei "App launch" screens, newest first; the caller falls back to app details. */
    fun honorAppLaunch(): List<Intent> = autoStart(Oem.HONOR)

    /** The maker's "auto-start / app launch" screens, newest first; empty when the maker has none. */
    fun autoStart(oem: Oem): List<Intent> = when (oem) {
        Oem.HONOR -> listOf(
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.hihonor.systemmanager" to "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        )
        Oem.XIAOMI -> listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.miui.securitycenter" to "com.miui.powercenter.PowerSettings",
        )
        Oem.SAMSUNG -> listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.sm" to "com.samsung.android.sm.ui.battery.BatteryActivity",
        )
        Oem.OPPO -> listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        )
        Oem.VIVO -> listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        )
        Oem.OTHER -> emptyList()
    }.map { (p, c) -> Intent().setClassName(p, c) }

    /** Xiaomi's "other permissions" page (show on lock screen, open new windows from the background). */
    fun xiaomiOtherPermissions(context: Context): List<Intent> = listOf(
        "com.miui.permcenter.permissions.PermissionsEditorActivity",
        "com.miui.permcenter.permissions.AppPermissionsEditorActivity",
    ).map {
        Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", it)
            .putExtra("extra_pkgname", context.packageName)
    }

    fun appDetails(context: Context): Intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(context))
}
