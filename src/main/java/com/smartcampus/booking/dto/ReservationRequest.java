package com.smartcampus.booking.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param debut instant de début, ISO-8601 en UTC
 * @param fin   instant de fin (exclu), ISO-8601 en UTC
 */
public record ReservationRequest(
		@NotNull(message = "L'espace est obligatoire.") Long espaceId,

		@NotNull(message = "Le début est obligatoire.") Instant debut,

		@NotNull(message = "La fin est obligatoire.") Instant fin,

		@NotBlank(message = "Le motif est obligatoire.")
		@Size(max = 200, message = "Le motif ne dépasse pas 200 caractères.") String motif) {
}
