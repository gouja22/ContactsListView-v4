package com.example.contacts.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Gestionnaire de la base SQLite (sans Room).
 *
 * Singleton : une seule instance (et donc une seule connexion) pour toute
 * l'application, ce qui évite les conflits d'accès concurrents.
 * On utilise applicationContext pour ne jamais retenir une Activity (fuite mémoire).
 */
class ContactDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(ContactContract.SQL_CREATE_TABLE)
        insertDemoContacts(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Stratégie simple pour un TP : on recrée la table.
        db.execSQL(ContactContract.SQL_DROP_TABLE)
        onCreate(db)
    }

    /** Insère 5 contacts de démonstration, dont 2 sans coordonnées GPS. */
    private fun insertDemoContacts(db: SQLiteDatabase) {
        val demo = listOf(
            Contact(nom = "Ben Ali",  prenom = "Ahmed",   telephone = "+216 20 000 001",
                email = "ahmed.benali@email.tn",   latitude = 36.8065, longitude = 10.1815),
            Contact(nom = "Trabelsi", prenom = "Sarra",   telephone = "+216 20 000 002",
                email = "sarra.trabelsi@email.tn", latitude = 33.8869, longitude = 9.5375),
            Contact(nom = "Gharbi",   prenom = "Mohamed", telephone = "+216 20 000 003",
                email = "med.gharbi@email.tn",     latitude = 36.7538, longitude = 10.2275),
            // Contacts sans GPS (latitude / longitude = NULL)
            Contact(nom = "Jaziri",   prenom = "Ines",    telephone = "+216 20 000 004",
                email = "ines.jaziri@email.tn"),
            Contact(nom = "Hammami",  prenom = "Nour",    telephone = "+216 20 000 005",
                email = "nour.hammami@email.tn")
        )

        db.beginTransaction()
        try {
            demo.forEach { db.insert(ContactContract.TABLE_NAME, null, it.toContentValues()) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        const val DATABASE_NAME = "contacts.db"
        const val DATABASE_VERSION = 1

        @Volatile
        private var INSTANCE: ContactDbHelper? = null

        fun getInstance(context: Context): ContactDbHelper =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: ContactDbHelper(context.applicationContext).also { INSTANCE = it }
            }
    }
}

/**
 * Conversion Contact → ContentValues (sans _id : géré par AUTOINCREMENT).
 * Les valeurs nulles sont écrites explicitement en NULL.
 */
internal fun Contact.toContentValues(): ContentValues = ContentValues().apply {
    put(ContactContract.COLUMN_NOM, nom)
    put(ContactContract.COLUMN_PRENOM, prenom)
    put(ContactContract.COLUMN_TELEPHONE, telephone)
    put(ContactContract.COLUMN_EMAIL, email)
    if (photoUri != null) put(ContactContract.COLUMN_PHOTO_URI, photoUri)
    else putNull(ContactContract.COLUMN_PHOTO_URI)
    if (latitude != null) put(ContactContract.COLUMN_LATITUDE, latitude)
    else putNull(ContactContract.COLUMN_LATITUDE)
    if (longitude != null) put(ContactContract.COLUMN_LONGITUDE, longitude)
    else putNull(ContactContract.COLUMN_LONGITUDE)
}
