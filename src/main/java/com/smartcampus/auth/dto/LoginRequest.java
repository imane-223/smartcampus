package com.smartcampus.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank(message = "Le courriel est obligatoire.")
		@Size(max = 254, message = "Le courriel est trop long.") String courriel,

		@NotBlank(message = "Le mot de passe est obligatoire.")
		@Size(max = 200, message = "Le mot de passe est trop long.") String motDePasse) {

	/** Ne jamais laisser le mot de passe partir dans un log. */
	@Override
	public String toString() {
		return "LoginRequest[courriel=" + courriel + ", motDePasse=***]";
	}

}
