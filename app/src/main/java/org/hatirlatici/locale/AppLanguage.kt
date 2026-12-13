package org.hatirlatici.locale

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The app's own language: "" follows the phone, "tr" or "en" picks one.
 *
 * Android 13+ keeps it as the per-app language (also shown under the phone's Settings → Apps → language), and
 * applies it to every part of the app: screens, notifications, widgets. Older phones have no such setting, so
 * there it is stored here and applied to the app's resources by hand ([applyLegacy], [wrap]).
 */
object AppLanguage {
    const val SYSTEM = ""
    val supported = listOf(SYSTEM, "tr", "en")

    private const val PREFS = "app_language"
    private const val KEY = "tag"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(context: Context): String =
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales
                ?.takeIf { !it.isEmpty }?.get(0)?.language.orEmpty()
        } else {
            prefs(context).getString(KEY, SYSTEM).orEmpty()
        }

    /** Switches the language. On Android 13+ the system recreates the open screens itself. */
    fun set(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(context).edit().putString(KEY, tag).commit()
            applyLegacy(context.applicationContext)
        }
    }

    private fun legacyLocale(context: Context): Locale? {
        if (Build.VERSION.SDK_INT >= 33) return null
        val tag = prefs(context).getString(KEY, SYSTEM).orEmpty()
        return if (tag.isEmpty()) null else Locale.forLanguageTag(tag)
    }

    /** Android 12 and older: point the application's resources (notifications, widgets) at the chosen language. */
    @Suppress("DEPRECATION")
    fun applyLegacy(app: Context) {
        if (Build.VERSION.SDK_INT >= 33) return
        val locale = legacyLocale(app) ?: Resources.getSystem().configuration.locales[0]
        Locale.setDefault(locale)
        val res = app.resources
        if (res.configuration.locales[0] == locale) return
        val cfg = Configuration(res.configuration).apply { setLocale(locale) }
        res.updateConfiguration(cfg, res.displayMetrics)
    }

    /** Android 12 and older: a screen's base context in the chosen language (attachBaseContext). */
    fun wrap(base: Context): Context {
        val locale = legacyLocale(base) ?: return base
        val cfg = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(cfg)
    }
}

/** The language the app's texts are shown in right now (for dates and upper-casing). */
fun Context.appLocale(): Locale = resources.configuration.locales[0] ?: Locale.getDefault()

/** A date pattern from strings.xml ([patternRes]), in the app's language. */
fun Context.dateFormatter(patternRes: Int): DateTimeFormatter =
    DateTimeFormatter.ofPattern(getString(patternRes), appLocale())

/** Capitalises the first letter the way the app's language does (Turkish i → İ, English i → I). */
fun String.capitalizeFirst(locale: Locale): String = replaceFirstChar { it.titlecase(locale) }
