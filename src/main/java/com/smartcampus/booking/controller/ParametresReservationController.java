package com.smartcampus.booking.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.service.ParametresReservationService;
import com.smartcampus.booking.service.ParametresReservationService.Parametres;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/parametres/reservation")
public class ParametresReservationController {

	private final ParametresReservationService parametres;

	public ParametresReservationController(ParametresReservationService parametres) {
		this.parametres = parametres;
	}

	@GetMapping
	public Parametres lire() {
		return parametres.lire();
	}

	@PutMapping
	public Parametres modifier(@Valid @RequestBody Parametres saisie,
			@AuthenticationPrincipal UtilisateurConnecte admin) {
		return parametres.modifier(saisie, admin);
	}
}
