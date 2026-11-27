package com.example.contacts.data

/**
 * Modèle d'une ligne de la table [ContactContract.TABLE_NAME].
 *
 * `id = 0` signifie « pas encore enregistré » : SQLite attribue l'identifiant
 * réel (AUTOINCREMENT) lors de l'insertion.
 * latitude / longitude sont nullables : un contact peut ne pas avoir de position GPS.
 */
data class Contact(
    val id: Long = 0,
    val nom: String,
    val prenom: String,
    val telephone: String,
    val email: String = "",
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    /** Vrai si le contact possède des coordonnées GPS complètes. */
    val hasLocation: Boolean
        get() = latitude != null && longitude != null
}
