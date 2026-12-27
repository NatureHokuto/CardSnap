package jp.meishireader.app

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkedInNormalizationTest {

    @Test
    fun testNormalizeLinkedInUrl() {
        assertEquals("https://www.linkedin.com/in/jane-doe", normalizeLinkedInUrl("jane-doe"))
        assertEquals("https://www.linkedin.com/in/jane.doe", normalizeLinkedInUrl("jane.doe"))
        assertEquals("https://www.linkedin.com/in/jane", normalizeLinkedInUrl("linkedin.com/in/jane"))
        assertEquals("https://www.linkedin.com/company/acme", normalizeLinkedInUrl("https://www.linkedin.com/company/acme"))
        assertEquals("https://www.linkedin.com/in/jane-doe", normalizeLinkedInUrl("http://linkedin.com/in/jane-doe"))
        assertEquals("https://www.linkedin.com/in/jane-doe", normalizeLinkedInUrl("https://www.linkedin.com/in/jane-doe/"))
        assertEquals("https://www.linkedin.com/in/jane-doe", normalizeLinkedInUrl("https://www.linkedin.com/in/jane-doe?src=share"))
        assertEquals("", normalizeLinkedInUrl(""))
        assertEquals("", normalizeLinkedInUrl("   "))
        assertEquals("not a valid link", normalizeLinkedInUrl("not a valid link"))
    }

    @Test
    fun testIsValidLinkedInInputValidation() {
        assertTrue(isValidLinkedInInput(""))
        assertTrue(isValidLinkedInInput("   "))
        assertTrue(isValidLinkedInInput("jane.doe"))
        assertTrue(isValidLinkedInInput("linkedin.com/in/jane"))
        assertTrue(isValidLinkedInInput("https://www.linkedin.com/company/acme"))
        assertFalse(isValidLinkedInInput("not a valid link"))
        assertFalse(isValidLinkedInInput("example.com"))
        assertFalse(isValidLinkedInInput("company.org"))
        assertFalse(isValidLinkedInInput("http://example.com"))
        assertFalse(isValidLinkedInInput("www.example.com"))
    }

    @Test
    fun testLinkedinForExport() {
        assertEquals("", linkedinForExport(""))
        assertEquals("", linkedinForExport("   "))
        assertEquals("", linkedinForExport("not a valid link"))
        assertEquals("", linkedinForExport("example.com"))
        assertEquals("https://www.linkedin.com/in/jane.doe", linkedinForExport("jane.doe"))
        assertEquals("https://www.linkedin.com/in/jane", linkedinForExport("linkedin.com/in/jane"))
        assertEquals("https://www.linkedin.com/company/acme", linkedinForExport("https://www.linkedin.com/company/acme"))
    }

    @Test
    fun testToVCardExcludesInvalidLinkedInValue() {
        val profileInvalid = UserProfile(
            fullName = "Jane Doe",
            company = "Acme Corp",
            email = "jane@acme.com",
            linkedin = "not a valid link"
        )
        val vCard = profileInvalid.toVCard()
        assertFalse("toVCard must exclude invalid LinkedIn value", vCard.contains("X-SOCIALPROFILE"))
    }

    @Test
    fun testToVCardIncludesValidLinkedInValue() {
        val profileValid = UserProfile(
            fullName = "Jane Doe",
            company = "Acme Corp",
            email = "jane@acme.com",
            linkedin = "jane.doe"
        )
        val vCard = profileValid.toVCard()
        assertTrue("toVCard must include valid LinkedIn URL", vCard.contains("X-SOCIALPROFILE;type=linkedin:https://www.linkedin.com/in/jane.doe"))
    }

    @Test
    fun testOldJsonDeserializationWithoutLinkedinField() {
        val oldCardJson = """
            {
              "id": "card-100",
              "fullName": "Jane Doe",
              "company": "Acme Corp",
              "email": "jane@acme.com"
            }
        """.trimIndent()

        val gson = Gson()
        val card = gson.fromJson(oldCardJson, ScannedCard::class.java)

        assertEquals("card-100", card.id)
        assertEquals("Jane Doe", card.fullName)
        assertEquals("", card.linkedin)

        val oldProfileJson = """
            {
              "fullName": "John Smith",
              "email": "john@smith.com"
            }
        """.trimIndent()

        val profile = gson.fromJson(oldProfileJson, UserProfile::class.java)
        assertEquals("John Smith", profile.fullName)
        assertEquals("", profile.linkedin)
    }

    @Test
    fun testOfflineParserExtractsLinkedInUrlIntoLinkedinFieldInsteadOfWebsite() {
        val lines = listOf(
            "Acme Corp",
            "Jane Doe",
            "jane@acme.com",
            "https://www.linkedin.com/in/jane-doe-ocr",
            "https://www.acme.com"
        )

        val parsed = MeishiReaderParserEngine.parseLines(lines)

        assertEquals("https://www.linkedin.com/in/jane-doe-ocr", parsed.linkedin)
        assertEquals("https://www.acme.com", parsed.website)
    }
}
