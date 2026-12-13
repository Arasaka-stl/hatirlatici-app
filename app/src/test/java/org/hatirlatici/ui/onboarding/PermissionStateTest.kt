package org.hatirlatici.ui.onboarding

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionStateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allGranted_falseIfAnyMissing() {
        assertTrue(PermissionState(true, true, true, true).allGranted())
        assertFalse(PermissionState(true, true, true, false).allGranted())
        assertFalse(PermissionState(false, true, true, true).allGranted())
    }

    @Test fun honorDetection() {
        assertTrue(isHonorOrHuawei("HONOR"))
        assertTrue(isHonorOrHuawei("Huawei"))
        assertFalse(isHonorOrHuawei("samsung"))
    }

    @Test fun oemDetection() {
        assertEquals(Oem.HONOR, Oem.of("HONOR", "HONOR"))
        assertEquals(Oem.HONOR, Oem.of("HUAWEI", "HUAWEI"))
        assertEquals(Oem.XIAOMI, Oem.of("Xiaomi", "Redmi"))
        assertEquals(Oem.XIAOMI, Oem.of("Xiaomi", "POCO"))
        assertEquals(Oem.SAMSUNG, Oem.of("samsung", "samsung"))
        assertEquals(Oem.OPPO, Oem.of("OnePlus", "OnePlus"))
        assertEquals(Oem.OPPO, Oem.of("realme", "realme"))
        assertEquals(Oem.VIVO, Oem.of("vivo", "iQOO"))
        assertEquals(Oem.OTHER, Oem.of("Google", "google"))
        assertTrue(PermissionIntents.autoStart(Oem.XIAOMI).isNotEmpty())
        assertTrue(PermissionIntents.autoStart(Oem.OTHER).isEmpty())
    }

    @Test fun onboarding_showsTheMakersCard_onlyWhenGiven() {
        val oem = androidx.compose.runtime.mutableStateOf<Oem?>(Oem.HONOR)
        compose.setContent { OnboardingScreen(PermissionState(false, true, true, false), oem.value, {}, {}) }
        compose.onNodeWithTag("honor_card").assertExists()
        compose.onNodeWithTag("perm_notifications").assertExists()
        oem.value = Oem.XIAOMI
        compose.waitForIdle()
        compose.onNodeWithTag("honor_card").assertDoesNotExist()
        compose.onNodeWithTag("oem_card").assertExists()
        oem.value = null
        compose.waitForIdle()
        compose.onNodeWithTag("oem_card").assertDoesNotExist()
    }
}
