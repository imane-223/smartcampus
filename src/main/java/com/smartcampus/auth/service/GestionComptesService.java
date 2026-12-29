package com.smartcampus.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.dto.GestionComptes.CompteImporte;
import com.smartcampus.auth.dto.GestionComptes.CompteResponse;
import com.smartcampus.auth.dto.GestionComptes.NiveauResponse;
import com.smartcampus.auth.dto.GestionComptes.ProfilRequest;
import com.smartcampus.auth.model.Niveau;
import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.repository.NiveauRepository;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Validator;

@Service
public class GestionComptesService {

	private final UtilisateurRepository utilisateurs;
	private final NiveauRepository niveaux;
	private final PasswordEncoder encodeur;
	private final Validator validateur;
	private final Clock clock;

	public GestionComptesService(UtilisateurRepository utilisateurs, NiveauRepository niveaux, PasswordEncoder encodeur,
			Validator validateur, Clock clock) {
		this.utilisateurs = utilisateurs;
		this.niveaux = niveaux;
		this.encodeur = encodeur;
		this.validateur = validateur;
		this.clock = clock;
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional(readOnly = true)
	public PageResponse<CompteResponse> lister(String q, Role role, int page, int size) {
		String recherche = Utilisateur.normaliserCourriel(q);
		Specification<Utilisateur> filtre = (compte, requete, cb) -> {
			List<Predicate> conditions = new ArrayList<>();
			if (role != null) {
				conditions.add(cb.equal(compte.get("role"), role));
			}
			if (!recherche.isBlank()) {
				String motif = "%" + recherche + "%";
				conditions.add(cb.or(cb.like(compte.get("courriel"), motif),
						cb.like(cb.lower(compte.get("nom")), motif), cb.like(cb.lower(compte.get("prenom")), motif)));
			}
			return cb.and(conditions.toArray(Predicate[]::new));
		};
		return PageResponse.depuis(utilisateurs.findAll(filtre,
				PageRequest.of(Math.max(page, 0), PageResponse.borner(size), Sort.by("nom", "prenom", "id"))),
				CompteResponse::depuis);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional(readOnly = true)
	public List<NiveauResponse> niveaux() {
		return niveaux.findAllByOrderByIdAsc().stream().map(NiveauResponse::depuis).toList();
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public CompteResponse creer(ProfilRequest saisie, String motDePasse) {
		return CompteResponse.depuis(creerCompte(saisie, motDePasse));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public CompteResponse modifier(Long id, ProfilRequest saisie, UtilisateurConnecte admin) {
		verifierAdministrateur(admin);
		Utilisateur compte = verrouiller(id);
		if (id.equals(admin.id()) && (!saisie.actif() || saisie.role() != Role.ADMINISTRATEUR)) {
			throw ApiException.regleMetier("COMPTE_COURANT", "Vous devez conserver votre compte administrateur actif.");
		}
		Instant maintenant = clock.instant();
		compte.appliquerProfil(profil(saisie, id), maintenant);
		if (saisie.actif()) {
			compte.activer(maintenant);
		}
		else {
			compte.desactiver(maintenant);
		}
		return CompteResponse.depuis(compte);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public void reinitialiser(Long id, String motDePasse, UtilisateurConnecte admin) {
		verifierAdministrateur(admin);
		if (id.equals(admin.id())) {
			throw ApiException.regleMetier("COMPTE_COURANT", "Changez votre mot de passe dans votre compte.");
		}
		verrouiller(id).changerMotDePasse(encoder(motDePasse), true, clock.instant());
	}

	@Transactional
	public UtilisateurConnecte changerMotDePasse(UtilisateurConnecte session, String actuel, String nouveau) {
		Utilisateur compte = verrouiller(session.id());
		if (!compte.isActif() || compte.getVersionSession() != session.versionSession()) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Authentification requise.");
		}
		if (actuel.getBytes(StandardCharsets.UTF_8).length > 72
				|| !encodeur.matches(actuel, compte.getMotDePasseHash())) {
			throw ApiException.regleMetier("MOT_DE_PASSE_INCORRECT", "Le mot de passe actuel est incorrect.");
		}
		if (actuel.equals(nouveau)) {
			throw ApiException.regleMetier("MOT_DE_PASSE_IDENTIQUE", "Choisissez un mot de passe différent.");
		}
		compte.changerMotDePasse(encoder(nouveau), false, clock.instant());
		return UtilisateurConnecte.depuis(compte);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public List<CompteImporte> importer(String csv) {
		List<Map<String, String>> lignes = ImportComptesCsv.lire(csv);
		List<CompteImporte> resultat = new ArrayList<>();
		for (int index = 0; index < lignes.size(); index++) {
			ProfilRequest saisie;
			try {
				saisie = depuisCsv(lignes.get(index));
				String temporaire = UUID.randomUUID().toString();
				Utilisateur compte = creerCompte(saisie, temporaire);
				resultat.add(new CompteImporte(compte.getCourriel(), temporaire));
			}
			catch (ApiException ex) {
				throw ImportComptesCsv.invalide("Ligne " + (index + 2) + " : " + ex.getMessage());
			}
			catch (IllegalArgumentException ex) {
				throw ImportComptesCsv.invalide("Ligne " + (index + 2) + " : le rôle est inconnu.");
			}
			catch (DataIntegrityViolationException ex) {
				throw ImportComptesCsv.invalide("Ligne " + (index + 2) + " : un identifiant existe déjà.");
			}
		}
		return resultat;
	}

	private ProfilRequest depuisCsv(Map<String, String> ligne) {
		String niveau = ligne.get("niveau");
		Long niveauId = niveau.isBlank() ? null : niveaux.findByNom(niveau).map(Niveau::getId)
			.orElseThrow(() -> ImportComptesCsv.invalide("Le niveau est inconnu."));
		return new ProfilRequest(ligne.get("courriel"), ligne.get("prenom"), ligne.get("nom"),
				Role.valueOf(ligne.get("role").toUpperCase(Locale.ROOT)), true, ligne.get("numero"),
				ligne.get("codeMassar"), ligne.get("filiere"), niveauId, ligne.get("codeEnseignant"),
				ligne.get("grade"), ligne.get("specialite"));
	}

	private Utilisateur creerCompte(ProfilRequest saisie, String temporaire) {
		Instant maintenant = clock.instant();
		Utilisateur compte = new Utilisateur(profil(saisie, null), encoder(temporaire), true, maintenant);
		if (!saisie.actif()) {
			compte.desactiver(maintenant);
		}
		return utilisateurs.saveAndFlush(compte);
	}

	private Utilisateur.Profil profil(ProfilRequest saisie, Long id) {
		var erreurs = validateur.validate(saisie);
		if (!erreurs.isEmpty()) {
			var erreur = erreurs.iterator().next();
			throw ApiException.requeteInvalide("Champ " + erreur.getPropertyPath() + " : " + erreur.getMessage());
		}
		String courriel = Utilisateur.normaliserCourriel(saisie.courriel());
		if (!Role.courrielInstitutionnel(courriel)) {
			throw ApiException.regleMetier("DOMAINE_COURRIEL", "Saisissez un courriel @usms.ma.");
		}
		if (utilisateurs.findByCourriel(courriel).filter(compte -> !compte.getId().equals(id)).isPresent()) {
			throw ApiException.conflit("COURRIEL_DEJA_UTILISE", "Ce courriel est déjà utilisé.");
		}
		Niveau niveau = null;
		if (saisie.role() == Role.ETUDIANT) {
			exigerChamps("le numéro, le code Massar et la filière", saisie.numero(), saisie.codeMassar(), saisie.filiere());
			if (saisie.niveauId() != null) {
				niveau = niveaux.findById(saisie.niveauId()).orElse(null);
			}
			if (niveau == null) {
				throw ApiException.regleMetier("NIVEAU_OBLIGATOIRE", "Choisissez le niveau de l'étudiant.");
			}
		}
		if (saisie.role() == Role.ENSEIGNANT) {
			exigerChamps("le numéro, le code enseignant, le grade et la spécialité",
					saisie.numero(), saisie.codeEnseignant(), saisie.grade(), saisie.specialite());
		}
		return new Utilisateur.Profil(courriel, saisie.prenom().strip(), saisie.nom().strip(), saisie.role(),
				nettoyer(saisie.numero()), nettoyer(saisie.codeMassar()), nettoyer(saisie.filiere()), niveau,
				nettoyer(saisie.codeEnseignant()), nettoyer(saisie.grade()), nettoyer(saisie.specialite()));
	}

	private void verifierAdministrateur(UtilisateurConnecte admin) {
		// Deux administrateurs ne peuvent pas se retirer leurs droits simultanément.
		boolean autorise = utilisateurs.verrouillerAdministrateurs().stream()
			.anyMatch(compte -> compte.getId().equals(admin.id()) && compte.getVersionSession() == admin.versionSession());
		if (!autorise) {
			throw ApiException.accesRefuse("Les droits du compte ont changé. Reconnectez-vous.");
		}
	}

	private Utilisateur verrouiller(Long id) {
		return utilisateurs.verrouiller(id).orElseThrow(() -> ApiException.introuvable("Compte introuvable."));
	}

	private String encoder(String motDePasse) {
		if (motDePasse.length() < 12 || motDePasse.isBlank() || motDePasse.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw ApiException.regleMetier("MOT_DE_PASSE_INVALIDE",
					"Le mot de passe doit contenir au moins 12 caractères et tenir dans 72 octets.");
		}
		return encodeur.encode(motDePasse);
	}

	private static void exigerChamps(String libelle, String... valeurs) {
		for (String valeur : valeurs) {
			if (nettoyer(valeur) == null) {
				throw ApiException.regleMetier("PROFIL_INCOMPLET", "Renseignez " + libelle + ".");
			}
		}
	}

	private static String nettoyer(String valeur) {
		return valeur == null || valeur.isBlank() ? null : valeur.strip();
	}
}
