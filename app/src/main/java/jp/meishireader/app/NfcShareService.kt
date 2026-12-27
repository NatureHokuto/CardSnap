package jp.meishireader.app

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

class NfcShareService : HostApduService() {

    private val emulator = Type4TagEmulator()

    override fun processCommandApdu(apdu: ByteArray?, extras: Bundle?): ByteArray {
        if (apdu == null) return Type4TagEmulator.SW_FILE_NOT_FOUND

        val storage = LocalStorage(applicationContext)
        val isRealProUnlocked = storage.isProUnlocked
        val debugForceProState = storage.debugForcePro
        val isPro = isProActive(
            hasRealProPurchase = isRealProUnlocked,
            debugForcePro = debugForceProState,
            isDebugBuild = BuildConfig.DEBUG
        )

        val isSharingAllowed = shouldShareCard(switchOn = storage.isNfcSharingEnabled, isPro = isPro)
        if (!isSharingAllowed) {
            return Type4TagEmulator.SW_FILE_NOT_FOUND
        }

        val profile = storage.getUserProfile()
        val vCardText = profile.toVCard()
        emulator.setVCardPayload(vCardText)

        return emulator.processCommandApdu(apdu)
    }

    override fun onDeactivated(reason: Int) {
        emulator.reset()
    }
}
