package dev.velkipo.vetoring.core.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import dev.velkipo.vetoring.core.data.db.PatternMatchType
import dev.velkipo.vetoring.core.screening.PhoneNumberMatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class ContactPhoneEntry(
    val name: String,
    val number: String,
    val normalizedNumber: String
)

@Singleton
class ContactLookup @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun findContactName(rawOrNormalizedNumber: String?): String? {
        if (!hasContactsPermission()) return null
        val number = rawOrNormalizedNumber?.trim().orEmpty()
        if (number.isBlank()) return null

        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return runCatching {
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun loadContactPhones(): List<ContactPhoneEntry> {
        if (!hasContactsPermission()) return emptyList()

        val result = mutableListOf<ContactPhoneEntry>()
        val seen = mutableSetOf<String>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
                    val rawNumber = if (numCol >= 0) cursor.getString(numCol).orEmpty().trim() else ""
                    val normalized = PhoneNumberMatcher.normalizePattern(rawNumber, PatternMatchType.EXACT)
                    if (normalized.isNotBlank() && seen.add(normalized)) {
                        result.add(
                            ContactPhoneEntry(
                                name = name.ifBlank { rawNumber },
                                number = rawNumber,
                                normalizedNumber = normalized
                            )
                        )
                    }
                }
            }
        }
        return result
    }
}
