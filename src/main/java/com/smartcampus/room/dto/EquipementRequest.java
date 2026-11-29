package com.smartcampus.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EquipementRequest(
		@NotBlank(message = "Le code est obligatoire.")
		@Size(max = 40, message = "Le code ne dépasse pas 40 caractères.")
		@Pattern(regexp = "[A-Za-z0-9_]*", message = "Le code ne contient que des lettres, des chiffres et « _ ».")
		String code,

		@NotBlank(message = "Le libellé est obligatoire.")
		@Size(max = 80, message = "Le libellé ne dépasse pas 80 caractères.") String libelle) {
}
