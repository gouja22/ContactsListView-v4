package com.example.contacts

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.contacts.data.Contact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * DetailContactFragment — V4
 *
 * Création (`contactId == 0L`) ou consultation / modification (`contactId > 0L`)
 * d'un contact identifié par son ID reçu en Bundle.
 * - En mode modification : affiche le bouton « Supprimer » avec confirmation par AlertDialog.
 * - Applique la taille de police (sp) et la couleur (Int) depuis [PreferencesManager].
 * - Copie les images choisies (galerie ou caméra) dans `filesDir` pour garantir leur persistance.
 * - Conserve toutes les actions : Appeler, E-mail, Galerie, Caméra, Voir sur la carte, Enregistrer, Annuler.
 */
class DetailContactFragment : Fragment() {

    companion object {
        private const val ARG_CONTACT_ID = "contact_id"
        private const val KEY_PHOTO_URI  = "photo_uri"
        private const val KEY_CAMERA_URI = "camera_uri"
        private const val KEY_FORMULAIRE_INIT = "formulaire_init"

        fun newInstance(contactId: Long = 0L) = DetailContactFragment().apply {
            arguments = Bundle().apply { putLong(ARG_CONTACT_ID, contactId) }
        }
    }

    private val viewModel: ContactsViewModel by activityViewModels()

    private var contactId: Long = 0L
    private val estModeCreation: Boolean
        get() = contactId == 0L

    private var contact: Contact? = null
    private var photoUri: String? = null
    private var photoInitialisee = false
    /** Vrai une fois les champs pré-remplis : évite d'écraser les saisies en cours. */
    private var formulaireInitialise = false
    private var cameraImageUri: Uri? = null
    private var copiePhotoJob: Job? = null
    private lateinit var preferencesManager: PreferencesManager

    // --- Vues ---
    private lateinit var imgPhoto: ImageView
    private lateinit var etNom: EditText
    private lateinit var etPrenom: EditText
    private lateinit var etTelephone: EditText
    private lateinit var etEmail: EditText
    private lateinit var etLatitude: EditText
    private lateinit var etLongitude: EditText
    private lateinit var btnSupprimer: Button

    // =========================================================================
    // Lanceurs (doivent être enregistrés avant que le fragment ne soit STARTED)
    // =========================================================================

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                traiterImageSelectionnee(uri)
            } else {
                toast(R.string.msg_selection_photo_annulee)
            }
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = cameraImageUri
            cameraImageUri = null
            if (success && uri != null) {
                traiterImageSelectionnee(uri)
            } else {
                // Suppression de l'entrée MediaStore vide créée avant la prise de vue
                uri?.let { runCatching { requireContext().contentResolver.delete(it, null, null) } }
                toast(R.string.msg_photo_annulee)
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) lancerCamera() else toast(R.string.msg_permission_camera_refusee)
        }

    // =========================================================================
    // Cycle de vie
    // =========================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        contactId = arguments?.getLong(ARG_CONTACT_ID, 0L) ?: 0L
        if (savedInstanceState != null) {
            photoUri = savedInstanceState.getString(KEY_PHOTO_URI)
            cameraImageUri = savedInstanceState.getString(KEY_CAMERA_URI)?.let(Uri::parse)
            photoInitialisee = true
            formulaireInitialise = savedInstanceState.getBoolean(KEY_FORMULAIRE_INIT, false)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_detail_contact, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        preferencesManager = PreferencesManager(requireContext())

        imgPhoto     = view.findViewById(R.id.imgPhotoDetail)
        etNom        = view.findViewById(R.id.etNom)
        etPrenom     = view.findViewById(R.id.etPrenom)
        etTelephone  = view.findViewById(R.id.etTelephone)
        etEmail      = view.findViewById(R.id.etEmail)
        etLatitude   = view.findViewById(R.id.etLatitude)
        etLongitude  = view.findViewById(R.id.etLongitude)
        btnSupprimer = view.findViewById(R.id.btnSupprimer)

        appliquerPreferences()

        view.findViewById<Button>(R.id.btnAppeler).setOnClickListener { appeler() }
        view.findViewById<Button>(R.id.btnEmail).setOnClickListener { envoyerEmail() }
        view.findViewById<Button>(R.id.btnChoisirPhoto).setOnClickListener {
            try { galleryLauncher.launch("image/*") }
            catch (e: ActivityNotFoundException) { toast(R.string.msg_aucune_app_galerie) }
        }
        view.findViewById<Button>(R.id.btnPrendrePhoto).setOnClickListener { verifierPermissionCamera() }
        view.findViewById<Button>(R.id.btnVoirCarte).setOnClickListener { voirSurLaCarte() }
        view.findViewById<Button>(R.id.btnEnregistrer).setOnClickListener { enregistrer() }
        view.findViewById<Button>(R.id.btnAnnuler).setOnClickListener {
            // Retour sans enregistrer : la base n'est pas modifiée
            parentFragmentManager.popBackStack()
        }
        btnSupprimer.setOnClickListener { confirmerSuppression() }

        if (estModeCreation) {
            requireActivity().title = getString(R.string.titre_nouveau_contact)
            btnSupprimer.visibility = View.GONE
            photoInitialisee = true
            afficherPhoto()
        } else {
            requireActivity().title = getString(R.string.titre_detail)
            btnSupprimer.visibility = if (contactId > 0L) View.VISIBLE else View.GONE
            // Chargement du contact depuis la base (hors thread UI, via le ViewModel)
            viewModel.getById(contactId) { c -> afficherContact(c) }
        }
    }

    override fun onResume() {
        super.onResume()
        appliquerPreferences()
    }

    /** Appelé sur le thread principal quand le contact a été lu en base. */
    private fun afficherContact(c: Contact?) {
        // La vue a pu être détruite pendant la lecture (retour arrière, rotation…)
        if (view == null || !isAdded) return

        if (c == null) {
            toast(R.string.erreur_contact_introuvable)
            if (!isStateSaved) parentFragmentManager.popBackStack()
            return
        }
        contact = c

        // Pré-remplissage uniquement la première fois : après une rotation ou un
        // retour de la carte, Android a déjà restauré les saisies en cours.
        if (!formulaireInitialise) {
            etNom.setText(c.nom)
            etPrenom.setText(c.prenom)
            etTelephone.setText(c.telephone)
            etEmail.setText(c.email)
            etLatitude.setText(c.latitude?.toString() ?: "")
            etLongitude.setText(c.longitude?.toString() ?: "")
            formulaireInitialise = true
        }

        if (!photoInitialisee) {
            photoUri = c.photoUri
            photoInitialisee = true
        }
        afficherPhoto()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PHOTO_URI, photoUri)
        outState.putString(KEY_CAMERA_URI, cameraImageUri?.toString())
        outState.putBoolean(KEY_FORMULAIRE_INIT, formulaireInitialise)
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private fun afficherPhoto() {
        val uriStr = photoUri
        if (uriStr.isNullOrBlank()) {
            imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
            return
        }
        try {
            val uri = if (uriStr.startsWith("/")) Uri.fromFile(File(uriStr)) else Uri.parse(uriStr)
            if (uri.scheme == "file" && (uri.path == null || !File(uri.path!!).exists())) {
                imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
                return
            }
            imgPhoto.setImageURI(null)   // force le rechargement si l'URI est identique
            imgPhoto.setImageURI(uri)
            if (imgPhoto.drawable == null) imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
        } catch (e: Exception) {
            imgPhoto.setImageResource(R.drawable.ic_person_placeholder)
        }
    }

    /** Applique la taille de police (sp) et la couleur (Int) des préférences aux champs. */
    private fun appliquerPreferences() {
        val tailleSp = preferencesManager.taillePoliceSp
        val couleur = preferencesManager.couleurPrefereeInt
        listOf(etNom, etPrenom, etTelephone, etEmail, etLatitude, etLongitude).forEach { champ ->
            champ.setTextSize(TypedValue.COMPLEX_UNIT_SP, tailleSp)
            champ.setTextColor(couleur)
        }
    }

    /**
     * Copie l'image choisie (galerie ou caméra) dans le stockage interne, hors thread UI,
     * puis mémorise le chemin local dans [photoUri].
     */
    private fun traiterImageSelectionnee(sourceUri: Uri) {
        val appContext = requireContext().applicationContext
        copiePhotoJob?.cancel()
        copiePhotoJob = lifecycleScope.launch {
            val uriLocale = withContext(Dispatchers.IO) { copierImageEnInterne(appContext, sourceUri) }
            if (uriLocale != null) {
                photoUri = uriLocale
                photoInitialisee = true
                if (view != null && isAdded) afficherPhoto()
            } else if (isAdded) {
                toast(R.string.msg_erreur_image)
            }
        }
    }

    /**
     * Copie [sourceUri] dans `filesDir/photos/` et renvoie l'URI `file://` du fichier local,
     * ou null en cas d'échec. Le fichier appartient à l'application : il persiste après
     * redémarrage, même si l'image d'origine est supprimée ou la permission révoquée.
     */
    private fun copierImageEnInterne(context: Context, sourceUri: Uri): String? {
        var fichierDest: File? = null
        return try {
            val resolver = context.contentResolver
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(resolver.getType(sourceUri))
                ?.takeIf { it.isNotBlank() } ?: "jpg"
            val dossierPhotos = File(context.filesDir, "photos").apply { mkdirs() }
            val dest = File(dossierPhotos, "contact_${System.currentTimeMillis()}.$extension")
            fichierDest = dest
            val input = resolver.openInputStream(sourceUri) ?: return null
            input.use { inp -> dest.outputStream().use { out -> inp.copyTo(out) } }
            if (dest.length() > 0L) {
                Uri.fromFile(dest).toString()
            } else {
                dest.delete()
                null
            }
        } catch (e: Exception) {
            fichierDest?.delete()
            null
        }
    }

    /** Intent implicite ACTION_DIAL */
    private fun appeler() {
        val tel = etTelephone.text.toString().trim()
        if (tel.isEmpty()) { etTelephone.error = getString(R.string.msg_telephone_vide); return }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.msg_aucune_app_telephone)
        }
    }

    /** Intent implicite ACTION_SENDTO (mailto:) */
    private fun envoyerEmail() {
        val mail = etEmail.text.toString().trim()
        if (mail.isEmpty()) { etEmail.error = getString(R.string.msg_email_vide); return }
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail")))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.msg_aucune_app_email)
        }
    }

    private fun verifierPermissionCamera() {
        val pm = requireContext().packageManager
        if (!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            toast(R.string.msg_camera_indisponible); return
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            lancerCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun lancerCamera() {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "contact_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        val uri = try {
            requireContext().contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (e: Exception) { null }

        if (uri == null) { toast(R.string.msg_camera_indisponible); return }
        cameraImageUri = uri
        try {
            cameraLauncher.launch(uri)
        } catch (e: ActivityNotFoundException) {
            runCatching { requireContext().contentResolver.delete(uri, null, null) }
            cameraImageUri = null
            toast(R.string.msg_camera_indisponible)
        }
    }

    /**
     * Lit et valide les coordonnées saisies.
     * @return Pair(lat, lng) — les deux null si les champs sont vides,
     *         ou null si la saisie est invalide (l'erreur est affichée).
     */
    private fun lireCoordonnees(): Pair<Double?, Double?>? {
        val latTxt = etLatitude.text.toString().trim().replace(',', '.')
        val lngTxt = etLongitude.text.toString().trim().replace(',', '.')

        if (latTxt.isEmpty() && lngTxt.isEmpty()) return Pair(null, null)

        if (latTxt.isEmpty()) { etLatitude.error = getString(R.string.msg_coord_incomplete); return null }
        if (lngTxt.isEmpty()) { etLongitude.error = getString(R.string.msg_coord_incomplete); return null }

        val lat = latTxt.toDoubleOrNull()
        val lng = lngTxt.toDoubleOrNull()
        if (lat == null) { etLatitude.error = getString(R.string.msg_coord_non_numerique); return null }
        if (lng == null) { etLongitude.error = getString(R.string.msg_coord_non_numerique); return null }
        if (lat !in -90.0..90.0)   { etLatitude.error  = getString(R.string.msg_latitude_hors_limites);  return null }
        if (lng !in -180.0..180.0) { etLongitude.error = getString(R.string.msg_longitude_hors_limites); return null }

        return Pair(lat, lng)
    }

    /** Ouvre CarteContactFragment avec les coordonnées actuellement saisies. */
    private fun voirSurLaCarte() {
        val coords = lireCoordonnees() ?: return
        val (lat, lng) = coords
        if (lat == null || lng == null) {
            toast(R.string.msg_coord_absentes)
            return
        }
        val nom = "${etPrenom.text.toString().trim()} ${etNom.text.toString().trim()}".trim()
        (requireActivity() as MainActivity).navigateTo(CarteContactFragment.newInstance(nom, lat, lng))
    }

    /** Valide puis enregistre en base (INSERT ou UPDATE via le ViewModel) et revient à la liste. */
    private fun enregistrer() {
        if (!estModeCreation && contact == null) return   // contact pas encore chargé
        val nom    = etNom.text.toString().trim()
        val prenom = etPrenom.text.toString().trim()
        val tel    = etTelephone.text.toString().trim()
        val mail   = etEmail.text.toString().trim()

        if (nom.isEmpty())    { etNom.error       = getString(R.string.msg_champ_obligatoire); return }
        if (prenom.isEmpty()) { etPrenom.error    = getString(R.string.msg_champ_obligatoire); return }
        if (tel.isEmpty())    { etTelephone.error = getString(R.string.msg_champ_obligatoire); return }
        if (mail.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
            etEmail.error = getString(R.string.msg_email_invalide); return
        }
        val (lat, lng) = lireCoordonnees() ?: return

        // Si une copie de photo est en cours, on attend sa fin pour enregistrer le bon chemin
        if (copiePhotoJob?.isActive == true) {
            lifecycleScope.launch {
                copiePhotoJob?.join()
                if (isAdded) finaliserEnregistrement(nom, prenom, tel, mail, lat, lng)
            }
        } else {
            finaliserEnregistrement(nom, prenom, tel, mail, lat, lng)
        }
    }

    /** INSERT (création) ou UPDATE (modification) exécuté en arrière-plan par le ViewModel. */
    private fun finaliserEnregistrement(
        nom: String, prenom: String, tel: String, mail: String, lat: Double?, lng: Double?
    ) {
        if (estModeCreation) {
            viewModel.insert(
                Contact(nom = nom, prenom = prenom, telephone = tel, email = mail,
                        photoUri = photoUri, latitude = lat, longitude = lng)
            )
            Toast.makeText(requireContext(), getString(R.string.msg_contact_cree, prenom), Toast.LENGTH_SHORT).show()
        } else {
            val c = contact ?: return
            viewModel.update(
                c.copy(nom = nom, prenom = prenom, telephone = tel, email = mail,
                       photoUri = photoUri, latitude = lat, longitude = lng)
            )
            Toast.makeText(requireContext(), getString(R.string.msg_contact_mis_a_jour, prenom), Toast.LENGTH_SHORT).show()
        }
        if (!isStateSaved) parentFragmentManager.popBackStack()
    }

    /** Demande confirmation (AlertDialog) avant de supprimer le contact, puis revient à la liste. */
    private fun confirmerSuppression() {
        if (contactId <= 0L) return
        val nomComplet = contact?.let { "${it.prenom} ${it.nom}".trim() }
            ?.takeIf { it.isNotEmpty() }
            ?: "${etPrenom.text.toString().trim()} ${etNom.text.toString().trim()}".trim()
                .ifEmpty { getString(R.string.titre_detail) }

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.titre_confirm_suppression)
            .setMessage(getString(R.string.msg_confirm_suppression, nomComplet))
            .setPositiveButton(R.string.btn_supprimer) { _, _ ->
                viewModel.delete(contactId)
                toast(R.string.msg_contact_supprime)
                parentFragmentManager.popBackStack()
            }
            .setNegativeButton(R.string.btn_annuler, null)
            .show()
    }

    private fun toast(resId: Int) =
        Toast.makeText(requireContext(), resId, Toast.LENGTH_SHORT).show()
}
