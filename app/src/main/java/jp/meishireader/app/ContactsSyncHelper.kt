package jp.meishireader.app

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncResult(
    val insertedCount: Int,
    val skippedDuplicates: Int,
    val failedCount: Int
)

object ContactsSyncHelper {

    private const val TAG = "MeishiReaderSync"

    fun getContactSyncAccountTypes(): List<String> {
        val syncAdapters = ContentResolver.getSyncAdapterTypes()
        return syncAdapters
            .filter { it.authority == ContactsContract.AUTHORITY && it.supportsUploading() }
            .map { it.accountType }
            .distinct()
    }

    /**
     * Discovers accounts already syncing with Android Contacts
     * using only READ_CONTACTS permission.
     */
    fun getAvailableGoogleAccounts(context: Context): List<String> {
        val accounts = linkedSetOf<String>()
        val contactAccountTypes = getContactSyncAccountTypes()
        val projection = arrayOf(
            ContactsContract.RawContacts.ACCOUNT_NAME,
            ContactsContract.RawContacts.ACCOUNT_TYPE
        )
        try {
            val selection = if (contactAccountTypes.isNotEmpty()) {
                "${ContactsContract.RawContacts.ACCOUNT_TYPE} IN (${contactAccountTypes.joinToString(",") { "'$it'" }})"
            } else {
                "${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NOT NULL"
            }
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                projection,
                selection,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0) {
                        val acc = cursor.getString(nameIdx)
                        if (!acc.isNullOrBlank()) accounts.add(acc)
                    }
                }
            }
        } catch (_: Exception) {
            Log.w(TAG, "Failed to query contact accounts")
        }
        Log.d(TAG, "Available contact accounts count: ${accounts.size}")
        return accounts.toList()
    }

    suspend fun syncBatchToGoogleContacts(
        context: Context,
        cards: List<ScannedCard>,
        gmailAccount: String,
        accountType: String? = null,
        skipDuplicates: Boolean = true
    ): Pair<SyncResult, List<String>> = withContext(Dispatchers.IO) {
        var inserted = 0
        var skipped = 0
        var failed = 0
        val syncedCardIds = mutableListOf<String>()

        val accountName = gmailAccount.takeIf { it.isNotBlank() }
        val resolvedAccountType = if (accountName != null) {
            accountType.takeIf { !it.isNullOrBlank() } ?: "com.google"
        } else null
        Log.d(TAG, "Starting sync: cards=${cards.size}, hasAccount=${accountName != null}, skipDuplicates=$skipDuplicates")

        for (card in cards) {
            if (card.fullName.isBlank() && card.email.isBlank() &&
                card.workPhone.isBlank() && card.mobilePhone.isBlank() && card.company.isBlank()
            ) {
                Log.w(TAG, "Skip empty card id=${card.id}")
                failed++
                continue
            }

            val lookupPhone = card.mobilePhone.ifBlank { card.workPhone }
            if (skipDuplicates && contactAlreadyExists(context, card.email, lookupPhone)) {
                Log.d(TAG, "Duplicate matched id=${card.id}")
                skipped++
                syncedCardIds.add(card.id)
                continue
            }

            try {
                val ops = buildContactOperations(card, accountName, resolvedAccountType)
                val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                inserted++
                syncedCardIds.add(card.id)
                Log.d(TAG, "Inserted contact id=${card.id} ops=${ops.size} results=${results.size}")
            } catch (_: Exception) {
                failed++
                Log.e(TAG, "Failed inserting card id=${card.id}")
            }
        }

        val summary = SyncResult(inserted, skipped, failed)
        Log.d(TAG, "Sync complete: inserted=$inserted, skipped=$skipped, failed=$failed, syncedIds=${syncedCardIds.size}")
        Pair(summary, syncedCardIds)
    }

    private fun contactAlreadyExists(context: Context, email: String, phone: String): Boolean {
        if (email.isNotBlank()) {
            val uri = ContactsContract.CommonDataKinds.Email.CONTENT_URI
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Email.CONTACT_ID),
                "${ContactsContract.CommonDataKinds.Email.ADDRESS} = ?",
                arrayOf(email.trim()),
                null
            )?.use { if (it.moveToFirst()) return true }
        }
        if (phone.isNotBlank()) {
            val lookupUri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon()
                .appendPath(phone.trim())
                .build()
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { if (it.moveToFirst()) return true }
        }
        return false
    }

    private fun buildContactOperations(
        card: ScannedCard,
        accountName: String?,
        accountType: String?
    ): ArrayList<ContentProviderOperation> {
        val ops = ArrayList<ContentProviderOperation>()
        val rawIndex = 0

        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, accountType)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, accountName)
                .build()
        )

        if (card.fullName.isNotBlank() || card.phoneticName.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, card.fullName)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.PHONETIC_GIVEN_NAME, card.phoneticName)
                    .build()
            )
        }

        if (card.company.isNotBlank() || card.department.isNotBlank() || card.jobTitle.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, card.company)
                    .withValue(ContactsContract.CommonDataKinds.Organization.DEPARTMENT, card.department)
                    .withValue(ContactsContract.CommonDataKinds.Organization.TITLE, card.jobTitle)
                    .withValue(
                        ContactsContract.CommonDataKinds.Organization.TYPE,
                        ContactsContract.CommonDataKinds.Organization.TYPE_WORK
                    )
                    .build()
            )
        }

        if (card.workPhone.isNotBlank()) {
            ops.add(phoneOp(rawIndex, card.workPhone, ContactsContract.CommonDataKinds.Phone.TYPE_WORK))
        }
        if (card.mobilePhone.isNotBlank()) {
            ops.add(phoneOp(rawIndex, card.mobilePhone, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE))
        }
        if (card.fax.isNotBlank()) {
            ops.add(phoneOp(rawIndex, card.fax, ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK))
        }

        if (card.email.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, card.email)
                    .withValue(
                        ContactsContract.CommonDataKinds.Email.TYPE,
                        ContactsContract.CommonDataKinds.Email.TYPE_WORK
                    )
                    .build()
            )
        }

        if (card.website.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Website.URL, card.website)
                    .withValue(
                        ContactsContract.CommonDataKinds.Website.TYPE,
                        ContactsContract.CommonDataKinds.Website.TYPE_WORK
                    )
                    .build()
            )
        }

        if (card.linkedin.isNotBlank()) {
            val exportUrl = linkedinForExport(card.linkedin)
            if (exportUrl.isNotBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.Website.URL, exportUrl)
                        .withValue(
                            ContactsContract.CommonDataKinds.Website.TYPE,
                            ContactsContract.CommonDataKinds.Website.TYPE_OTHER
                        )
                        .build()
                )
            }
        }

        if (card.address.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS, card.address)
                    .withValue(
                        ContactsContract.CommonDataKinds.StructuredPostal.TYPE,
                        ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK
                    )
                    .build()
            )
        }

        if (card.notes.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Note.NOTE, card.notes)
                    .build()
            )
        }

        return ops
    }

    private fun phoneOp(rawIndex: Int, number: String, type: Int): ContentProviderOperation {
        return ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
            )
            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number)
            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, type)
            .build()
    }
}
