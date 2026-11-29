package com.smartcampus.common;

import java.time.Instant;

import org.springframework.http.HttpStatus;

/**
 * Erreur métier destinée au client : un statut HTTP, un code stable et un message en français.
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final String code;

	private final Instant retryAt;

	public ApiException(HttpStatus status, String code, String message) {
		this(status, code, message, null);
	}

	public ApiException(HttpStatus status, String code, String message, Instant retryAt) {
		super(message);
		this.status = status;
		this.code = code;
		this.retryAt = retryAt;
	}

	public static ApiException requeteInvalide(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "REQUETE_INVALIDE", message);
	}

	public static ApiException introuvable(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, "INTROUVABLE", message);
	}

	public static ApiException conflit(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}

	public static ApiException regleMetier(String code, String message) {
		return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
	}

	public static ApiException accesRefuse(String message) {
		return new ApiException(HttpStatus.FORBIDDEN, "ACCES_REFUSE", message);
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	/** Instant à partir duquel une nouvelle tentative peut réussir, ou {@code null}. */
	public Instant getRetryAt() {
		return retryAt;
	}

}
