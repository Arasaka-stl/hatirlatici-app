package org.hatirlatici.ui.common

import android.content.res.Resources
import org.hatirlatici.R
import org.hatirlatici.domain.model.Category

/**
 * The four built-in categories are stored with their Turkish names. While the user hasn't renamed one, it is
 * shown in the app's language; a renamed or user-made category keeps exactly what the user typed.
 */
private val seeded = mapOf(
    "medication" to ("İlaç" to R.string.category_medication),
    "vitamin" to ("Vitamin" to R.string.category_vitamin),
    "sport" to ("Spor" to R.string.category_sport),
    "other" to ("Diğer" to R.string.category_other),
)

fun Category.displayName(res: Resources): String {
    val (stored, label) = seeded[key] ?: return name
    return if (name.trim() == stored) res.getString(label) else name
}
