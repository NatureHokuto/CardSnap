package jp.meishireader.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactsSearchFieldsTest {

    private val card = ScannedCard(
        id = "a",
        notes = "Introduced by a colleague at the open house",
        email = "test.person@example.com",
        department = "Research Division",
        isSynced = true
    )

    @Test
    fun searchFindsTextInNotesAndReference() {
        assertTrue(matchesContactQuery(card, "open house"))
    }

    @Test
    fun searchFindsEmailAndDepartment() {
        assertTrue(matchesContactQuery(card, "example.com"))
        assertTrue(matchesContactQuery(card, "research"))
    }

    @Test
    fun searchIgnoresTextThatIsInNoField() {
        assertFalse(matchesContactQuery(card, "robotics"))
    }
}