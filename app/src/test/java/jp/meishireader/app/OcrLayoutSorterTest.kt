package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLayoutSorterTest {

    @Test
    fun testHorizontalLayoutSortedTopToBottomThenLeftToRight() {
        val box1 = OcrBox(left = 10, top = 100, right = 200, bottom = 130, text = "Header Line")
        val box2 = OcrBox(left = 10, top = 200, right = 100, bottom = 230, text = "Left Line")
        val box3 = OcrBox(left = 150, top = 200, right = 300, bottom = 230, text = "Right Line")

        val sorted = OcrLayoutSorter.sortBoxes(listOf(box3, box1, box2))

        assertEquals(listOf(box1, box2, box3), sorted)
    }

    @Test
    fun testHorizontalLayoutWithJitteredTopCoordinatesGroupsSameRow() {
        // Line 1: Company Name (top ~ 100, height = 30, median height = 30 -> yTolerance = 15)
        val box1 = OcrBox(left = 20, top = 100, right = 300, bottom = 130, text = "Company Name")

        // Line 2: Left title (top = 200) and Right title (top = 208, jittered within yTolerance of 15)
        val box2 = OcrBox(left = 20, top = 200, right = 150, bottom = 230, text = "Title Left")
        val box3 = OcrBox(left = 180, top = 208, right = 350, bottom = 238, text = "Title Right")

        val sorted = OcrLayoutSorter.sortBoxes(listOf(box3, box1, box2))

        assertEquals(listOf(box1, box2, box3), sorted)
    }

    @Test
    fun testVerticalLayoutSortedRightToLeftColumnsThenTopToBottom() {
        val rightColTop = OcrBox(left = 270, top = 50, right = 300, bottom = 400, text = "Right Column Top")
        val rightColBot = OcrBox(left = 270, top = 450, right = 300, bottom = 700, text = "Right Column Bottom")
        val midCol = OcrBox(left = 170, top = 50, right = 200, bottom = 600, text = "Middle Column")
        val leftCol = OcrBox(left = 70, top = 50, right = 100, bottom = 500, text = "Left Column")

        val sorted = OcrLayoutSorter.sortBoxes(listOf(leftCol, midCol, rightColBot, rightColTop))

        assertEquals(listOf(rightColTop, rightColBot, midCol, leftCol), sorted)
    }

    @Test
    fun testVerticalLayoutWithJitteredRightCoordinatesGroupsSameColumn() {
        // Vertical boxes (height > width, width = 30, xTolerance = 15)
        // Right column: top box (right = 300) and bottom box (right = 308, jittered)
        val rightTop = OcrBox(left = 270, top = 50, right = 300, bottom = 350, text = "Right Top")
        val rightBot = OcrBox(left = 272, top = 380, right = 308, bottom = 680, text = "Right Bottom")

        // Left column: (right = 100)
        val leftCol = OcrBox(left = 70, top = 50, right = 100, bottom = 500, text = "Left Col")

        val sorted = OcrLayoutSorter.sortBoxes(listOf(leftCol, rightBot, rightTop))

        assertEquals(listOf(rightTop, rightBot, leftCol), sorted)
    }

    @Test
    fun testMixedCardLayout() {
        // Mixed layout: majority vertical boxes (3 vertical, 1 horizontal)
        val vert1 = OcrBox(left = 260, top = 50, right = 290, bottom = 450, text = "Vert 1 (Right)")
        val vert2 = OcrBox(left = 180, top = 50, right = 210, bottom = 450, text = "Vert 2 (Mid)")
        val vert3 = OcrBox(left = 100, top = 50, right = 130, bottom = 450, text = "Vert 3 (Left)")
        val horizFooter = OcrBox(left = 50, top = 500, right = 350, bottom = 520, text = "Horizontal Footer")

        val sorted = OcrLayoutSorter.sortBoxes(listOf(horizFooter, vert3, vert1, vert2))

        assertEquals(listOf(vert1, vert2, vert3, horizFooter), sorted)
    }
}
