package com.example.contacts.data

import android.provider.BaseColumns

/**
 * Contrat de la base SQLite : nom de la table, noms des colonnes et requêtes DDL.
 * Centraliser ces constantes évite les fautes de frappe dans les requêtes.
 */
object ContactContract {

    const val TABLE_NAME = "contacts"

    const val COLUMN_ID = BaseColumns._ID          // "_id"
    const val COLUMN_NOM = "nom"
    const val COLUMN_PRENOM = "prenom"
    const val COLUMN_TELEPHONE = "telephone"
    const val COLUMN_EMAIL = "email"
    const val COLUMN_PHOTO_URI = "photo_uri"
    const val COLUMN_LATITUDE = "latitude"
    const val COLUMN_LONGITUDE = "longitude"

    /** Toutes les colonnes, dans l'ordre (projection par défaut des requêtes). */
    val ALL_COLUMNS = arrayOf(
        COLUMN_ID,
        COLUMN_NOM,
        COLUMN_PRENOM,
        COLUMN_TELEPHONE,
        COLUMN_EMAIL,
        COLUMN_PHOTO_URI,
        COLUMN_LATITUDE,
        COLUMN_LONGITUDE
    )

    const val SQL_CREATE_TABLE = """
        CREATE TABLE $TABLE_NAME (
            $COLUMN_ID        INTEGER PRIMARY KEY AUTOINCREMENT,
            $COLUMN_NOM       TEXT NOT NULL,
            $COLUMN_PRENOM    TEXT NOT NULL,
            $COLUMN_TELEPHONE TEXT NOT NULL,
            $COLUMN_EMAIL     TEXT,
            $COLUMN_PHOTO_URI TEXT,
            $COLUMN_LATITUDE  REAL,
            $COLUMN_LONGITUDE REAL
        )
    """

    const val SQL_DROP_TABLE = "DROP TABLE IF EXISTS $TABLE_NAME"
}
