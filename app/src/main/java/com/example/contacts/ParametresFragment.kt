package com.example.contacts

import android.os.Bundle
import android.view.View
import androidx.preference.PreferenceFragmentCompat

/**
 * ParametresFragment — V4
 *
 * Écran des paramètres utilisateur chargé depuis R.xml.preferences.
 */
class ParametresFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().title = getString(R.string.titre_parametres)
    }
}
