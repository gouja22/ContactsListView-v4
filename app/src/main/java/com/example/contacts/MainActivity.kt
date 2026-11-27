package com.example.contacts

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment

/**
 * MainActivity — V4
 *
 * Hôte unique de tous les fragments de l'application.
 * Elle héberge le FragmentContainerView, lance ListeContactsFragment au démarrage
 * et expose le menu « Paramètres » dans la barre d'application pour ouvrir
 * ParametresFragment.
 *
 * Le ViewModel partagé (ContactsViewModel) est instancié ici par viewModels()
 * et partagé avec les fragments via activityViewModels().
 */
class MainActivity : AppCompatActivity() {

    // ViewModel partagé — accessible par tous les fragments via activityViewModels()
    val viewModel: ContactsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Charger ListeContactsFragment uniquement lors du premier démarrage
        // (savedInstanceState != null = rotation ou recréation → ne pas empiler un fragment)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, ListeContactsFragment())
                .commit()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            mettreAJourBarreAction()
        }
        mettreAJourBarreAction()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        menu.findItem(R.id.action_parametres)?.isVisible = current !is ParametresFragment
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_parametres -> {
                ouvrirParametres()
                true
            }
            android.R.id.home -> {
                supportFragmentManager.popBackStack()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /** Ouvre ParametresFragment via replace() et addToBackStack(null) (sans doublon). */
    private fun ouvrirParametres() {
        val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (current is ParametresFragment) return

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, ParametresFragment())
            .addToBackStack(null)
            .commit()
    }

    /** Synchronise la flèche retour et la visibilité du menu avec le back stack. */
    private fun mettreAJourBarreAction() {
        supportActionBar?.setDisplayHomeAsUpEnabled(supportFragmentManager.backStackEntryCount > 0)
        invalidateOptionsMenu()
    }

    /** Utilitaire : remplace le fragment courant et ajoute au back stack. */
    fun navigateTo(fragment: Fragment, addToBackStack: Boolean = true) {
        val tx = supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
        if (addToBackStack) tx.addToBackStack(null)
        tx.commit()
    }
}
