package org.hatirlatici.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.hatirlatici.domain.model.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

class SettingsStore(private val store: DataStore<Preferences>) {
    private object K {
        val quietStart = stringPreferencesKey("quietStart")
        val quietEnd = stringPreferencesKey("quietEnd")
        val snooze = intPreferencesKey("snoozeMinutes")
        val remindEvery = intPreferencesKey("remindEveryMinutes")
        val maxReminds = intPreferencesKey("maxReminds")
        val alarmMax = intPreferencesKey("alarmMaxMinutes")
        val stockWarn = intPreferencesKey("stockWarnDays")
        val onboardingDone = booleanPreferencesKey("onboardingDone")
        val lastStockWarnDay = stringPreferencesKey("lastStockWarn")
    }

    private val defaults = Settings()

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            quietStart = p[K.quietStart]?.let(LocalTime::parse),
            quietEnd = p[K.quietEnd]?.let(LocalTime::parse),
            snoozeMinutes = p[K.snooze] ?: defaults.snoozeMinutes,
            remindEveryMinutes = p[K.remindEvery] ?: defaults.remindEveryMinutes,
            maxReminds = p[K.maxReminds] ?: defaults.maxReminds,
            alarmMaxMinutes = p[K.alarmMax] ?: defaults.alarmMaxMinutes,
            stockWarnDays = p[K.stockWarn] ?: defaults.stockWarnDays,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val cur = Settings(
                quietStart = p[K.quietStart]?.let(LocalTime::parse),
                quietEnd = p[K.quietEnd]?.let(LocalTime::parse),
                snoozeMinutes = p[K.snooze] ?: defaults.snoozeMinutes,
                remindEveryMinutes = p[K.remindEvery] ?: defaults.remindEveryMinutes,
                maxReminds = p[K.maxReminds] ?: defaults.maxReminds,
                alarmMaxMinutes = p[K.alarmMax] ?: defaults.alarmMaxMinutes,
                stockWarnDays = p[K.stockWarn] ?: defaults.stockWarnDays,
            )
            val n = transform(cur)
            if (n.quietStart != null) p[K.quietStart] = n.quietStart.toString() else p.remove(K.quietStart)
            if (n.quietEnd != null) p[K.quietEnd] = n.quietEnd.toString() else p.remove(K.quietEnd)
            p[K.snooze] = n.snoozeMinutes
            p[K.remindEvery] = n.remindEveryMinutes
            p[K.maxReminds] = n.maxReminds
            p[K.alarmMax] = n.alarmMaxMinutes
            p[K.stockWarn] = n.stockWarnDays
        }
    }

    val onboardingDone: Flow<Boolean> = store.data.map { it[K.onboardingDone] ?: false }
    suspend fun setOnboardingDone() { store.edit { it[K.onboardingDone] = true } }

    /** Returns true (and records it) if a stock warning for [reminderId] wasn't shown yet on [day]. */
    suspend fun claimStockWarning(reminderId: Long, day: String): Boolean {
        val token = "$reminderId@$day"
        var claimed = false
        store.edit { p ->
            val seen = p[K.lastStockWarnDay]?.split(';')?.toSet() ?: emptySet()
            if (token !in seen) {
                claimed = true
                p[K.lastStockWarnDay] = (seen.filter { it.endsWith("@$day") } + token).joinToString(";")
            }
        }
        return claimed
    }
}
