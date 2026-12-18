package com.example.utils

import android.content.Context
import android.provider.ContactsContract
import com.example.domain.ContactMatch
import com.example.domain.EthiopianPhoneParser
import com.example.permissions.PermissionHelper

interface ContactsLookup {
    fun hasPermission(): Boolean
    fun findContacts(queryName: String): List<ContactMatch>
}

class ContactsHelper(private val context: Context) : ContactsLookup {

    override fun hasPermission(): Boolean {
        return PermissionHelper.isGranted(context, android.Manifest.permission.READ_CONTACTS)
    }

    override fun findContacts(queryName: String): List<ContactMatch> {
        if (!hasPermission()) return emptyList()
        val query = queryName.trim().lowercase()
        if (query.isEmpty()) return emptyList()

        val matches = mutableListOf<ContactMatch>()
        val seenKeys = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
        )

        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$query%")

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)

                while (cursor.moveToNext()) {
                    val id = cursor.getString(idIdx).orEmpty()
                    val name = cursor.getString(nameIdx).orEmpty().trim()
                    val rawNumber = cursor.getString(numIdx).orEmpty().trim()
                    if (name.isEmpty() || rawNumber.isEmpty()) continue

                    val parsed = EthiopianPhoneParser.parse(rawNumber)
                    val normalized = parsed?.normalizedDigits ?: rawNumber.filter { it.isDigit() }
                    val dedupeKey = "${name.lowercase()}:$normalized"
                    if (!seenKeys.add(dedupeKey)) continue

                    val type = cursor.getInt(typeIdx)
                    val customLabel = cursor.getString(labelIdx)
                    val typeLabel = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources,
                        type,
                        customLabel,
                    ).toString()

                    matches.add(
                        ContactMatch(
                            id = id,
                            displayName = name,
                            phoneNumber = parsed?.dialableNumber ?: rawNumber,
                            normalizedNumber = normalized,
                            numberTypeLabel = typeLabel,
                            carrierHint = parsed?.carrierHint,
                        ),
                    )
                }
            }
        }

        // Prioritize exact matches first, then starts-with, then contains
        return matches.sortedWith(
            compareBy<ContactMatch> {
                val lower = it.displayName.lowercase()
                when {
                    lower == query -> 0
                    lower.startsWith(query) -> 1
                    else -> 2
                }
            }.thenBy { it.displayName.lowercase() },
        )
    }
}
