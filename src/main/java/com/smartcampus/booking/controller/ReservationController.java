package com.smartcampus.booking.controller;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.dto.ReglesReservationResponse;
import com.smartcampus.booking.dto.AnnulationRequest;
import com.smartcampus.booking.dto.DecisionReservationRequest;
import com.smartcampus.booking.dto.ReservationRequest;
import com.smartcampus.booking.dto.ReservationResponse;
import com.smartcampus.booking.model.EtatReservation;
import com.smartcampus.booking.service.ReglesReservation;
import com.smartcampus.booking.service.ReservationService;
import com.smartcampus.common.PageResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

	private final ReservationService reservationService;

	private final ReglesReservation regles;

	public ReservationController(ReservationService reservationService, ReglesReservation regles) {
		this.reservationService = reservationService;
		this.regles = regles;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ReservationResponse creer(@Valid @RequestBody ReservationRequest requete,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.creer(requete, utilisateur);
	}

	/** Règles de gestion applicables à l'utilisateur courant, et fuseau du campus. */
	@GetMapping("/regles")
	public ReglesReservationResponse regles(@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return regles.decrire(utilisateur.role());
	}

	@GetMapping("/miennes")
	public PageResponse<ReservationResponse> miennes(@RequestParam(defaultValue = "false") boolean aVenir,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.miennes(utilisateur, aVenir, page, size);
	}

	/** Toutes les réservations : administrateur uniquement. */
	@GetMapping
	public PageResponse<ReservationResponse> toutes(@RequestParam(required = false) Long espaceId,
			@RequestParam(required = false) Long utilisateurId, @RequestParam(required = false) Instant du,
			@RequestParam(required = false) Instant au, @RequestParam(defaultValue = "0") int page,
			@RequestParam(required = false) EtatReservation statut,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.toutes(espaceId, utilisateurId, du, au, statut, utilisateur, page, size);
	}

	@GetMapping("/{id}")
	public ReservationResponse consulter(@PathVariable Long id,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.consulter(id, utilisateur);
	}

	/** Annuler n'efface rien : la réservation passe à ANNULEE et le créneau se libère. */
	@PostMapping("/{id}/annulation")
	public ReservationResponse annuler(@PathVariable Long id, @Valid @RequestBody AnnulationRequest saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.annuler(id, saisie.motif(), utilisateur);
	}

	@PostMapping("/{id}/decision")
	public ReservationResponse decider(@PathVariable Long id, @Valid @RequestBody DecisionReservationRequest saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return reservationService.decider(id, saisie, utilisateur);
	}

}
