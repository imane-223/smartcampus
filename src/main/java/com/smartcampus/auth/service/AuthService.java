package com.smartcampus.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.dto.UtilisateurResponse;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.audit.ActionAudit;
import com.smartcampus.common.audit.EvenementAudit;
import com.smartcampus.common.audit.JournalAudit;

/**
 * Vérification des identifiants, avec les règles anti-énumération :
 * <ol>
 * <li>un mot de passe refusé produit toujours la même erreur, que le compte soit inconnu, actif,
 * désactivé ou verrouillé ;</li>
 * <li>un hachage BCrypt est calculé dans tous les cas, pour que le temps de réponse ne distingue
 * pas un compte inconnu d'un compte connu ;</li>
 * <li>l'état du compte (désactivé, verrouillé) n'est révélé qu'après un mot de passe correct.</li>
 * </ol>
 */
@Service
public class AuthService {

	/** BCrypt ignore tout ce qui dépasse 72 octets, et l'encodeur refuse ces entrées. */
	private static final int BCRYPT_MAX_OCTETS = 72;

	private final UtilisateurRepository utilisateurs;

	private final PasswordEncoder passwordEncoder;

	private final JournalAudit journal;

	private final AuthProperties proprietes;

	private final Clock clock;

	/** Hachage d'un secret aléatoire, comparé quand il n'y a aucun vrai hachage à comparer. */
	private final String hachageFactice;

	public AuthService(UtilisateurRepository utilisateurs, PasswordEncoder passwordEncoder, JournalAudit journal,
			AuthProperties proprietes, Clock clock) {
		this.utilisateurs = utilisateurs;
		this.passwordEncoder = passwordEncoder;
		this.journal = journal;
		this.proprietes = proprietes;
		this.clock = clock;
		this.hachageFactice = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	/**
	 * Vérifie les identifiants et renvoie l'identité à placer en session.
	 * <p>
	 * {@code noRollbackFor} : le compteur d'échecs doit être validé en base même quand la
	 * méthode se termine par une exception.
	 */
	@Transactional(noRollbackFor = ApiException.class)
	public UtilisateurConnecte authentifier(String courrielSaisi, String motDePasse) {
		String courriel = Utilisateur.normaliserCourriel(courrielSaisi);
		Instant maintenant = clock.instant();

		Optional<Utilisateur> trouve = Role.courrielInstitutionnel(courriel)
				? utilisateurs.findByCourrielPourMiseAJour(courriel) : Optional.empty();
		if (trouve.isEmpty()) {
			motDePasseCorrect(motDePasse, hachageFactice);
			throw identifiantsInvalides();
		}
		Utilisateur utilisateur = trouve.get();

		if (!motDePasseCorrect(motDePasse, utilisateur.getMotDePasseHash())) {
			enregistrerEchec(utilisateur, maintenant);
			throw identifiantsInvalides();
		}

		// À partir d'ici le mot de passe est correct : l'état du compte peut être révélé.
		if (!utilisateur.isActif()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "COMPTE_DESACTIVE",
					"Ce compte est désactivé. Contactez l'administration.");
		}
		if (utilisateur.estVerrouille(maintenant)) {
			Instant finVerrou = utilisateur.getVerrouilleJusquA();
			throw new ApiException(HttpStatus.LOCKED, "COMPTE_VERROUILLE",
					"Compte temporairement verrouillé après plusieurs échecs de connexion. Réessayez "
							+ dureeRelative(Duration.between(maintenant, finVerrou)) + ".",
					finVerrou);
		}

		utilisateur.enregistrerSucces(maintenant);
		journal.enregistrer(new EvenementAudit(ActionAudit.CONNEXION_REUSSIE, utilisateur.getId(),
				utilisateur.getCourriel(), null));
		return UtilisateurConnecte.depuis(utilisateur);
	}

	/**
	 * Profil à jour de l'utilisateur en session. Un compte supprimé ou désactivé depuis
	 * l'ouverture de la session n'est plus considéré comme authentifié.
	 */
	@Transactional(readOnly = true)
	public UtilisateurResponse profil(Long utilisateurId) {
		return utilisateurs.findById(utilisateurId)
			.filter(Utilisateur::isActif)
			.map(UtilisateurResponse::depuis)
			.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE",
					"Authentification requise."));
	}

	private void enregistrerEchec(Utilisateur utilisateur, Instant maintenant) {
		boolean dejaVerrouille = utilisateur.estVerrouille(maintenant);
		int echecs = utilisateur.enregistrerEchec(maintenant, proprietes.maxEchecs(),
				proprietes.dureeVerrouillage());
		if (dejaVerrouille) {
			return;
		}
		if (echecs >= proprietes.seuilAudit()) {
			journal.enregistrer(new EvenementAudit(ActionAudit.CONNEXION_ECHECS_REPETES, null,
					utilisateur.getCourriel(), echecs + " échecs consécutifs"));
		}
		if (utilisateur.estVerrouille(maintenant)) {
			journal.enregistrer(new EvenementAudit(ActionAudit.COMPTE_VERROUILLE, null, utilisateur.getCourriel(),
					"jusqu'à " + utilisateur.getVerrouilleJusquA()));
		}
	}

	/** Effectue toujours exactement une comparaison BCrypt, quel que soit le cas. */
	private boolean motDePasseCorrect(String motDePasse, String hachage) {
		if (motDePasse == null || motDePasse.isEmpty()
				|| motDePasse.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_OCTETS) {
			passwordEncoder.matches("mot-de-passe-inutilisable", hachageFactice);
			return false;
		}
		return passwordEncoder.matches(motDePasse, hachage);
	}

	private static ApiException identifiantsInvalides() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES",
				"Courriel ou mot de passe incorrect.");
	}

	/** « dans 15 minutes » : jamais d'heure locale du serveur dans un message. */
	static String dureeRelative(Duration duree) {
		long secondes = Math.max(1, duree.toSeconds());
		if (secondes < 60) {
			return "dans moins d'une minute";
		}
		long minutes = (secondes + 59) / 60;
		return "dans " + minutes + (minutes > 1 ? " minutes" : " minute");
	}

}
