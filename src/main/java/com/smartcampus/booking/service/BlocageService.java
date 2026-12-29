package com.smartcampus.booking.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.service.UtilisateurService;
import com.smartcampus.booking.dto.BlocageRequest;
import com.smartcampus.booking.dto.BlocageResponse;
import com.smartcampus.booking.dto.ReservationResponse;
import com.smartcampus.booking.dto.ReservationResponse.Auteur;
import com.smartcampus.booking.dto.ReservationResponse.EspaceResume;
import com.smartcampus.booking.model.Blocage;
import com.smartcampus.booking.model.Reservation;
import com.smartcampus.booking.repository.BlocageRepository;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.ViolationsSql;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.service.EspaceService;

/** Prévisualisation, confirmation et levée des blocages de maintenance. */
@Service
@PreAuthorize("hasRole('ADMINISTRATEUR')")
public class BlocageService {

	private final BlocageRepository blocages;
	private final EspaceService espaces;
	private final UtilisateurService utilisateurs;
	private final ReservationService reservations;
	private final Clock clock;

	public BlocageService(BlocageRepository blocages, EspaceService espaces,
			UtilisateurService utilisateurs, ReservationService reservations, Clock clock) {
		this.blocages = blocages;
		this.espaces = espaces;
		this.utilisateurs = utilisateurs;
		this.reservations = reservations;
		this.clock = clock;
	}

	@Transactional
	public BlocageResponse creer(BlocageRequest requete, UtilisateurConnecte admin) {
		Espace espace = espaces.chargerEnVerrouillant(requete.espaceId(), admin);
		Instant maintenant = clock.instant();
		verifierCreneau(espace.getId(), requete.debut(), requete.fin(), maintenant);
		List<Reservation> concernees = reservations.impactBlocage(espace.getId(), requete.debut(),
				requete.fin(), maintenant);
		Set<Long> attendues = requete.reservationsConfirmees() == null ? Set.of() : requete.reservationsConfirmees();
		Set<Long> trouvees = concernees.stream().map(Reservation::getId).collect(Collectors.toSet());
		if (!trouvees.equals(attendues)) {
			throw ApiException.conflit("IMPACT_BLOCAGE_MODIFIE", "Consultez à nouveau les réservations concernées.");
		}
		Blocage blocage = new Blocage(espace, requete.debut(), requete.fin(), requete.motif().strip(),
				utilisateurs.reference(admin.id()), maintenant);
		try {
			blocages.saveAndFlush(blocage);
		}
		catch (RuntimeException ex) {
			if (ViolationsSql.estViolationExclusion(ex)) {
				throw dejaBloque();
			}
			throw ex;
		}
		reservations.annulerPourBlocage(concernees, blocage, admin, maintenant);
		return versReponse(blocage, reservations.decrire(concernees, admin, maintenant));
	}

	@Transactional(readOnly = true)
	public List<ReservationResponse> apercu(Long espaceId, Instant debut, Instant fin, UtilisateurConnecte admin) {
		espaces.charger(espaceId, admin);
		Instant maintenant = clock.instant();
		verifierCreneau(espaceId, debut, fin, maintenant);
		return reservations.decrire(reservations.impactBlocage(espaceId, debut, fin, maintenant), admin, maintenant);
	}

	@Transactional(readOnly = true)
	public BlocageResponse consulter(Long id, UtilisateurConnecte admin) {
		Blocage blocage = blocages.findById(id).orElseThrow(BlocageService::introuvable);
		return versReponse(blocage, reservations.annuleesParBlocage(id, admin, clock.instant()));
	}

	@Transactional(readOnly = true)
	public List<BlocageResponse> lister(Long espaceId, boolean inclureTermines) {
		List<Blocage> trouves = inclureTermines ? blocages.findAllByOrderByDebutAsc()
				: blocages.nonTermines(clock.instant());
		return trouves.stream().filter(b -> espaceId == null || b.getEspace().getId().equals(espaceId))
			.map(b -> versReponse(b, List.of())).toList();
	}

	@Transactional
	public void lever(Long id) {
		Long espaceId = blocages.espaceDe(id).orElseThrow(BlocageService::introuvable);
		espaces.verrouillerPourPlanning(espaceId);
		Blocage blocage = blocages.findById(id).orElseThrow(BlocageService::introuvable);
		if (blocage.getLeveLe() == null) {
			blocage.lever(clock.instant());
		}
	}

	private static BlocageResponse versReponse(Blocage blocage, List<ReservationResponse> concernees) {
		return new BlocageResponse(blocage.getId(), EspaceResume.depuis(blocage.getEspace()), blocage.getDebut(),
				blocage.getFin(), blocage.getMotif(), Auteur.depuis(blocage.getCreePar()), blocage.getCreeLe(),
				blocage.getLeveLe(), concernees);
	}

	private void verifierCreneau(Long espaceId, Instant debut, Instant fin, Instant maintenant) {
		if (!fin.isAfter(debut)) {
			throw ApiException.regleMetier("CRENEAU_INVALIDE", "La fin doit être postérieure au début.");
		}
		if (!fin.isAfter(maintenant)) {
			throw ApiException.regleMetier("CRENEAU_PASSE", "Le créneau du blocage est déjà passé.");
		}
		if (!blocages.surCreneau(espaceId, debut, fin).isEmpty()) {
			throw dejaBloque();
		}
	}

	private static ApiException dejaBloque() {
		return ApiException.conflit("BLOCAGE_CHEVAUCHEMENT", "Un blocage couvre déjà une partie de ce créneau.");
	}

	private static ApiException introuvable() {
		return ApiException.introuvable("Blocage introuvable.");
	}
}
