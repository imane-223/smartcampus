package com.smartcampus.room.dto;

import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.CategorieEspace;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CatalogueEspaces {

	private CatalogueEspaces() {
	}

	public record CategorieRequest(
			@NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*") String code,
			@NotBlank @Size(max = 100) String nom) {
	}

	public record BatimentRequest(@NotBlank @Size(max = 60) String nom) {
	}

	public record CategorieResponse(Long id, String code, String nom) {
		public static CategorieResponse depuis(CategorieEspace categorie) {
			return new CategorieResponse(categorie.getId(), categorie.getCode(), categorie.getNom());
		}
	}

	public record BatimentResponse(Long id, String nom) {
		public static BatimentResponse depuis(Batiment batiment) {
			return new BatimentResponse(batiment.getId(), batiment.getNom());
		}
	}
}
