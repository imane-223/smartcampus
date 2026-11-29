package com.smartcampus.booking.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.dto.CreneauOccupeResponse;
import com.smartcampus.booking.service.DisponibiliteService;

@RestController
public class DisponibiliteController {

	private final DisponibiliteService disponibiliteService;

	public DisponibiliteController(DisponibiliteService disponibiliteService) {
		this.disponibiliteService = disponibiliteService;
	}

	/** Créneaux occupés d'un espace sur une période d'au plus 31 jours (instants ISO en UTC). */
	@GetMapping("/api/espaces/{id}/disponibilites")
	public List<CreneauOccupeResponse> creneauxOccupes(@PathVariable Long id, @RequestParam Instant du,
			@RequestParam Instant au, @AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return disponibiliteService.creneauxOccupes(id, du, au, utilisateur);
	}

}
