package org.hatirlatici.domain.schedule

import org.hatirlatici.domain.model.Settings
import java.time.LocalTime

object QuietHours {
    /** Start inclusive, end exclusive; wraps midnight when start > end. Unset → never quiet. */
    fun isQuiet(s: Settings, t: LocalTime): Boolean {
        val start = s.quietStart ?: return false
        val end = s.quietEnd ?: return false
        if (start == end) return false
        return if (start < end) t >= start && t < end else t >= start || t < end
    }
}
