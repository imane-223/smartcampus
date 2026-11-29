package com.smartcampus.room.dto;

import java.util.Set;

import com.smartcampus.room.model.StatutEspace;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Création ou remplacement complet d'un espace.
 *
 * @param actif         {@code null} vaut vrai
 * @param equipementIds {@code null} vaut aucun équipement
 */
public record EspaceRequest(
		@NotBlank(message = "Le code est obligatoire.")
		@Size(max = 20, message = "Le code ne dépasse pas 20 caractères.")
		@Pattern(regexp = "[A-Za-z0-9-]*", message = "Le code ne contient que des lettres, des chiffres et « - ».")
		String code,

		@NotBlank(message = "Le libellé est obligatoire.")
		@Size(max = 120, message = "Le libellé ne dépasse pas 120 caractères.") String libelle,

		@Positive Long categorieId,
		@Size(max = 40) String type,

		@NotNull(message = "La capacité est obligatoire.")
		@Min(value = 1, message = "La capacité est d'au moins 1 place.")
		@Max(value = 5000, message = "La capacité ne dépasse pas 5000 places.") Integer capacite,

		@Positive Long batimentId,
		@Size(max = 60, message = "Le bâtiment ne dépasse pas 60 caractères.") String batiment,

		@NotNull(message = "L'étage est obligatoire.")
		@Min(value = -5, message = "L'étage est compris entre -5 et 50.")
		@Max(value = 50, message = "L'étage est compris entre -5 et 50.") Integer etage,

		StatutEspace statut,
		Boolean actif,

		@Size(max = 100) Set<@NotNull @Positive Long> equipementIds) {

	public StatutEspace statutPour(StatutEspace actuel) {
		if (statut != null) {
			return statut;
		}
		return actif == null ? actuel : actif ? StatutEspace.ACTIF : StatutEspace.ARCHIVE;
	}
}
