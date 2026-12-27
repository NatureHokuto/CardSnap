package jp.meishireader.app

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrMatrixTest {

    @Test
    fun testGenerateQrMatrixForBlankProfileVCard() {
        val blankProfile = UserProfile()
        val vCardText = blankProfile.toVCard()

        val matrix = generateQrMatrix(vCardText, size = 420)

        assertNotNull("generateQrMatrix must return non-null BitMatrix for blank profile vCard", matrix)
        assertTrue(matrix!!.width == 420)
        assertTrue(matrix.height == 420)
    }

    @Test
    fun testGenerateQrMatrixForNormalProfileVCard() {
        val normalProfile = UserProfile(
            fullName = "Taro Yamada",
            company = "Acme Corp",
            email = "taro@example.com"
        )
        val vCardText = normalProfile.toVCard()

        val matrix = generateQrMatrix(vCardText, size = 420)

        assertNotNull("generateQrMatrix must return non-null BitMatrix for normal profile vCard", matrix)
        assertTrue(matrix!!.width == 420)
        assertTrue(matrix.height == 420)
    }

    @Test
    fun testGenerateQrMatrixForFullProfileVCardWithLinkedInUrl() {
        val fullProfile = UserProfile(
            fullName = "Hanako Sato",
            jobTitle = "Engineering Director",
            department = "R&D Division",
            company = "Global Tech Japan",
            phone = "03-1234-5678",
            mobile = "090-9876-5432",
            email = "hanako.sato@globaltech.co.jp",
            website = "https://globaltech.co.jp",
            address = "1-2-3 Marunouchi, Chiyoda-ku, Tokyo",
            linkedin = "https://www.linkedin.com/in/hanako-sato"
        )
        val vCardText = fullProfile.toVCard()

        val matrix = generateQrMatrix(vCardText, size = 420)

        assertNotNull("generateQrMatrix must return non-null BitMatrix for full profile vCard with LinkedIn", matrix)
        assertTrue(matrix!!.width == 420)
        assertTrue(matrix.height == 420)
    }
}
