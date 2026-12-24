package jp.meishireader.app

import java.io.File

object CardPathHelper {

    fun getPermanentCardFile(baseDir: File, uuidStr: String): File {
        val targetDir = File(baseDir, "scanned_cards")
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        return File(targetDir, "card_$uuidStr.jpg")
    }

    fun isPathValid(path: String, fileExistsCheck: (String) -> Boolean = { File(it).exists() }): Boolean {
        if (path.isBlank()) return false
        return fileExistsCheck(path)
    }

    fun resolveCardPath(
        primaryPath: String,
        secondaryPath: String = "",
        fileExistsCheck: (String) -> Boolean = { File(it).exists() }
    ): String {
        if (isPathValid(primaryPath, fileExistsCheck)) {
            return primaryPath
        }
        if (isPathValid(secondaryPath, fileExistsCheck)) {
            return secondaryPath
        }
        return primaryPath
    }
}
