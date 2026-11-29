package com.smartcampus.services;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.service.UtilisateurService;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;
import com.smartcampus.notification.NotificationService;
import com.smartcampus.room.service.EspaceService;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Service
public class SignalementService {

	private static final String COLONNES = """
			SELECT s.id, s.espace_id, e.code AS espace_code, e.libelle AS espace_nom, s.signale_par,
			       u.prenom, u.nom, s.categorie, s.titre, s.description, s.statut, s.cree_le, s.modifie_le
			FROM signalements s JOIN espaces e ON e.id = s.espace_id JOIN utilisateurs u ON u.id = s.signale_par
			""";

	private static final RowMapper<Signalement> LIRE = (rs, ligne) -> new Signalement(rs.getLong("id"),
			rs.getLong("espace_id"), rs.getString("espace_code"), rs.getString("espace_nom"), rs.getLong("signale_par"),
			rs.getString("prenom") + " " + rs.getString("nom"), Categorie.valueOf(rs.getString("categorie")),
			rs.getString("titre"), rs.getString("description"), Statut.valueOf(rs.getString("statut")),
			rs.getObject("cree_le", OffsetDateTime.class).toInstant(),
			rs.getObject("modifie_le", OffsetDateTime.class).toInstant());

	private final JdbcTemplate jdbc;
	private final EspaceService espaces;
	private final UtilisateurService utilisateurs;
	private final NotificationService notifications;
	private final Clock clock;

	public SignalementService(JdbcTemplate jdbc, EspaceService espaces, UtilisateurService utilisateurs,
			NotificationService notifications, Clock clock) {
		this.jdbc = jdbc;
		this.espaces = espaces;
		this.utilisateurs = utilisateurs;
		this.notifications = notifications;
		this.clock = clock;
	}

	@PreAuthorize("hasAnyRole('ETUDIANT', 'ENSEIGNANT')")
	@Transactional
	public Signalement signaler(Saisie saisie, UtilisateurConnecte auteur) {
		espaces.charger(saisie.espaceId(), auteur);
		var maintenant = Timestamp.from(clock.instant());
		Long id = jdbc.queryForObject("""
				INSERT INTO signalements (espace_id, signale_par, categorie, titre, description, cree_le, modifie_le)
				VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id
				""", Long.class, saisie.espaceId(), auteur.id(), saisie.categorie().name(), saisie.titre().strip(),
				saisie.description().strip(), maintenant, maintenant);
		for (Long admin : utilisateurs.idsAdministrateursActifs()) {
			notifications.envoyer(admin, "Un signalement a été déposé dans un espace du campus.", "SIGNALEMENT", id);
		}
		return charger(id, auteur, false);
	}

	@Transactional(readOnly = true)
	public PageResponse<Signalement> lister(Statut statut, UtilisateurConnecte courant, int page, int size) {
		PageRequest pagination = PageRequest.of(Math.max(0, page), PageResponse.borner(size));
		StringBuilder filtre = new StringBuilder(" WHERE true");
		List<Object> arguments = new ArrayList<>();
		if (!courant.estAdministrateur()) {
			filtre.append(" AND s.signale_par = ?");
			arguments.add(courant.id());
		}
		if (statut != null) {
			filtre.append(" AND s.statut = ?");
			arguments.add(statut.name());
		}
		Long total = jdbc.queryForObject("SELECT count(*) FROM signalements s" + filtre,
				Long.class, arguments.toArray());
		arguments.add(pagination.getPageSize());
		arguments.add(pagination.getOffset());
		var contenu = jdbc.query(COLONNES + filtre + " ORDER BY s.cree_le DESC, s.id DESC LIMIT ? OFFSET ?",
				LIRE, arguments.toArray());
		return new PageResponse<>(contenu, pagination.getPageNumber(), pagination.getPageSize(), total);
	}

	@Transactional(readOnly = true)
	public Detail consulter(Long id, UtilisateurConnecte courant) {
		Signalement signalement = charger(id, courant, false);
		var commentaires = jdbc.query("""
				SELECT c.id, u.prenom, u.nom, c.contenu, c.cree_le
				FROM signalement_commentaires c JOIN utilisateurs u ON c.auteur_id = u.id
				WHERE c.signalement_id = ? ORDER BY c.id
				""", (rs, ligne) -> new Commentaire(rs.getLong("id"), rs.getString("prenom") + " " + rs.getString("nom"),
						rs.getString("contenu"), rs.getObject("cree_le", OffsetDateTime.class).toInstant()), id);
		return new Detail(signalement, commentaires);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public Signalement traiter(Long id, Statut statut, UtilisateurConnecte admin) {
		Signalement signalement = charger(id, admin, true);
		if (signalement.statut() == statut) {
			return signalement;
		}
		exigerOuvert(signalement);
		Timestamp maintenant = Timestamp.from(clock.instant());
		jdbc.update("""
				UPDATE signalements SET statut = ?, traite_par = ?, modifie_le = ?, ferme_le = ? WHERE id = ?
				""", statut.name(), admin.id(), maintenant, statut == Statut.FERME ? maintenant : null, id);
		notifications.envoyer(signalement.auteurId(), "Le statut de votre signalement a changé.", "SIGNALEMENT", id);
		return charger(id, admin, false);
	}

	@Transactional
	public void commenter(Long id, String contenu, UtilisateurConnecte courant) {
		Signalement signalement = charger(id, courant, true);
		exigerOuvert(signalement);
		Timestamp maintenant = Timestamp.from(clock.instant());
		jdbc.update("""
				INSERT INTO signalement_commentaires (signalement_id, auteur_id, contenu, cree_le)
				VALUES (?, ?, ?, ?)
				""", id, courant.id(), contenu.strip(), maintenant);
		jdbc.update("UPDATE signalements SET modifie_le = ? WHERE id = ?", maintenant, id);
		if (courant.estAdministrateur()) {
			notifications.envoyer(signalement.auteurId(), "L'administration a commenté votre signalement.",
					"SIGNALEMENT", id);
		}
		else {
			for (Long admin : utilisateurs.idsAdministrateursActifs()) {
				notifications.envoyer(admin, "Un commentaire a été ajouté à un signalement.", "SIGNALEMENT", id);
			}
		}
	}

	private Signalement charger(Long id, UtilisateurConnecte courant, boolean verrouiller) {
		String verrou = verrouiller ? " FOR UPDATE OF s" : "";
		return jdbc.query(COLONNES + " WHERE s.id = ?" + verrou, LIRE, id).stream()
			.filter(s -> courant.estAdministrateur() || Objects.equals(s.auteurId(), courant.id()))
			.findFirst().orElseThrow(() -> ApiException.introuvable("Signalement introuvable."));
	}

	private static void exigerOuvert(Signalement signalement) {
		if (signalement.statut() == Statut.FERME) {
			throw ApiException.conflit("SIGNALEMENT_FERME", "Ce signalement est fermé.");
		}
	}

	public enum Categorie { MATERIEL, PROPRETE, SECURITE, AUTRE }

	public enum Statut { OUVERT, EN_COURS, RESOLU, FERME }

	public record Saisie(@NotNull @Positive Long espaceId, @NotNull Categorie categorie,
			@NotBlank @Size(max = 120) String titre, @NotBlank @Size(max = 2000) String description) {
	}

	public record Traitement(@NotNull Statut statut) {
	}

	public record TexteCommentaire(@NotBlank @Size(max = 1000) String contenu) {
	}

	public record Signalement(Long id, Long espaceId, String espaceCode, String espaceNom, Long auteurId, String auteur,
			Categorie categorie, String titre, String description, Statut statut, Instant creeLe, Instant modifieLe) {
	}

	public record Commentaire(Long id, String auteur, String contenu, Instant creeLe) {
	}

	public record Detail(Signalement signalement, List<Commentaire> commentaires) {
	}
}
