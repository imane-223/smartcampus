package com.smartcampus.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
public class AnnonceService {

	private static final String COLONNES = """
			SELECT id, titre, contenu, public_valeur, publiee_le, expire_le, retiree_le,
			       (SELECT nom FROM annonce_fiches WHERE annonce_id = annonces.id) AS fiche_nom FROM annonces
			""";
	private static final String VISIBILITE = """
			retiree_le IS NULL AND publiee_le <= ? AND expire_le > ?
			  AND (public_type = 'CAMPUS' OR public_valeur = ?)
			""";
	private static final int TAILLE_FICHE_MAX = 5 * 1024 * 1024;

	private static final RowMapper<Annonce> LIRE = (rs, ligne) -> {
		String publicRole = rs.getString("public_valeur");
		OffsetDateTime retrait = rs.getObject("retiree_le", OffsetDateTime.class);
		return new Annonce(rs.getLong("id"), rs.getString("titre"), rs.getString("contenu"),
				publicRole == null ? null : Role.valueOf(publicRole),
				rs.getObject("publiee_le", OffsetDateTime.class).toInstant(),
				rs.getObject("expire_le", OffsetDateTime.class).toInstant(),
				retrait == null ? null : retrait.toInstant(), rs.getString("fiche_nom"));
	};

	private final JdbcTemplate jdbc;
	private final Clock clock;

	public AnnonceService(JdbcTemplate jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<Annonce> visibles(Role role, int page, int size) {
		Timestamp maintenant = Timestamp.from(clock.instant());
		return lister(page, size, " WHERE " + VISIBILITE, List.of(maintenant, maintenant, role.name()));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional(readOnly = true)
	public PageResponse<Annonce> toutes(int page, int size) {
		return lister(page, size, "", List.of());
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public Annonce publier(Saisie saisie, UtilisateurConnecte admin, MultipartFile fichier) {
		Instant maintenant = clock.instant();
		verifier(saisie, maintenant);
		Fiche fiche = fichier == null ? null : lireFiche(fichier);
		Timestamp publication = Timestamp.from(maintenant);
		Long id = jdbc.queryForObject("""
				INSERT INTO annonces (auteur_id, titre, contenu, public_type, public_valeur, publiee_le, expire_le, cree_le)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
				""", Long.class, admin.id(), saisie.titre().strip(), saisie.contenu().strip(), typePublic(saisie),
				rolePublic(saisie), publication, Timestamp.from(saisie.expireLe()), publication);
		if (fiche != null) enregistrerFiche(id, fiche);
		return charger(id);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public Annonce modifier(Long id, Saisie saisie, MultipartFile fichier, boolean retirerFiche) {
		verifier(saisie, clock.instant());
		Fiche fiche = fichier == null ? null : lireFiche(fichier);
		if (jdbc.update("""
				UPDATE annonces SET titre = ?, contenu = ?, public_type = ?, public_valeur = ?, expire_le = ?
				WHERE id = ? AND retiree_le IS NULL
				""", saisie.titre().strip(), saisie.contenu().strip(), typePublic(saisie), rolePublic(saisie),
				Timestamp.from(saisie.expireLe()), id) == 0) {
			throw ApiException.introuvable("Cette annonce n'est plus modifiable.");
		}
		if (fiche != null) {
			enregistrerFiche(id, fiche);
		}
		else if (retirerFiche) {
			jdbc.update("DELETE FROM annonce_fiches WHERE annonce_id = ?", id);
		}
		return charger(id);
	}

	@Transactional(readOnly = true)
	public Fiche telechargerFiche(Long id, Role role) {
		String requete = "SELECT nom, fichier FROM annonces JOIN annonce_fiches ON annonce_id = id WHERE id = ?";
		Timestamp maintenant = Timestamp.from(clock.instant());
		boolean admin = role == Role.ADMINISTRATEUR;
		return jdbc.query(requete + (admin ? "" : " AND " + VISIBILITE),
				(rs, ligne) -> new Fiche(rs.getString("nom"), rs.getBytes("fichier")),
				admin ? new Object[] { id } : new Object[] { id, maintenant, maintenant, role.name() })
			.stream().findFirst().orElseThrow(() -> ApiException.introuvable("Fiche d'annonce introuvable."));
	}

	private void enregistrerFiche(Long id, Fiche fiche) {
		jdbc.update("""
				INSERT INTO annonce_fiches (annonce_id, nom, fichier) VALUES (?, ?, ?)
				ON CONFLICT (annonce_id) DO UPDATE SET nom = excluded.nom, fichier = excluded.fichier
				""", id, fiche.nom(), fiche.fichier());
	}

	private static Fiche lireFiche(MultipartFile fichier) {
		if (fichier.getSize() < 8 || fichier.getSize() > TAILLE_FICHE_MAX) {
			throw ApiException.requeteInvalide("Choisissez une fiche PDF non vide de 5 Mo maximum.");
		}
		byte[] donnees;
		try {
			donnees = fichier.getBytes();
		}
		catch (IOException e) {
			throw ApiException.requeteInvalide("La fiche n'a pas pu être lue. Sélectionnez-la à nouveau.");
		}
		if (!new String(donnees, 0, 8, StandardCharsets.US_ASCII).matches("%PDF-[12]\\.[0-9]")) {
			throw ApiException.requeteInvalide("Seules les fiches au format PDF sont acceptées.");
		}
		String original = fichier.getOriginalFilename();
		String nom = original == null ? "fiche-annonce" : original.replace('\\', '/');
		nom = nom.substring(nom.lastIndexOf('/') + 1).replaceFirst("(?i)\\.pdf$", "")
			.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
		int caracteres = Math.min(120, nom.codePointCount(0, nom.length()));
		return new Fiche((nom.isBlank() ? "fiche-annonce" : nom.substring(0, nom.offsetByCodePoints(0, caracteres)))
				+ ".pdf", donnees);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public void retirer(Long id) {
		if (jdbc.update("UPDATE annonces SET retiree_le = coalesce(retiree_le, ?) WHERE id = ?",
				Timestamp.from(clock.instant()), id) == 0) {
			throw ApiException.introuvable("Annonce introuvable.");
		}
	}

	private PageResponse<Annonce> lister(int page, int size, String filtre, List<Object> arguments) {
		PageRequest pagination = PageRequest.of(Math.max(0, page), PageResponse.borner(size));
		var parametres = new java.util.ArrayList<>(arguments);
		parametres.add(pagination.getPageSize());
		parametres.add(pagination.getOffset());
		var contenu = jdbc.query(COLONNES + filtre + " ORDER BY publiee_le DESC, id DESC LIMIT ? OFFSET ?",
				LIRE, parametres.toArray());
		Long total = jdbc.queryForObject("SELECT count(*) FROM annonces" + filtre, Long.class, arguments.toArray());
		return new PageResponse<>(contenu, pagination.getPageNumber(), pagination.getPageSize(), total);
	}

	private Annonce charger(Long id) {
		return jdbc.query(COLONNES + " WHERE id = ?", LIRE, id).stream().findFirst()
			.orElseThrow(() -> ApiException.introuvable("Annonce introuvable."));
	}

	private static void verifier(Saisie saisie, Instant maintenant) {
		if (!saisie.expireLe().isAfter(maintenant) || saisie.expireLe().isAfter(maintenant.plusSeconds(31622400L * 5))) {
			throw ApiException.regleMetier("EXPIRATION_INVALIDE", "Choisissez une expiration future, dans les cinq ans.");
		}
		if (saisie.publicRole() == Role.ADMINISTRATEUR) {
			throw ApiException.regleMetier("PUBLIC_INVALIDE", "Choisissez tout le campus, les étudiants ou les enseignants.");
		}
	}

	private static String typePublic(Saisie saisie) {
		return saisie.publicRole() == null ? "CAMPUS" : "ROLE";
	}

	private static String rolePublic(Saisie saisie) {
		return saisie.publicRole() == null ? null : saisie.publicRole().name();
	}

	public record Saisie(@NotBlank @Size(max = 120) String titre, @NotBlank @Size(max = 3000) String contenu,
			Role publicRole, @NotNull Instant expireLe) {
	}

	public record Annonce(Long id, String titre, String contenu, Role publicRole, Instant publieeLe,
			Instant expireLe, Instant retireeLe, String ficheNom) {
	}

	public record Fiche(String nom, byte[] fichier) {
	}
}
