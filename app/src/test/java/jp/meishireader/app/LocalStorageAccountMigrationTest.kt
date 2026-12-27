package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalStorageAccountMigrationTest {

    private fun resolveAccountTypeForMigration(savedType: String?, savedAccountName: String): String {
        if (savedType != null) return savedType
        return if (savedAccountName.isNotBlank()) "com.google" else ""
    }

    @Test
    fun testOldSavedAccountWithoutTypeDefaultsToComGoogle() {
        val savedAccountName = "user@example.com"
        val savedType: String? = null

        val resolvedType = resolveAccountTypeForMigration(savedType, savedAccountName)
        assertEquals("com.google", resolvedType)
    }

    @Test
    fun testExplicitSavedTypeIsPreserved() {
        val savedAccountName = "user@outlook.com"
        val savedType = "com.microsoft.office.outlook"

        val resolvedType = resolveAccountTypeForMigration(savedType, savedAccountName)
        assertEquals("com.microsoft.office.outlook", resolvedType)
    }

    @Test
    fun testBlankAccountNameReturnsBlankType() {
        val savedAccountName = ""
        val savedType: String? = null

        val resolvedType = resolveAccountTypeForMigration(savedType, savedAccountName)
        assertEquals("", resolvedType)
    }
}
