package jp.meishireader.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcProCheckTest {

    private fun handleNfcButtonClick(
        isPro: Boolean,
        onPromptJoinPro: (String) -> Unit,
        onStartWriter: () -> Unit
    ) {
        if (!isPro) {
            onPromptJoinPro("NFC Tag Writing")
        } else {
            onStartWriter()
        }
    }

    @Test
    fun testFreeUserWithOverrideOffCallsPromptJoinProAndNeverStartsWriter() {
        val isRealProUnlocked = false
        val debugForcePro = false
        val isDebugBuild = true

        val isPro = isProActive(hasRealProPurchase = isRealProUnlocked, debugForcePro = debugForcePro, isDebugBuild = isDebugBuild)

        var promptCalled = false
        var promptedFeatureName = ""
        var writerStarted = false

        handleNfcButtonClick(
            isPro = isPro,
            onPromptJoinPro = { featureName ->
                promptCalled = true
                promptedFeatureName = featureName
            },
            onStartWriter = {
                writerStarted = true
            }
        )

        assertFalse("Pro status must be false for free user with override OFF", isPro)
        assertTrue("Free user click must invoke promptJoinPro", promptCalled)
        assertEquals("NFC Tag Writing", promptedFeatureName)
        assertFalse("Free user click must NEVER start the NFC writer", writerStarted)
    }

    @Test
    fun testProUserStartsWriter() {
        val isPro = isProActive(hasRealProPurchase = true, debugForcePro = false, isDebugBuild = false)

        var promptCalled = false
        var writerStarted = false

        handleNfcButtonClick(
            isPro = isPro,
            onPromptJoinPro = { promptCalled = true },
            onStartWriter = { writerStarted = true }
        )

        assertTrue("Pro user status must be true", isPro)
        assertFalse("Pro user click must not prompt join Pro", promptCalled)
        assertTrue("Pro user click must start the NFC writer", writerStarted)
    }

    @Test
    fun testShouldShareCardPureLogic() {
        assertFalse("Switch OFF and Free User must return false", shouldShareCard(switchOn = false, isPro = false))
        assertFalse("Switch ON and Free User must return false", shouldShareCard(switchOn = true, isPro = false))
        assertFalse("Switch OFF and Pro User must return false", shouldShareCard(switchOn = false, isPro = true))
        assertTrue("Switch ON and Pro User must return true", shouldShareCard(switchOn = true, isPro = true))
    }
}
