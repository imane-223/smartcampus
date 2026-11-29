package com.smartcampus.room.service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.common.ApiException;
import com.smartcampus.room.dto.CatalogueEspaces.BatimentRequest;
import com.smartcampus.room.dto.CatalogueEspaces.BatimentResponse;
import com.smartcampus.room.dto.CatalogueEspaces.CategorieRequest;
import com.smartcampus.room.dto.CatalogueEspaces.CategorieResponse;
import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.CategorieEspace;
import com.smartcampus.room.repository.BatimentRepository;
import com.smartcampus.room.repository.CategorieEspaceRepository;
import com.smartcampus.room.repository.EspaceRepository;

@Service
public class CatalogueEspaceService {

	private final CategorieEspaceRepository categories;
	private final BatimentRepository batiments;
	private final EspaceRepository espaces;

	public CatalogueEspaceService(CategorieEspaceRepository categories, BatimentRepository batiments,
			EspaceRepository espaces) {
		this.categories = categories;
		this.batiments = batiments;
		this.espaces = espaces;
	}

	@Transactional(readOnly = true)
	public List<CategorieResponse> categories() {
		return categories.findAllByOrderByNomAsc().stream().map(CategorieResponse::depuis).toList();
	}

	@Transactional(readOnly = true)
	public List<BatimentResponse> batiments() {
		return batiments.findAllByOrderByNomAsc().stream().map(BatimentResponse::depuis).toList();
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public CategorieResponse enregistrerCategorie(Long id, CategorieRequest saisie) {
		String code = saisie.code().toUpperCase(Locale.ROOT);
		String nom = saisie.nom().strip();
		if (categories.findByCode(code).filter(c -> !Objects.equals(c.getId(), id)).isPresent()
				|| categories.findByNomIgnoreCase(nom).filter(c -> !Objects.equals(c.getId(), id)).isPresent()) {
			throw ApiException.conflit("CATEGORIE_DEJA_UTILISEE", "Ce code ou ce nom de catégorie existe déjà.");
		}
		CategorieEspace categorie = id == null ? new CategorieEspace(code, nom) : categorie(id);
		categorie.modifier(code, nom);
		return CategorieResponse.depuis(categories.save(categorie));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public BatimentResponse enregistrerBatiment(Long id, BatimentRequest saisie) {
		String nom = saisie.nom().strip();
		if (batiments.findByNomIgnoreCase(nom).filter(b -> !Objects.equals(b.getId(), id)).isPresent()) {
			throw ApiException.conflit("BATIMENT_DEJA_UTILISE", "Ce nom de bâtiment existe déjà.");
		}
		Batiment batiment = id == null ? new Batiment(nom) : batiment(id);
		batiment.renommer(nom);
		return BatimentResponse.depuis(batiments.save(batiment));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public void supprimerCategorie(Long id) {
		CategorieEspace categorie = categorie(id);
		if (espaces.existsByCategorieId(id)) {
			throw ApiException.conflit("CATEGORIE_UTILISEE", "Réaffectez les espaces liés avant de supprimer cette catégorie.");
		}
		categories.delete(categorie);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public void supprimerBatiment(Long id) {
		Batiment batiment = batiment(id);
		if (espaces.existsByBatimentId(id)) {
			throw ApiException.conflit("BATIMENT_UTILISE", "Réaffectez les espaces liés avant de supprimer ce bâtiment.");
		}
		batiments.delete(batiment);
	}

	CategorieEspace categorie(Long id) {
		return categories.findById(id).orElseThrow(() -> ApiException.introuvable("Catégorie introuvable."));
	}

	CategorieEspace categorie(String code) {
		return categories.findByCode(code.strip().toUpperCase(Locale.ROOT))
			.orElseThrow(() -> ApiException.regleMetier("CATEGORIE_INCONNUE", "Choisissez une catégorie du catalogue."));
	}

	boolean contientCategorie(String code) {
		return categories.existsByCode(code.strip().toUpperCase(Locale.ROOT));
	}

	Batiment batiment(Long id) {
		return batiments.findById(id).orElseThrow(() -> ApiException.introuvable("Bâtiment introuvable."));
	}

	Batiment batiment(String nom) {
		return batiments.findByNomIgnoreCase(nom.strip())
			.orElseThrow(() -> ApiException.regleMetier("BATIMENT_INCONNU", "Choisissez un bâtiment du catalogue."));
	}
}
