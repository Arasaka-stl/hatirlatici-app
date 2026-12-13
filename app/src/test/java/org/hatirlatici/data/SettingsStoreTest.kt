package org.hatirlatici.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import org.hatirlatici.domain.model.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalTime

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun kotlinx.coroutines.test.TestScope.store() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { tmp.newFile("s.preferences_pb") },
    )

    @Test fun settings_defaultsMatchSpec() = runTest {
        val s = store().settings.first()
        assertEquals(Settings(null, null, 10, 15, 3, 5, 7), s)
    }

    @Test fun update_persistsQuietHours() = runTest {
        val st = store()
        st.update { it.copy(quietStart = LocalTime.of(23, 0), quietEnd = LocalTime.of(7, 0), snoozeMinutes = 30) }
        val s = st.current()
        assertEquals(LocalTime.of(23, 0), s.quietStart)
        assertEquals(LocalTime.of(7, 0), s.quietEnd)
        assertEquals(30, s.snoozeMinutes)
        st.update { it.copy(quietStart = null, quietEnd = null) }
        assertEquals(null, st.current().quietStart)
    }

    @Test fun claimStockWarning_oncePerDay() = runTest {
        val st = store()
        assertTrue(st.claimStockWarning(1, "2026-12-08"))
        assertFalse(st.claimStockWarning(1, "2026-12-08"))
        assertTrue(st.claimStockWarning(2, "2026-12-08"))
        assertTrue(st.claimStockWarning(1, "2026-12-09"))
    }
}
