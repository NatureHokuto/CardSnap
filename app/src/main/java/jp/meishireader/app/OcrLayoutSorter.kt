package jp.meishireader.app

import kotlin.math.abs

data class OcrBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val text: String
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isVertical: Boolean get() = height > width
}

object OcrLayoutSorter {

    fun sortBoxes(boxes: List<OcrBox>): List<OcrBox> {
        if (boxes.isEmpty()) return emptyList()
        if (boxes.size == 1) return boxes

        val isOverallVertical = boxes.count { it.isVertical } > (boxes.size / 2)

        return if (isOverallVertical) {
            sortVerticalColumns(boxes)
        } else {
            sortHorizontalRows(boxes)
        }
    }

    private fun sortHorizontalRows(boxes: List<OcrBox>): List<OcrBox> {
        val sortedHeights = boxes.map { it.height }.sorted()
        val medianHeight = sortedHeights[sortedHeights.size / 2]
        val yTolerance = (medianHeight / 2).coerceAtLeast(6)

        val rows = mutableListOf<MutableList<OcrBox>>()
        val sortedByTop = boxes.sortedBy { it.top }

        for (box in sortedByTop) {
            val matchingRow = rows.find { row ->
                val avgTop = row.map { it.top }.average()
                abs(box.top - avgTop) <= yTolerance
            }
            if (matchingRow != null) {
                matchingRow.add(box)
            } else {
                rows.add(mutableListOf(box))
            }
        }

        return rows.sortedBy { row -> row.map { it.top }.average() }
            .flatMap { row -> row.sortedBy { it.left } }
    }

    private fun sortVerticalColumns(boxes: List<OcrBox>): List<OcrBox> {
        val vertBoxes = boxes.filter { it.isVertical }
        val horizBoxes = boxes.filter { !it.isVertical }

        if (vertBoxes.isEmpty()) {
            return sortHorizontalRows(boxes)
        }

        val sortedWidths = vertBoxes.map { it.width }.sorted()
        val medianWidth = sortedWidths[sortedWidths.size / 2]
        val xTolerance = (medianWidth / 2).coerceAtLeast(6)

        val columns = mutableListOf<MutableList<OcrBox>>()
        val sortedByRight = vertBoxes.sortedByDescending { it.right }

        for (box in sortedByRight) {
            val matchingColumn = columns.find { col ->
                val avgRight = col.map { it.right }.average()
                abs(box.right - avgRight) <= xTolerance
            }
            if (matchingColumn != null) {
                matchingColumn.add(box)
            } else {
                columns.add(mutableListOf(box))
            }
        }

        val sortedVert = columns.sortedByDescending { col -> col.map { it.right }.average() }
            .flatMap { col -> col.sortedBy { it.top } }

        if (horizBoxes.isEmpty()) return sortedVert

        val result = mutableListOf<OcrBox>()
        var vertIndex = 0
        for (hBox in horizBoxes.sortedBy { it.top }) {
            while (vertIndex < sortedVert.size && sortedVert[vertIndex].top < hBox.top) {
                result.add(sortedVert[vertIndex])
                vertIndex++
            }
            result.add(hBox)
        }
        while (vertIndex < sortedVert.size) {
            result.add(sortedVert[vertIndex])
            vertIndex++
        }
        return result
    }
}
