package com.smartcampus.booking.dto;

import java.time.Instant;
import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

public record BlocageRequest(
		@NotNull(message = "L'espace est obligatoire.") Long espaceId,

		@NotNull(message = "Le début est obligatoire.") Instant debut,

		@NotNull(message = "La fin est obligatoire.") Instant fin,

		@NotBlank(message = "Le motif est obligatoire.")
		@Size(max = 200, message = "Le motif ne dépasse pas 200 caractères.") String motif,

		@Size(max = 2000) Set<@NotNull @Positive Long> reservationsConfirmees) {
}
