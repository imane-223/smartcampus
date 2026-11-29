package com.smartcampus.room.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.room.dto.CatalogueEspaces.BatimentRequest;
import com.smartcampus.room.dto.CatalogueEspaces.BatimentResponse;
import com.smartcampus.room.dto.CatalogueEspaces.CategorieRequest;
import com.smartcampus.room.dto.CatalogueEspaces.CategorieResponse;
import com.smartcampus.room.service.CatalogueEspaceService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CatalogueEspaceController {

	private final CatalogueEspaceService catalogue;

	public CatalogueEspaceController(CatalogueEspaceService catalogue) {
		this.catalogue = catalogue;
	}

	@GetMapping("/categories-espaces")
	public List<CategorieResponse> categories() {
		return catalogue.categories();
	}

	@PostMapping("/categories-espaces")
	@ResponseStatus(HttpStatus.CREATED)
	public CategorieResponse creerCategorie(@Valid @RequestBody CategorieRequest saisie) {
		return catalogue.enregistrerCategorie(null, saisie);
	}

	@PutMapping("/categories-espaces/{id}")
	public CategorieResponse modifierCategorie(@PathVariable Long id, @Valid @RequestBody CategorieRequest saisie) {
		return catalogue.enregistrerCategorie(id, saisie);
	}

	@DeleteMapping("/categories-espaces/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void supprimerCategorie(@PathVariable Long id) {
		catalogue.supprimerCategorie(id);
	}

	@GetMapping("/batiments")
	public List<BatimentResponse> batiments() {
		return catalogue.batiments();
	}

	@PostMapping("/batiments")
	@ResponseStatus(HttpStatus.CREATED)
	public BatimentResponse creerBatiment(@Valid @RequestBody BatimentRequest saisie) {
		return catalogue.enregistrerBatiment(null, saisie);
	}

	@PutMapping("/batiments/{id}")
	public BatimentResponse modifierBatiment(@PathVariable Long id, @Valid @RequestBody BatimentRequest saisie) {
		return catalogue.enregistrerBatiment(id, saisie);
	}

	@DeleteMapping("/batiments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void supprimerBatiment(@PathVariable Long id) {
		catalogue.supprimerBatiment(id);
	}
}
