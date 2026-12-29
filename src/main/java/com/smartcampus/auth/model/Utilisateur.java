package com.smartcampus.auth.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "utilisateurs")
public class Utilisateur {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "courriel", nullable = false, length = 254)
	private String courriel;

	@Column(name = "mot_de_passe_hash", nullable = false, length = 100)
	private String motDePasseHash;

	@Column(name = "prenom", nullable = false, length = 80)
	private String prenom;

	@Column(name = "nom", nullable = false, length = 80)
	private String nom;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role;

	@Column(length = 20)
	private String numero;

	@Column(name = "code_massar", length = 32)
	private String codeMassar;

	@Column(length = 80)
	private String filiere;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "niveau_id")
	private Niveau niveau;

	@Column(name = "code_enseignant", length = 32)
	private String codeEnseignant;

	@Column(length = 80)
	private String grade;

	@Column(length = 80)
	private String specialite;

	@Column(name = "actif", nullable = false)
	private boolean actif = true;

	@Column(name = "tentatives_echouees", nullable = false)
	private int tentativesEchouees;

	@Column(name = "verrouille_jusqu_a")
	private Instant verrouilleJusquA;

	@Column(name = "changer_mot_de_passe", nullable = false)
	private boolean changerMotDePasse;

	@Column(name = "version_session", nullable = false)
	private long versionSession;

	@Column(name = "cree_le", nullable = false, updatable = false)
	private Instant creeLe;

	@Column(name = "modifie_le", nullable = false)
	private Instant modifieLe;

	protected Utilisateur() {
		// JPA
	}

	public Utilisateur(Profil profil, String motDePasseHash, boolean changerMotDePasse, Instant maintenant) {
		appliquerProfil(profil, maintenant);
		this.motDePasseHash = motDePasseHash;
		this.changerMotDePasse = changerMotDePasse;
		this.creeLe = maintenant;
	}

	public record Profil(String courriel, String prenom, String nom, Role role, String numero, String codeMassar,
			String filiere, Niveau niveau, String codeEnseignant, String grade, String specialite) {
	}

	public void appliquerProfil(Profil profil, Instant maintenant) {
		String normalise = normaliserCourriel(profil.courriel());
		if (!Role.courrielInstitutionnel(normalise)) {
			throw new IllegalArgumentException("Un courriel @" + Role.DOMAINE + " est obligatoire.");
		}
		if (this.role != null && (this.role != profil.role() || !normalise.equals(this.courriel))) {
			versionSession++;
		}
		this.courriel = normalise;
		this.prenom = profil.prenom();
		this.nom = profil.nom();
		this.role = profil.role();
		this.numero = role == Role.ADMINISTRATEUR ? null : profil.numero();
		this.codeMassar = role == Role.ETUDIANT ? profil.codeMassar() : null;
		this.filiere = role == Role.ETUDIANT ? profil.filiere() : null;
		this.niveau = role == Role.ETUDIANT ? profil.niveau() : null;
		this.codeEnseignant = role == Role.ENSEIGNANT ? profil.codeEnseignant() : null;
		this.grade = role == Role.ENSEIGNANT ? profil.grade() : null;
		this.specialite = role == Role.ENSEIGNANT ? profil.specialite() : null;
		this.modifieLe = maintenant;
	}

	/** Forme canonique d'un courriel : sans espaces autour, en minuscules. */
	public static String normaliserCourriel(String courriel) {
		return courriel == null ? "" : courriel.strip().toLowerCase(Locale.ROOT);
	}

	public Role role() {
		return role;
	}

	public boolean estVerrouille(Instant maintenant) {
		return verrouilleJusquA != null && verrouilleJusquA.isAfter(maintenant);
	}

	/**
	 * Enregistre un mot de passe refusé. Pendant un verrouillage, le compteur ne bouge pas ;
	 * un verrouillage échu remet le compteur à zéro avant de compter le nouvel échec.
	 *
	 * @return le nombre d'échecs consécutifs après cet enregistrement
	 */
	public int enregistrerEchec(Instant maintenant, int maxEchecs, Duration dureeVerrouillage) {
		if (estVerrouille(maintenant)) {
			return tentativesEchouees;
		}
		if (verrouilleJusquA != null) {
			verrouilleJusquA = null;
			tentativesEchouees = 0;
		}
		tentativesEchouees++;
		if (tentativesEchouees >= maxEchecs) {
			verrouilleJusquA = maintenant.plus(dureeVerrouillage);
		}
		modifieLe = maintenant;
		return tentativesEchouees;
	}

	/** Connexion réussie : compteur et verrou remis à zéro. */
	public void enregistrerSucces(Instant maintenant) {
		if (tentativesEchouees != 0 || verrouilleJusquA != null) {
			tentativesEchouees = 0;
			verrouilleJusquA = null;
			modifieLe = maintenant;
		}
	}

	public void desactiver(Instant maintenant) {
		changerEtat(false, maintenant);
	}

	public void activer(Instant maintenant) {
		changerEtat(true, maintenant);
	}

	private void changerEtat(boolean actif, Instant maintenant) {
		if (this.actif != actif) {
			this.actif = actif;
			versionSession++;
			modifieLe = maintenant;
		}
	}

	public void changerMotDePasse(String nouveauHash, boolean aChangerALaProchaineConnexion, Instant maintenant) {
		motDePasseHash = nouveauHash;
		changerMotDePasse = aChangerALaProchaineConnexion;
		versionSession++;
		enregistrerSucces(maintenant);
		modifieLe = maintenant;
	}

	public Long getId() {
		return id;
	}

	public String getCourriel() {
		return courriel;
	}

	public String getMotDePasseHash() {
		return motDePasseHash;
	}

	public String getPrenom() {
		return prenom;
	}

	public String getNom() {
		return nom;
	}

	public String getNumero() {
		return numero;
	}

	public String getCodeMassar() {
		return codeMassar;
	}

	public String getFiliere() {
		return filiere;
	}

	public Niveau getNiveau() {
		return niveau;
	}

	public String getCodeEnseignant() {
		return codeEnseignant;
	}

	public String getGrade() {
		return grade;
	}

	public String getSpecialite() {
		return specialite;
	}

	public long getVersionSession() {
		return versionSession;
	}

	public boolean isActif() {
		return actif;
	}

	public int getTentativesEchouees() {
		return tentativesEchouees;
	}

	public Instant getVerrouilleJusquA() {
		return verrouilleJusquA;
	}

	public boolean isChangerMotDePasse() {
		return changerMotDePasse;
	}

	public Instant getCreeLe() {
		return creeLe;
	}

	public Instant getModifieLe() {
		return modifieLe;
	}

}
