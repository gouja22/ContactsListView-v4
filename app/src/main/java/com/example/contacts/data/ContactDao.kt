package com.example.contacts.data

import android.content.Context
import android.database.Cursor

/**
 * Accès aux données (DAO) de la table contacts, en SQLite pur.
 *
 * - Toutes les valeurs saisies passent par des selectionArgs (« ? »)
 *   → aucune concaténation de texte utilisateur dans le SQL (pas d'injection SQL).
 * - Chaque Cursor est fermé automatiquement grâce à Cursor.use { }.
 */
class ContactDao(context: Context) {

    private val dbHelper = ContactDbHelper.getInstance(context)

    /** Insère un contact et renvoie son nouvel id (ou -1 en cas d'erreur). */
    fun insert(contact: Contact): Long =
        dbHelper.writableDatabase.insert(
            ContactContract.TABLE_NAME,
            null,
            contact.toContentValues()
        )

    /** Met à jour le contact identifié par contact.id. Renvoie le nombre de lignes modifiées. */
    fun update(contact: Contact): Int =
        dbHelper.writableDatabase.update(
            ContactContract.TABLE_NAME,
            contact.toContentValues(),
            "${ContactContract.COLUMN_ID} = ?",
            arrayOf(contact.id.toString())
        )

    /** Supprime le contact d'identifiant [id]. Renvoie le nombre de lignes supprimées. */
    fun delete(id: Long): Int =
        dbHelper.writableDatabase.delete(
            ContactContract.TABLE_NAME,
            "${ContactContract.COLUMN_ID} = ?",
            arrayOf(id.toString())
        )

    /** Tous les contacts, triés par nom puis prénom, sans tenir compte de la casse. */
    fun getAll(): List<Contact> =
        dbHelper.readableDatabase.query(
            ContactContract.TABLE_NAME,
            ContactContract.ALL_COLUMNS,
            null, null, null, null,
            ORDER_BY
        ).use { it.toContactList() }

    /** Le contact d'identifiant [id], ou null s'il n'existe pas. */
    fun getById(id: Long): Contact? =
        dbHelper.readableDatabase.query(
            ContactContract.TABLE_NAME,
            ContactContract.ALL_COLUMNS,
            "${ContactContract.COLUMN_ID} = ?",
            arrayOf(id.toString()),
            null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toContact() else null
        }

    /**
     * Recherche (insensible à la casse) sur nom, prénom et téléphone (en ignorant les espaces).
     * Texte vide → tous les contacts.
     * Les caractères spéciaux de LIKE (% et _) saisis par l'utilisateur sont échappés.
     */
    fun search(texte: String): List<Contact> {
        val q = texte.trim()
        if (q.isEmpty()) return getAll()

        val pattern = escapeLikePattern(q)
        val patternTelephone = escapeLikePattern(q.filterNot { it.isWhitespace() })

        // En SQLite, LIKE est déjà insensible à la casse (caractères ASCII).
        val selection = """
            ${ContactContract.COLUMN_NOM} LIKE ? ESCAPE '\'
            OR ${ContactContract.COLUMN_PRENOM} LIKE ? ESCAPE '\'
            OR REPLACE(${ContactContract.COLUMN_TELEPHONE}, ' ', '') LIKE ? ESCAPE '\'
        """.trimIndent()

        return dbHelper.readableDatabase.query(
            ContactContract.TABLE_NAME,
            ContactContract.ALL_COLUMNS,
            selection,
            arrayOf(pattern, pattern, patternTelephone),
            null, null,
            ORDER_BY
        ).use { it.toContactList() }
    }

    private fun escapeLikePattern(texte: String): String =
        "%" + texte.replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_") + "%"

    // ---------------------------------------------------------------------
    // Conversion Cursor → Contact
    // ---------------------------------------------------------------------

    private fun Cursor.toContactList(): List<Contact> {
        val list = ArrayList<Contact>(count)
        while (moveToNext()) list.add(toContact())
        return list
    }

    private fun Cursor.toContact(): Contact {
        val iId = getColumnIndexOrThrow(ContactContract.COLUMN_ID)
        val iNom = getColumnIndexOrThrow(ContactContract.COLUMN_NOM)
        val iPrenom = getColumnIndexOrThrow(ContactContract.COLUMN_PRENOM)
        val iTel = getColumnIndexOrThrow(ContactContract.COLUMN_TELEPHONE)
        val iEmail = getColumnIndexOrThrow(ContactContract.COLUMN_EMAIL)
        val iPhoto = getColumnIndexOrThrow(ContactContract.COLUMN_PHOTO_URI)
        val iLat = getColumnIndexOrThrow(ContactContract.COLUMN_LATITUDE)
        val iLng = getColumnIndexOrThrow(ContactContract.COLUMN_LONGITUDE)

        return Contact(
            id = getLong(iId),
            nom = getString(iNom),
            prenom = getString(iPrenom),
            telephone = getString(iTel),
            email = if (isNull(iEmail)) "" else getString(iEmail),
            photoUri = if (isNull(iPhoto)) null else getString(iPhoto),
            latitude = if (isNull(iLat)) null else getDouble(iLat),
            longitude = if (isNull(iLng)) null else getDouble(iLng)
        )
    }

    private companion object {
        const val ORDER_BY = "${ContactContract.COLUMN_NOM} COLLATE NOCASE ASC, " +
                "${ContactContract.COLUMN_PRENOM} COLLATE NOCASE ASC"
    }
}
