package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildLabelTest {

    @Test
    fun testFormatBuildLabelWithBuildTime() {
        val label = formatBuildLabel(versionName = "2.0", versionCode = 2, buildTime = "2026-12-26 08:50")
        assertEquals("Build 2.0 (2) - 2026-12-26 08:50", label)
    }

    @Test
    fun testFormatBuildLabelWithoutBuildTime() {
        val label = formatBuildLabel(versionName = "2.0", versionCode = 2)
        assertEquals("Build 2.0 (2)", label)
    }

    @Test
    fun testFormatBuildLabelBlankVersionNameDefaultsTo1_0() {
        val label = formatBuildLabel(versionName = "", versionCode = 1)
        assertEquals("Build 1.0 (1)", label)
    }
}
