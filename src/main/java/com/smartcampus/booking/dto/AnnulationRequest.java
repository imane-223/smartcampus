package com.smartcampus.booking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnnulationRequest(
		@NotBlank(message = "Indiquez le motif de l'annulation.")
		@Size(max = 200, message = "Le motif ne doit pas dépasser 200 caractères.") String motif) {
}
