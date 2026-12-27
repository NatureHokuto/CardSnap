package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeaderStateTest {

    @Test
    fun testHeaderBadgeForNonProUser() {
        val badge = getHeaderBadgeText(isPro = false, isOnlyDebugPro = false)
        assertNull("Non-Pro user must show no badge in top header", badge)
    }

    @Test
    fun testHeaderBadgeForProUser() {
        val badge = getHeaderBadgeText(isPro = true, isOnlyDebugPro = false)
        assertEquals("PRO", badge)
    }

    @Test
    fun testHeaderBadgeForDebugProUser() {
        val badge = getHeaderBadgeText(isPro = true, isOnlyDebugPro = true)
        assertEquals("DEBUG PRO", badge)
    }
}
