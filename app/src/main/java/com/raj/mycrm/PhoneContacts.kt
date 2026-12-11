package com.raj.mycrm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone

/**
 * Reads one contact picked in the phone's own contact picker. The picker lets the app read only that
 * contact, so the app needs no contacts permission and never sees the rest of the phone book.
 * Nothing is stored: the fields only fill the form, and Raj checks them before Save.
 */
object PhoneContacts {
    /** Opens the picker on phone numbers, so the number Raj taps is the one filled in. */
    fun pickIntent() = Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)

    fun read(context: Context, uri: Uri): PhoneContact? {
        val cr = context.contentResolver
        var name = ""
        var number = ""
        var contactId: Long? = null
        cr.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.CONTACT_ID), null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            name = c.getString(0).orEmpty()
            number = c.getString(1).orEmpty()
            contactId = if (c.isNull(2)) null else c.getLong(2)
        } ?: return null
        val emails = mutableListOf<String>()
        var company = ""
        var title = ""
        // Email and job title sit in other rows of the same contact. Some phones let the picker's
        // one-contact grant cover them, some don't; then only name and number are filled.
        val id = contactId
        if (id != null) try {
            cr.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1, Organization.TITLE),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN (?, ?)",
                arrayOf(id.toString(), Email.CONTENT_ITEM_TYPE, Organization.CONTENT_ITEM_TYPE),
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val v = c.getString(1).orEmpty()
                    when (c.getString(0)) {
                        Email.CONTENT_ITEM_TYPE -> if (v.isNotBlank()) emails += v
                        Organization.CONTENT_ITEM_TYPE -> {
                            if (company.isBlank()) company = v
                            if (title.isBlank()) title = c.getString(2).orEmpty()
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            // No access beyond the picked number: name and number are enough to start with.
        }
        return PhoneContact(name, listOf(number), emails, company, title)
    }
}
