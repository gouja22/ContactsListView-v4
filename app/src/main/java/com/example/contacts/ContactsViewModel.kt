package com.example.contacts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.contacts.data.Contact
import com.example.contacts.data.ContactDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel partagé entre tous les fragments via MainActivity — V4.
 *
 * La liste n'est plus conservée en mémoire : toutes les données viennent de la
 * base SQLite via [ContactDao].
 *
 * Règles :
 * - Chaque accès à la base est lancé dans [viewModelScope] (annulé automatiquement
 *   quand le ViewModel est détruit) et exécuté dans withContext(Dispatchers.IO)
 *   → le thread principal (UI) n'est jamais bloqué.
 * - Après chaque opération d'écriture (insert / update / delete), la liste exposée
 *   est rechargée depuis la base en respectant la recherche en cours.
 *
 * AndroidViewModel fournit l'Application (contexte sans risque de fuite mémoire)
 * nécessaire pour ouvrir la base.
 */
class ContactsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = ContactDao(application)

    private val _contacts = MutableLiveData<List<Contact>>()

    /** Liste exposée aux fragments (lecture seule) : tous les contacts ou le résultat de la recherche. */
    val contacts: LiveData<List<Contact>> = _contacts

    /** Texte de recherche courant ("" = tous les contacts). */
    private var rechercheCourante = ""

    /** Recherche en cours, annulée si l'utilisateur tape un nouveau caractère. */
    private var rechercheJob: Job? = null

    init {
        rafraichir()
    }

    // ---------------------------------------------------------------------
    // Lecture
    // ---------------------------------------------------------------------

    /** Recharge tous les contacts (getAll) et efface la recherche. */
    fun chargerTous() {
        rechercheCourante = ""
        rafraichir()
    }

    /** Filtre la liste exposée via la requête SQL paramétrée du DAO. */
    fun search(texte: String) {
        rechercheCourante = texte.trim()
        rafraichir()
    }

    /**
     * Charge un contact par son id en arrière-plan.
     * [onResult] est appelé sur le thread principal (null si le contact n'existe pas).
     */
    fun getById(id: Long, onResult: (Contact?) -> Unit) {
        viewModelScope.launch {
            val contact = withContext(Dispatchers.IO) { dao.getById(id) }
            onResult(contact)
        }
    }

    // ---------------------------------------------------------------------
    // Écriture (la liste est actualisée après chaque opération)
    // ---------------------------------------------------------------------

    /** Ajoute un contact. [onResult] reçoit le nouvel id (-1 en cas d'erreur). */
    fun insert(contact: Contact, onResult: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { dao.insert(contact) }
            chargerListe()
            onResult(id)
        }
    }

    /** Met à jour un contact existant. [onResult] reçoit le nombre de lignes modifiées. */
    fun update(contact: Contact, onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val lignes = withContext(Dispatchers.IO) { dao.update(contact) }
            chargerListe()
            onResult(lignes)
        }
    }

    /** Supprime le contact [id]. [onResult] reçoit le nombre de lignes supprimées. */
    fun delete(id: Long, onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val lignes = withContext(Dispatchers.IO) { dao.delete(id) }
            chargerListe()
            onResult(lignes)
        }
    }

    // ---------------------------------------------------------------------
    // Actualisation de la liste exposée
    // ---------------------------------------------------------------------

    /** Lance un rechargement ; un rechargement précédent encore en cours est annulé. */
    private fun rafraichir() {
        rechercheJob?.cancel()
        rechercheJob = viewModelScope.launch { chargerListe() }
    }

    /** Lit la base (getAll ou search selon la recherche courante) puis publie le résultat. */
    private suspend fun chargerListe() {
        val texte = rechercheCourante
        val liste = withContext(Dispatchers.IO) {
            if (texte.isEmpty()) dao.getAll() else dao.search(texte)
        }
        // De retour sur le thread principal : on peut modifier la LiveData avec .value
        _contacts.value = liste
    }
}
