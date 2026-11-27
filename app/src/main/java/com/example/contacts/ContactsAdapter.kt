package com.example.contacts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.example.contacts.data.Contact

/**
 * Adaptateur RecyclerView pour afficher la liste (éventuellement filtrée) des contacts.
 *
 * Points clés :
 * - Utilise une liste "affichée" (filteredList) distincte de la liste source.
 * - Le clic sur la ligne renvoie l'ID du contact (et non sa position) pour éviter les erreurs d'indice.
 * - Applique dynamiquement la taille de police (sp), la couleur (Int) et l'affichage du bouton
 *   d'appel direct issus de [PreferencesManager].
 * - Le clic sur le bouton Appeler lance Intent.ACTION_DIAL sans déclencher le clic sur la ligne.
 */
class ContactsAdapter(
    private var filteredList: MutableList<Contact> = mutableListOf(),
    private var taillePoliceSp: Float = PreferencesManager.DEFAULT_TAILLE_POLICE_SP,
    private var couleurPrefereeInt: Int = Color.parseColor(PreferencesManager.DEFAULT_COULEUR_HEX),
    private var appelDepuisListe: Boolean = PreferencesManager.DEFAULT_APPEL_DEPUIS_LISTE,
    private val onItemClick: (contactId: Long) -> Unit
) : RecyclerView.Adapter<ContactsAdapter.ContactViewHolder>() {

    // --- ViewHolder ---
    class ContactViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgPhoto:    ImageView   = view.findViewById(R.id.imgPhoto)
        val tvNomPrenom: TextView    = view.findViewById(R.id.tvNomPrenom)
        val tvTelephone: TextView    = view.findViewById(R.id.tvTelephone)
        val btnAppeler:  ImageButton = view.findViewById(R.id.btnAppelerListe)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_contact, parent, false)
        return ContactViewHolder(view)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contact = filteredList[position]

        holder.tvNomPrenom.text = "${contact.prenom} ${contact.nom}"
        holder.tvTelephone.text = contact.telephone

        // Taille de police (sp) et couleur (Int) provenant de PreferencesManager
        holder.tvNomPrenom.setTextSize(TypedValue.COMPLEX_UNIT_SP, taillePoliceSp)
        holder.tvNomPrenom.setTextColor(couleurPrefereeInt)
        holder.tvTelephone.setTextSize(TypedValue.COMPLEX_UNIT_SP, taillePoliceSp)
        holder.tvTelephone.setTextColor(couleurPrefereeInt)

        // Photo
        if (contact.photoUri != null) {
            try {
                holder.imgPhoto.setImageURI(Uri.parse(contact.photoUri))
            } catch (e: Exception) {
                holder.imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
            }
        } else {
            holder.imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
        }

        // Bouton Appeler : visible ou View.GONE selon appel_depuis_liste
        if (appelDepuisListe) {
            holder.btnAppeler.visibility = View.VISIBLE
            holder.btnAppeler.setOnClickListener {
                appelerContact(it.context, contact.telephone)
            }
        } else {
            holder.btnAppeler.visibility = View.GONE
            holder.btnAppeler.setOnClickListener(null)
        }

        // Clic sur la ligne → on remonte l'ID, pas la position
        holder.itemView.setOnClickListener { onItemClick(contact.id) }
    }

    override fun getItemCount(): Int = filteredList.size

    /** Remplace la liste affichée et rafraîchit le RecyclerView. */
    fun updateList(newList: List<Contact>) {
        filteredList = newList.toMutableList()
        notifyDataSetChanged()
    }

    /**
     * Met à jour dynamiquement la taille de police (sp), la couleur (Int) et l'affichage
     * du bouton Appeler, puis rafraîchit le RecyclerView.
     */
    fun updatePreferences(
        taillePoliceSp: Float,
        couleurPrefereeInt: Int,
        appelDepuisListe: Boolean
    ) {
        this.taillePoliceSp = taillePoliceSp
        this.couleurPrefereeInt = couleurPrefereeInt
        this.appelDepuisListe = appelDepuisListe
        notifyDataSetChanged()
    }

    /** Lit les préférences depuis [PreferencesManager] et rafraîchit l'affichage. */
    fun updatePreferences(preferencesManager: PreferencesManager) {
        updatePreferences(
            taillePoliceSp = preferencesManager.taillePoliceSp,
            couleurPrefereeInt = preferencesManager.couleurPrefereeInt,
            appelDepuisListe = preferencesManager.appelDepuisListe
        )
    }

    /** Lance Intent.ACTION_DIAL avec gestion des numéros vides et de l'absence d'application téléphone. */
    private fun appelerContact(context: Context, telephone: String) {
        val numero = telephone.trim()
        if (numero.isEmpty()) {
            Toast.makeText(context, R.string.msg_telephone_vide, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", numero, null))
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.msg_aucune_app_telephone, Toast.LENGTH_SHORT).show()
        }
    }
}
