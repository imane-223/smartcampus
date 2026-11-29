package com.smartcampus.services;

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
import com.smartcampus.services.SignalementService.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/signalements")
public class SignalementController {

	private final SignalementService service;

	public SignalementController(SignalementService service) {
		this.service = service;
	}

	@GetMapping
	public PageResponse<Signalement> lister(@RequestParam(required = false) Statut statut,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size) {
		return service.lister(statut, utilisateur, page, size);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Signalement signaler(@Valid @RequestBody Saisie saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return service.signaler(saisie, utilisateur);
	}

	@GetMapping("/{id}")
	public Detail consulter(@PathVariable Long id, @AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return service.consulter(id, utilisateur);
	}

	@PutMapping("/{id}/statut")
	public Signalement traiter(@PathVariable Long id, @Valid @RequestBody Traitement saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return service.traiter(id, saisie.statut(), utilisateur);
	}

	@PostMapping("/{id}/commentaires")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void commenter(@PathVariable Long id, @Valid @RequestBody TexteCommentaire saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		service.commenter(id, saisie.contenu(), utilisateur);
	}
}
