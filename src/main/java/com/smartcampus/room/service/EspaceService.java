package com.smartcampus.room.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;
import com.smartcampus.room.dto.EspaceRequest;
import com.smartcampus.room.dto.EspaceResponse;
import com.smartcampus.room.dto.RechercheEspaces;
import com.smartcampus.room.model.Equipement;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.CategorieEspace;
import com.smartcampus.room.model.StatutEspace;
import com.smartcampus.room.repository.EquipementRepository;
import com.smartcampus.room.repository.EspaceRepository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class EspaceService {

	private final EspaceRepository espaces;

	private final EquipementRepository equipements;

	private final PolitiqueReservationEspace politique;

	private final CatalogueEspaceService catalogue;

	private final Clock clock;

	/** Fourni par le module de réservation ; résolu à l'usage car ce dernier dépend de ce service. */
	private final ObjectProvider<FiltreDisponibilite> filtreDisponibilite;

	public EspaceService(EspaceRepository espaces, EquipementRepository equipements,
			PolitiqueReservationEspace politique, CatalogueEspaceService catalogue, Clock clock,
			ObjectProvider<FiltreDisponibilite> filtreDisponibilite) {
		this.filtreDisponibilite = filtreDisponibilite;
		this.espaces = espaces;
		this.equipements = equipements;
		this.politique = politique;
		this.catalogue = catalogue;
		this.clock = clock;
	}

	/** Les espaces en maintenance restent visibles. Les espaces archivés sont réservés à l'administration. */
	@Transactional(readOnly = true)
	public PageResponse<EspaceResponse> rechercher(RechercheEspaces recherche, UtilisateurConnecte utilisateur) {
		if (recherche.type() != null && !recherche.type().isBlank() && !catalogue.contientCategorie(recherche.type())) {
			throw ApiException.requeteInvalide("Ce type d'espace n'existe pas dans le catalogue.");
		}
		boolean avecInactifs = recherche.inclureInactifs() && utilisateur.estAdministrateur();
		PageRequest page = PageRequest.of(Math.max(0, recherche.page()), PageResponse.borner(recherche.size()),
				Sort.by("code"));
		return PageResponse.depuis(
				espaces.findAll(critere(recherche, avecInactifs, indisponibles(recherche)), page),
				espace -> versReponse(espace, utilisateur));
	}

	/** Espaces à écarter quand la recherche porte sur un créneau ; vide sans créneau. */
	private Set<Long> indisponibles(RechercheEspaces recherche) {
		if (recherche.debut() == null && recherche.fin() == null) {
			return Set.of();
		}
		if (recherche.debut() == null || recherche.fin() == null) {
			throw ApiException.requeteInvalide("Les paramètres « debut » et « fin » vont ensemble.");
		}
		if (!recherche.fin().isAfter(recherche.debut())) {
			throw ApiException.requeteInvalide("Le paramètre « fin » doit être postérieur à « debut ».");
		}
		return filtreDisponibilite.getObject().espacesIndisponibles(recherche.debut(), recherche.fin());
	}

	@Transactional(readOnly = true)
	public EspaceResponse consulter(Long id, UtilisateurConnecte utilisateur) {
		return versReponse(charger(id, utilisateur), utilisateur);
	}

	/** Bâtiments ayant au moins un espace actif, pour alimenter le filtre de recherche. */
	@Transactional(readOnly = true)
	public List<String> batiments() {
		return espaces.batimentsActifs();
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public EspaceResponse creer(EspaceRequest requete, UtilisateurConnecte utilisateur) {
		String code = normaliserCode(requete.code());
		if (espaces.existsByCode(code)) {
			throw codeDejaUtilise(code);
		}
		Espace espace = new Espace(code, requete.libelle().strip(), categorie(requete), requete.capacite(),
				batiment(requete), requete.etage(), clock.instant());
		espace.definirEquipements(chargerEquipements(requete.equipementIds()));
		espace.changerStatut(requete.statutPour(StatutEspace.ACTIF), clock.instant());
		return versReponse(espaces.save(espace), utilisateur);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public EspaceResponse modifier(Long id, EspaceRequest requete, UtilisateurConnecte utilisateur) {
		Espace espace = chargerEnVerrouillant(id, utilisateur);
		String code = normaliserCode(requete.code());
		if (espaces.existsByCodeAndIdNot(code, id)) {
			throw codeDejaUtilise(code);
		}
		espace.modifier(code, requete.libelle().strip(), categorie(requete), requete.capacite(),
				batiment(requete), requete.etage(), requete.statutPour(espace.getStatut()),
				chargerEquipements(requete.equipementIds()), clock.instant());
		return versReponse(espace, utilisateur);
	}

	/**
	 * Charge un espace visible par l'utilisateur. Un espace archivé n'existe pas pour un
	 * non-administrateur : 404, et non 403, pour ne pas en révéler l'existence.
	 */
	@Transactional(readOnly = true)
	public Espace charger(Long id, UtilisateurConnecte utilisateur) {
		return espaces.findById(id)
			.filter(espace -> espace.getStatut() != StatutEspace.ARCHIVE || utilisateur.estAdministrateur())
			.orElseThrow(EspaceService::introuvable);
	}

	/**
	 * Comme {@link #charger}, mais en verrouillant la ligne de l'espace jusqu'à la fin de la
	 * transaction de l'appelant. Tout ce qui écrit dans le planning d'un espace (réservation,
	 * blocage) passe par ici : les écritures simultanées sur un même espace se font une par une.
	 */
	@Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
	public Espace chargerEnVerrouillant(Long id, UtilisateurConnecte utilisateur) {
		Espace espace = verrouillerPourPlanning(id);
		if (espace.getStatut() == StatutEspace.ARCHIVE && !utilisateur.estAdministrateur()) {
			throw introuvable();
		}
		return espace;
	}

	@Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
	public Espace verrouillerPourPlanning(Long id) {
		return espaces.verrouiller(id).orElseThrow(EspaceService::introuvable);
	}

	private EspaceResponse versReponse(Espace espace, UtilisateurConnecte utilisateur) {
		return EspaceResponse.depuis(espace, politique.evaluer(utilisateur, espace));
	}

	private CategorieEspace categorie(EspaceRequest requete) {
		if (requete.categorieId() != null) {
			return catalogue.categorie(requete.categorieId());
		}
		if (requete.type() != null && !requete.type().isBlank()) {
			return catalogue.categorie(requete.type());
		}
		throw ApiException.requeteInvalide("Choisissez une catégorie.");
	}

	private Batiment batiment(EspaceRequest requete) {
		if (requete.batimentId() != null) {
			return catalogue.batiment(requete.batimentId());
		}
		if (requete.batiment() != null && !requete.batiment().isBlank()) {
			return catalogue.batiment(requete.batiment());
		}
		throw ApiException.requeteInvalide("Choisissez un bâtiment.");
	}

	private List<Equipement> chargerEquipements(Set<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		List<Equipement> trouves = equipements.findAllById(ids);
		if (trouves.size() != ids.size()) {
			throw ApiException.regleMetier("EQUIPEMENT_INCONNU", "Au moins un équipement demandé n'existe pas.");
		}
		return trouves;
	}

	private static Specification<Espace> critere(RechercheEspaces recherche, boolean avecInactifs,
			Set<Long> indisponibles) {
		return (root, query, cb) -> {
			List<Predicate> predicats = new ArrayList<>();
			if (!indisponibles.isEmpty()) {
				predicats.add(cb.not(root.get("id").in(indisponibles)));
			}
			if (!avecInactifs) {
				predicats.add(cb.notEqual(root.get("statut"), StatutEspace.ARCHIVE));
			}
			if (recherche.debut() != null && recherche.fin() != null) {
				predicats.add(cb.equal(root.get("statut"), StatutEspace.ACTIF));
			}
			if (recherche.statut() != null) {
				predicats.add(cb.equal(root.get("statut"), recherche.statut()));
			}
			if (recherche.categorieId() != null) {
				predicats.add(cb.equal(root.get("categorie").get("id"), recherche.categorieId()));
			}
			if (recherche.type() != null && !recherche.type().isBlank()) {
				predicats.add(cb.equal(root.get("categorie").get("code"), recherche.type().strip().toUpperCase(Locale.ROOT)));
			}
			if (recherche.capaciteMin() != null) {
				predicats.add(cb.greaterThanOrEqualTo(root.get("capacite"), recherche.capaciteMin()));
			}
			if (recherche.batimentId() != null) {
				predicats.add(cb.equal(root.get("batiment").get("id"), recherche.batimentId()));
			}
			if (recherche.batiment() != null && !recherche.batiment().isBlank()) {
				predicats.add(cb.equal(cb.lower(root.get("batiment").get("nom")),
						recherche.batiment().strip().toLowerCase(Locale.ROOT)));
			}
			if (recherche.equipementIds() != null && !recherche.equipementIds().isEmpty()) {
				// L'espace doit posséder tous les équipements demandés, pas seulement l'un d'eux.
				Subquery<Long> possedes = query.subquery(Long.class);
				Root<Espace> espace = possedes.correlate(root);
				Join<Espace, Equipement> equipement = espace.join("equipements");
				possedes.select(cb.count(equipement)).where(equipement.get("id").in(recherche.equipementIds()));
				predicats.add(cb.equal(possedes, (long) recherche.equipementIds().size()));
			}
			if (recherche.q() != null && !recherche.q().isBlank()) {
				String motif = "%" + echapperLike(recherche.q().strip().toLowerCase(Locale.ROOT)) + "%";
				predicats.add(cb.or(cb.like(cb.lower(root.get("code")), motif, '\\'),
						cb.like(cb.lower(root.get("libelle")), motif, '\\')));
			}
			return cb.and(predicats.toArray(Predicate[]::new));
		};
	}

	/** Les caractères jokers saisis par l'utilisateur sont cherchés littéralement. */
	private static String echapperLike(String texte) {
		return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	private static String normaliserCode(String code) {
		return code.strip().toUpperCase(Locale.ROOT);
	}

	private static ApiException introuvable() {
		return ApiException.introuvable("Espace introuvable.");
	}

	private static ApiException codeDejaUtilise(String code) {
		return ApiException.conflit("CODE_ESPACE_DEJA_UTILISE", "Un espace porte déjà le code " + code + ".");
	}

}
