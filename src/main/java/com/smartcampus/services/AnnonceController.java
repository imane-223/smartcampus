package com.smartcampus.services;

import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.PageResponse;
import com.smartcampus.services.AnnonceService.Annonce;
import com.smartcampus.services.AnnonceService.Saisie;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/annonces")
public class AnnonceController {

	private final AnnonceService service;

	public AnnonceController(AnnonceService service) {
		this.service = service;
	}

	@GetMapping
	public PageResponse<Annonce> visibles(@AuthenticationPrincipal UtilisateurConnecte utilisateur,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return service.visibles(utilisateur.role(), page, size);
	}

	@GetMapping("/gestion")
	public PageResponse<Annonce> toutes(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return service.toutes(page, size);
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public Annonce publier(@Valid @RequestBody Saisie saisie, @AuthenticationPrincipal UtilisateurConnecte admin) {
		return service.publier(saisie, admin, null);
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@ResponseStatus(HttpStatus.CREATED)
	public Annonce publierAvecFiche(@Valid @RequestPart("annonce") Saisie saisie, @RequestPart("fiche") MultipartFile fiche,
			@AuthenticationPrincipal UtilisateurConnecte admin) {
		return service.publier(saisie, admin, fiche);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public Annonce modifier(@PathVariable Long id, @Valid @RequestBody Saisie saisie) {
		return service.modifier(id, saisie, null, false);
	}

	@PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	public Annonce modifierAvecFiche(@PathVariable Long id, @Valid @RequestPart("annonce") Saisie saisie,
			@RequestPart(value = "fiche", required = false) MultipartFile fiche,
			@RequestParam(defaultValue = "false") boolean retirerFiche) {
		return service.modifier(id, saisie, fiche, retirerFiche);
	}

	@GetMapping("/{id}/fiche")
	public ResponseEntity<byte[]> telechargerFiche(@PathVariable Long id,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		var fiche = service.telechargerFiche(id, utilisateur.role());
		String disposition = ContentDisposition.attachment().filename(fiche.nom(), StandardCharsets.UTF_8).build().toString();
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).cacheControl(CacheControl.noStore())
			.header(HttpHeaders.CONTENT_DISPOSITION, disposition).body(fiche.fichier());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void retirer(@PathVariable Long id) {
		service.retirer(id);
	}
}
