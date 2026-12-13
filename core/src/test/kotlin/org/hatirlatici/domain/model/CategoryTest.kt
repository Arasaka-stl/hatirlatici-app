package org.hatirlatici.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTest {
    private fun cat(key: String?) = Category(name = "x", colorArgb = 0, icon = "x", key = key)

    @Test fun medicationAndVitamin_trackDoseAndStock() {
        assertTrue(cat("medication").tracksStock)
        assertTrue(cat("vitamin").tracksStock)
        assertFalse(cat("sport").tracksStock)
        assertFalse(cat(null).tracksStock)
    }
}
