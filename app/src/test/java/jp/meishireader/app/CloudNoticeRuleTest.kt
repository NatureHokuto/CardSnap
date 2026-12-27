package jp.meishireader.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudNoticeRuleTest {
    @Test
    fun noticeNeededWhenCloudUsedAndNotAcknowledged() {
        assertTrue(needsCloudNotice(cloudWillBeUsed = true, alreadyAcknowledged = false))
    }

    @Test
    fun noNoticeWhenAlreadyAcknowledged() {
        assertFalse(needsCloudNotice(cloudWillBeUsed = true, alreadyAcknowledged = true))
    }

    @Test
    fun noNoticeWhenCloudNotUsed() {
        assertFalse(needsCloudNotice(cloudWillBeUsed = false, alreadyAcknowledged = false))
    }

    @Test
    fun noNoticeWhenNothingApplies() {
        assertFalse(needsCloudNotice(cloudWillBeUsed = false, alreadyAcknowledged = true))
    }
}