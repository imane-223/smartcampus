package com.smartcampus.auth.controller;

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

import com.smartcampus.auth.dto.GestionComptes.CompteImporte;
import com.smartcampus.auth.dto.GestionComptes.CompteResponse;
import com.smartcampus.auth.dto.GestionComptes.CreationRequest;
import com.smartcampus.auth.dto.GestionComptes.ImportRequest;
import com.smartcampus.auth.dto.GestionComptes.NiveauResponse;
import com.smartcampus.auth.dto.GestionComptes.ProfilRequest;
import com.smartcampus.auth.dto.GestionComptes.ReinitialisationRequest;
import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.service.GestionComptesService;
import com.smartcampus.common.PageResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/utilisateurs")
public class CompteController {

	private final GestionComptesService comptes;

	public CompteController(GestionComptesService comptes) {
		this.comptes = comptes;
	}

	@GetMapping
	public PageResponse<CompteResponse> lister(@RequestParam(defaultValue = "") String q,
			@RequestParam(required = false) Role role, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size) {
		return comptes.lister(q, role, page, size);
	}

	@GetMapping("/niveaux")
	public List<NiveauResponse> niveaux() {
		return comptes.niveaux();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CompteResponse creer(@Valid @RequestBody CreationRequest saisie) {
		return comptes.creer(saisie.profil(), saisie.motDePasseTemporaire());
	}

	@PutMapping("/{id}")
	public CompteResponse modifier(@PathVariable Long id, @Valid @RequestBody ProfilRequest saisie,
			@AuthenticationPrincipal UtilisateurConnecte admin) {
		return comptes.modifier(id, saisie, admin);
	}

	@PostMapping("/{id}/reinitialisation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reinitialiser(@PathVariable Long id, @Valid @RequestBody ReinitialisationRequest saisie,
			@AuthenticationPrincipal UtilisateurConnecte admin) {
		comptes.reinitialiser(id, saisie.motDePasseTemporaire(), admin);
	}

	@PostMapping("/import")
	@ResponseStatus(HttpStatus.CREATED)
	public List<CompteImporte> importer(@Valid @RequestBody ImportRequest saisie) {
		return comptes.importer(saisie.csv());
	}
}
