package com.smartcampus.common;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Corps unique de toutes les réponses d'erreur de l'API (voir docs/conventions.md, section 5).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(int status, String code, String message, String path, Instant timestamp,
		List<FieldErrorDetail> fieldErrors, Instant retryAt) {

	public record FieldErrorDetail(String field, String message) {
	}

}
