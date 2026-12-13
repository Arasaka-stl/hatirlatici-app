package org.hatirlatici.domain.model

data class Category(
    val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val icon: String,
    /** Stable key for seeded categories ("medication", "vitamin", "sport", "other"); null for user-made ones. */
    val key: String? = null,
) {
    /** Medication and vitamins have a dose, a pill count and a stock warning. */
    val tracksStock: Boolean get() = key == MEDICATION || key == VITAMIN

    companion object {
        const val MEDICATION = "medication"
        const val VITAMIN = "vitamin"
    }
}
