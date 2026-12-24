package jp.meishireader.app

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ContrastRatioTest {

    private fun relativeLuminance(r: Int, g: Int, b: Int): Double {
        fun sRGB(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * sRGB(r) + 0.7152 * sRGB(g) + 0.0722 * sRGB(b)
    }

    private fun contrastRatio(lum1: Double, lum2: Double): Double {
        val l1 = maxOf(lum1, lum2)
        val l2 = minOf(lum1, lum2)
        return (l1 + 0.05) / (l2 + 0.05)
    }

    private fun blend(fg: Triple<Int, Int, Int>, alpha: Float, bg: Triple<Int, Int, Int>): Triple<Int, Int, Int> {
        val r = (alpha * fg.first + (1 - alpha) * bg.first).toInt()
        val g = (alpha * fg.second + (1 - alpha) * bg.second).toInt()
        val b = (alpha * fg.third + (1 - alpha) * bg.third).toInt()
        return Triple(r, g, b)
    }

    @Test
    fun testLightModeIndicatorContrast() {
        val teal = Triple(14, 124, 134)
        val white = Triple(255, 255, 255)
        val navyDark = Triple(8, 28, 52)

        val indicatorLight = blend(teal, 0.70f, white)

        val lumIndicator = relativeLuminance(indicatorLight.first, indicatorLight.second, indicatorLight.third)
        val lumNavy = relativeLuminance(navyDark.first, navyDark.second, navyDark.third)

        val contrastNavyVsIndicator = contrastRatio(lumNavy, lumIndicator)

        System.out.printf("Light Mode Indicator Color (Teal 70%% over White): R=%d, G=%d, B=%d%n", indicatorLight.first, indicatorLight.second, indicatorLight.third)
        System.out.printf("Contrast Navy text vs Light Indicator: %.2f:1%n", contrastNavyVsIndicator)

        assertTrue("Navy text against Light Indicator must meet or exceed 4.5:1", contrastNavyVsIndicator >= 4.5)
    }

    @Test
    fun testDarkModeIndicatorContrast() {
        val darkTeal = Triple(76, 209, 224)
        val darkSurface = Triple(18, 31, 48)
        val white = Triple(255, 255, 255)

        val indicatorDark = blend(darkTeal, 0.50f, darkSurface)

        val lumIndicatorDark = relativeLuminance(indicatorDark.first, indicatorDark.second, indicatorDark.third)
        val lumWhite = relativeLuminance(white.first, white.second, white.third)
        val lumDarkSurface = relativeLuminance(darkSurface.first, darkSurface.second, darkSurface.third)

        val contrastWhiteVsDarkIndicator = contrastRatio(lumWhite, lumIndicatorDark)
        val contrastDarkIndicatorVsSurface = contrastRatio(lumIndicatorDark, lumDarkSurface)

        System.out.printf("Dark Mode Indicator Color (DarkTeal 50%% over DarkSurface): R=%d, G=%d, B=%d%n", indicatorDark.first, indicatorDark.second, indicatorDark.third)
        System.out.printf("Contrast White text vs Dark Indicator: %.2f:1%n", contrastWhiteVsDarkIndicator)
        System.out.printf("Contrast Dark Indicator vs Dark Surface: %.2f:1%n", contrastDarkIndicatorVsSurface)

        assertTrue("White text against Dark Indicator must meet or exceed 4.5:1", contrastWhiteVsDarkIndicator >= 4.5)
        assertTrue("Dark Indicator vs Dark Surface must meet or exceed 3:1", contrastDarkIndicatorVsSurface >= 3.0)
    }
}
