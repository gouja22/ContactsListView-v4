package com.example.contacts

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import androidx.preference.PreferenceManager

/**
 * PreferencesManager — V4
 *
 * Centralise la lecture des préférences utilisateur stockées dans les
 * SharedPreferences par défaut et retourne des valeurs déjà converties
 * dans le type attendu par l'interface.
 */
class PreferencesManager(context: Context) {

    companion object {
        const val KEY_TAILLE_POLICE = "taille_police"
        const val KEY_COULEUR_PREFEREE = "couleur_preferee"
        const val KEY_APPEL_DEPUIS_LISTE = "appel_depuis_liste"

        const val DEFAULT_TAILLE_POLICE_STR = "16"
        const val DEFAULT_TAILLE_POLICE_SP = 16f
        const val DEFAULT_COULEUR_HEX = "#1A1A1A"
        const val DEFAULT_APPEL_DEPUIS_LISTE = false
    }

    private val prefs: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    /** Taille de police choisie par l'utilisateur, en sp (14f, 16f ou 20f). */
    val taillePoliceSp: Float
        get() = prefs.getString(KEY_TAILLE_POLICE, DEFAULT_TAILLE_POLICE_STR)
            ?.toFloatOrNull()
            ?: DEFAULT_TAILLE_POLICE_SP

    /** Couleur préférée choisie par l'utilisateur, convertie en entier ARGB. */
    val couleurPrefereeInt: Int
        get() {
            val hex = prefs.getString(KEY_COULEUR_PREFEREE, DEFAULT_COULEUR_HEX)
                ?: DEFAULT_COULEUR_HEX
            return try {
                Color.parseColor(hex)
            } catch (_: IllegalArgumentException) {
                Color.parseColor(DEFAULT_COULEUR_HEX)
            }
        }

    /** Vrai si le bouton d'appel direct doit être affiché dans la liste des contacts. */
    val appelDepuisListe: Boolean
        get() = prefs.getBoolean(KEY_APPEL_DEPUIS_LISTE, DEFAULT_APPEL_DEPUIS_LISTE)
}
