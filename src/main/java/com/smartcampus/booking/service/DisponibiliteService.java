package com.smartcampus.booking.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.dto.CreneauOccupeResponse;
import com.smartcampus.booking.dto.CreneauOccupeResponse.Nature;
import com.smartcampus.booking.model.Blocage;
import com.smartcampus.booking.model.Reservation;
import com.smartcampus.booking.repository.BlocageRepository;
import com.smartcampus.booking.repository.ReservationRepository;
import com.smartcampus.common.ApiException;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.service.EspaceService;
import com.smartcampus.room.service.FiltreDisponibilite;

/**
 * Moteur de disponibilité : ce qui occupe un espace sur une période, et quels espaces sont
 * pris sur un créneau. Un espace est occupé par une réservation confirmée ou par un blocage.
 */
@Service
public class DisponibiliteService implements FiltreDisponibilite {

	/** Fenêtre maximale d'une consultation, pour borner la taille de la réponse. */
	static final Duration FENETRE_MAX = Duration.ofDays(31);

	private final ReservationRepository reservations;

	private final BlocageRepository blocages;

	private final EspaceService espaceService;

	public DisponibiliteService(ReservationRepository reservations, BlocageRepository blocages,
			EspaceService espaceService) {
		this.reservations = reservations;
		this.blocages = blocages;
		this.espaceService = espaceService;
	}

	@Override
	@Transactional(readOnly = true)
	public Set<Long> espacesIndisponibles(Instant debut, Instant fin) {
		verifierPeriode(debut, fin);
		Set<Long> indisponibles = new HashSet<>(reservations.espacesReservesSurCreneau(debut, fin));
		indisponibles.addAll(blocages.espacesBloquesSurCreneau(debut, fin));
		return indisponibles;
	}

	/**
	 * Créneaux occupés d'un espace entre {@code du} et {@code au}, dans l'ordre chronologique.
	 * Un non-administrateur voit qu'un créneau est pris, pas par qui ni pourquoi (sauf les siens).
	 */
	@Transactional(readOnly = true)
	public List<CreneauOccupeResponse> creneauxOccupes(Long espaceId, Instant du, Instant au,
			UtilisateurConnecte utilisateur) {
		verifierPeriode(du, au);
		Espace espace = espaceService.charger(espaceId, utilisateur);

		Stream<CreneauOccupeResponse> pris = reservations.confirmeesSurCreneau(espace.getId(), du, au)
			.stream()
			.map(r -> depuis(r, utilisateur));
		Stream<CreneauOccupeResponse> bloques = blocages.surCreneau(espace.getId(), du, au)
			.stream()
			.map(DisponibiliteService::depuis);
		return Stream.concat(pris, bloques).sorted(Comparator.comparing(CreneauOccupeResponse::debut)).toList();
	}

	private static void verifierPeriode(Instant du, Instant au) {
		if (!au.isAfter(du)) {
			throw ApiException.requeteInvalide("Le paramètre « au » doit être postérieur à « du ».");
		}
		if (Duration.between(du, au).compareTo(FENETRE_MAX) > 0) {
			throw ApiException.requeteInvalide("La période consultée ne peut pas dépasser 31 jours.");
		}
	}

	private static CreneauOccupeResponse depuis(Reservation reservation, UtilisateurConnecte utilisateur) {
		boolean aMoi = reservation.getUtilisateur().getId().equals(utilisateur.id());
		boolean detail = aMoi || utilisateur.estAdministrateur();
		String auteur = utilisateur.estAdministrateur()
				? reservation.getUtilisateur().getPrenom() + " " + reservation.getUtilisateur().getNom() : null;
		return new CreneauOccupeResponse(reservation.getDebut(), reservation.getFin(), Nature.RESERVATION, aMoi,
				detail ? reservation.getMotif() : null, auteur, detail ? reservation.getId() : null);
	}

	private static CreneauOccupeResponse depuis(Blocage blocage) {
		return new CreneauOccupeResponse(blocage.getDebut(), blocage.getFin(), Nature.BLOCAGE, false,
				blocage.getMotif(), null, null);
	}

}
