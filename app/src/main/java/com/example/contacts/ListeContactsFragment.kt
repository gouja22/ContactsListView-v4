package com.example.contacts

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.contacts.data.Contact
import com.google.android.material.floatingactionbutton.FloatingActionButton

/**
 * ListeContactsFragment — V4
 *
 * Affiche la liste complète des contacts dans une RecyclerView avec un champ
 * de recherche qui filtre en temps réel sur nom, prénom et téléphone, ainsi
 * qu'un FloatingActionButton (+) pour créer un nouveau contact.
 *
 * Communication avec DetailContactFragment :
 *   - L'ID du contact sélectionné (ou 0L pour une création) est transmis par Bundle.
 *   - Le ViewModel partagé sert à observer les mises à jour après ajout / modification / suppression.
 *   - Les préférences utilisateur sont rechargées depuis [PreferencesManager] dans [onResume]
 *     pour appliquer immédiatement les réglages au retour des Paramètres.
 */
class ListeContactsFragment : Fragment() {

    private val viewModel: ContactsViewModel by activityViewModels()

    private lateinit var recyclerView: RecyclerView
    private lateinit var etRecherche: EditText
    private lateinit var tvAucunResultat: TextView
    private lateinit var fabAjouterContact: FloatingActionButton
    private lateinit var adapter: ContactsAdapter
    private lateinit var preferencesManager: PreferencesManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_liste_contacts, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView      = view.findViewById(R.id.recyclerViewContacts)
        etRecherche       = view.findViewById(R.id.etRecherche)
        tvAucunResultat   = view.findViewById(R.id.tvAucunResultat)
        fabAjouterContact = view.findViewById(R.id.fabAjouterContact)
        preferencesManager = PreferencesManager(requireContext())

        requireActivity().title = getString(R.string.app_name)

        // Initialisation de l'adaptateur : le clic renvoie l'ID (pas la position)
        adapter = ContactsAdapter(
            taillePoliceSp = preferencesManager.taillePoliceSp,
            couleurPrefereeInt = preferencesManager.couleurPrefereeInt,
            appelDepuisListe = preferencesManager.appelDepuisListe
        ) { contactId ->
            // Ouvrir le fragment Détail en passant l'ID du contact par Bundle
            (requireActivity() as MainActivity)
                .navigateTo(DetailContactFragment.newInstance(contactId))
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        // Bouton flottant (+) : ouvrir DetailContactFragment en mode création (id = 0L)
        fabAjouterContact.setOnClickListener {
            (requireActivity() as MainActivity)
                .navigateTo(DetailContactFragment.newInstance(0L))
        }

        // Observer la liste exposée par le ViewModel (déjà filtrée par la base,
        // et actualisée automatiquement après chaque insert / update / delete)
        viewModel.contacts.observe(viewLifecycleOwner) { list ->
            afficherListe(list)
        }

        // Recherche en temps réel : la requête SQL est exécutée par le ViewModel (hors thread UI)
        etRecherche.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.search(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        // Recharger les préférences afin d'appliquer immédiatement les réglages au retour des Paramètres
        adapter.updatePreferences(preferencesManager)
    }

    /** Affiche la liste reçue et le message « aucun résultat » si elle est vide. */
    private fun afficherListe(filtered: List<Contact>) {
        adapter.updateList(filtered)

        // Message si aucun résultat
        tvAucunResultat.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        recyclerView.visibility    = if (filtered.isEmpty()) View.GONE   else View.VISIBLE
    }
}
