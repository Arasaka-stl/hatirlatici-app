package org.hatirlatici.data.backup

import org.hatirlatici.data.db.CategoryEntity
import org.hatirlatici.data.db.DoseLogEntity
import org.hatirlatici.data.db.ReminderEntity
import org.hatirlatici.data.db.toDomain
import org.hatirlatici.data.db.toEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class BackupFormatException(val newerVersion: Boolean, cause: Throwable? = null) : Exception(cause)

/** JSON backup of everything, versioned. Unknown future versions are refused. */
object BackupCodec {
    const val VERSION = 1

    @Serializable private data class CategoryDto(val id: Long, val name: String, val colorArgb: Long, val icon: String, val key: String? = null)

    @Serializable private data class ReminderDto(
        val id: Long, val title: String, val categoryId: Long, val recType: String, val recDays: Int, val recN: Int,
        val times: String, val startEpochDay: Long, val endEpochDay: Long? = null, val pausedFromEpochDay: Long? = null,
        val pausedUntilEpochDay: Long? = null, val persistentAlarm: Boolean, val dose: String? = null, val note: String? = null,
        val stockCount: Int? = null, val unitsPerDose: Int = 1, val archived: Boolean = false, val pastPauses: String = "",
    )

    @Serializable private data class LogDto(
        val reminderId: Long, val epochDay: Long, val minuteOfDay: Int, val status: String, val reminds: Int, val updatedAtMillis: Long,
    )

    @Serializable private data class FileDto(
        val app: String = "hatirlatici", val version: Int,
        val categories: List<CategoryDto>, val reminders: List<ReminderDto>, val logs: List<LogDto>,
    )

    @Serializable private data class VersionProbe(val app: String? = null, val version: Int = 0)

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(b: BackupData): String = json.encodeToString(
        FileDto.serializer(),
        FileDto(
            version = VERSION,
            categories = b.categories.map { it.toEntity().let { e -> CategoryDto(e.id, e.name, e.colorArgb, e.icon, e.key) } },
            reminders = b.reminders.map {
                it.toEntity().let { e ->
                    ReminderDto(e.id, e.title, e.categoryId, e.recType, e.recDays, e.recN, e.times, e.startEpochDay, e.endEpochDay,
                        e.pausedFromEpochDay, e.pausedUntilEpochDay, e.persistentAlarm, e.dose, e.note, e.stockCount, e.unitsPerDose, e.archived, e.pastPauses)
                }
            },
            logs = b.logs.map { it.toEntity().let { e -> LogDto(e.reminderId, e.epochDay, e.minuteOfDay, e.status, e.reminds, e.updatedAtMillis) } },
        ),
    )

    fun decode(text: String): Result<BackupData> = runCatching {
        val probe = try { json.decodeFromString(VersionProbe.serializer(), text) } catch (e: Exception) { throw BackupFormatException(false, e) }
        if (probe.app != "hatirlatici") throw BackupFormatException(false)
        if (probe.version > VERSION) throw BackupFormatException(true)
        val f = try { json.decodeFromString(FileDto.serializer(), text) } catch (e: Exception) { throw BackupFormatException(false, e) }
        try {
            BackupData(
                version = f.version,
                categories = f.categories.map { CategoryEntity(it.id, it.name, it.colorArgb, it.icon, it.key).toDomain() },
                reminders = f.reminders.map {
                    ReminderEntity(it.id, it.title, it.categoryId, it.recType, it.recDays, it.recN, it.times, it.startEpochDay,
                        it.endEpochDay, it.pausedFromEpochDay, it.pausedUntilEpochDay, it.persistentAlarm, it.dose, it.note,
                        it.stockCount, it.unitsPerDose, it.archived, it.pastPauses).toDomain()
                },
                logs = f.logs.map { DoseLogEntity(it.reminderId, it.epochDay, it.minuteOfDay, it.status, it.reminds, it.updatedAtMillis).toDomain() },
            )
        } catch (e: Exception) { throw BackupFormatException(false, e) }
    }
}
