package com.smartcampus.room.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.PageResponse;
import com.smartcampus.room.dto.EspaceRequest;
import com.smartcampus.room.dto.EspaceResponse;
import com.smartcampus.room.dto.RechercheEspaces;
import com.smartcampus.room.model.StatutEspace;
import com.smartcampus.room.service.EspaceService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/espaces")
public class EspaceController {

	private final EspaceService espaceService;

	public EspaceController(EspaceService espaceService) {
		this.espaceService = espaceService;
	}

	@GetMapping
	public PageResponse<EspaceResponse> rechercher(@RequestParam(required = false) String type,
			@RequestParam(required = false) Long categorieId,
			@RequestParam(required = false) Integer capaciteMin, @RequestParam(required = false) String batiment,
			@RequestParam(required = false) Long batimentId, @RequestParam(required = false) StatutEspace statut,
			@RequestParam(required = false) String q, @RequestParam(required = false) java.time.Instant debut,
			@RequestParam(required = false) java.time.Instant fin,
			@RequestParam(required = false) java.util.Set<Long> equipementIds,
			@RequestParam(defaultValue = "false") boolean inclureInactifs,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return espaceService.rechercher(
				new RechercheEspaces(type, categorieId, capaciteMin, batiment, batimentId, statut, q, debut, fin,
						equipementIds, inclureInactifs, page, size),
				utilisateur);
	}

	@GetMapping("/batiments")
	public List<String> batiments() {
		return espaceService.batiments();
	}

	@GetMapping("/{id}")
	public EspaceResponse consulter(@PathVariable Long id, @AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return espaceService.consulter(id, utilisateur);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public EspaceResponse creer(@Valid @RequestBody EspaceRequest requete,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return espaceService.creer(requete, utilisateur);
	}

	@PutMapping("/{id}")
	public EspaceResponse modifier(@PathVariable Long id, @Valid @RequestBody EspaceRequest requete,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return espaceService.modifier(id, requete, utilisateur);
	}

}
