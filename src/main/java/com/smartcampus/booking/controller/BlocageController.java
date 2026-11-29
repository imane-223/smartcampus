package com.smartcampus.booking.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.dto.BlocageRequest;
import com.smartcampus.booking.dto.BlocageResponse;
import com.smartcampus.booking.dto.ReservationResponse;
import com.smartcampus.booking.service.BlocageService;

import jakarta.validation.Valid;

/** Blocages de maintenance : administrateur uniquement (contrôlé par le service). */
@RestController
@RequestMapping("/api/blocages")
public class BlocageController {

	private final BlocageService blocageService;

	public BlocageController(BlocageService blocageService) {
		this.blocageService = blocageService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public BlocageResponse creer(@Valid @RequestBody BlocageRequest requete,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return blocageService.creer(requete, utilisateur);
	}

	@GetMapping("/apercu")
	public List<ReservationResponse> apercu(@RequestParam Long espaceId, @RequestParam Instant debut,
			@RequestParam Instant fin, @AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return blocageService.apercu(espaceId, debut, fin, utilisateur);
	}

	@GetMapping
	public List<BlocageResponse> lister(@RequestParam(required = false) Long espaceId,
			@RequestParam(defaultValue = "false") boolean inclureTermines) {
		return blocageService.lister(espaceId, inclureTermines);
	}

	@GetMapping("/{id}")
	public BlocageResponse consulter(@PathVariable Long id,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return blocageService.consulter(id, utilisateur);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void lever(@PathVariable Long id) {
		blocageService.lever(id);
	}

}
