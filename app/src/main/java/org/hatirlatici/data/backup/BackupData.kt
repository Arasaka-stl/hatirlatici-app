package org.hatirlatici.data.backup

import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.Reminder

data class BackupData(
    val version: Int = 1,
    val categories: List<Category>,
    val reminders: List<Reminder>,
    val logs: List<DoseLog>,
)
