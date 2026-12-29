package com.smartcampus.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.smartcampus.common.ApiError.FieldErrorDetail;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Point unique de mise en forme des erreurs. Les erreurs de la chaîne de sécurité
 * (401, 403, CSRF) y sont aussi routées, pour que le client ne voie qu'un seul format.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final Clock clock;

	public GlobalExceptionHandler(Clock clock) {
		this.clock = clock;
	}

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiError> apiException(ApiException ex, HttpServletRequest request) {
		Instant maintenant = clock.instant();
		ResponseEntity.BodyBuilder reponse = ResponseEntity.status(ex.getStatus());
		if (ex.getRetryAt() != null) {
			long secondes = Math.max(1, Duration.between(maintenant, ex.getRetryAt()).toSeconds());
			reponse.header(HttpHeaders.RETRY_AFTER, Long.toString(secondes));
		}
		return reponse.body(new ApiError(ex.getStatus().value(), ex.getCode(), ex.getMessage(),
				request.getRequestURI(), maintenant, null, ex.getRetryAt()));
	}

	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<ApiError> nonAuthentifie(AuthenticationException ex, HttpServletRequest request) {
		return reponse(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Authentification requise.",
				request.getRequestURI());
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiError> accesRefuse(AccessDeniedException ex, HttpServletRequest request) {
		if (ex instanceof CsrfException) {
			return reponse(HttpStatus.FORBIDDEN, "JETON_CSRF_INVALIDE",
					"Jeton de sécurité absent ou expiré. Rechargez la page et réessayez.", request.getRequestURI());
		}
		return reponse(HttpStatus.FORBIDDEN, "ACCES_REFUSE", "Vous n'avez pas le droit d'effectuer cette action.",
				request.getRequestURI());
	}

	/**
	 * Filet de sécurité : une contrainte de la base a refusé l'écriture alors que la vérification
	 * applicative était passée (deux requêtes simultanées, typiquement).
	 */
	@ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
	ResponseEntity<ApiError> contrainteViolee(org.springframework.dao.DataIntegrityViolationException ex,
			HttpServletRequest request) {
		log.warn("Contrainte de base violée sur {} {}", request.getMethod(), request.getRequestURI());
		return reponse(HttpStatus.CONFLICT, "CONFLIT",
				"L'opération entre en conflit avec des données existantes.", request.getRequestURI());
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> erreurInattendue(Exception ex, HttpServletRequest request) {
		log.error("Erreur inattendue sur {} {}", request.getMethod(), request.getRequestURI(), ex);
		return reponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE",
				"Une erreur inattendue est survenue. Réessayez plus tard.", request.getRequestURI());
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorDetail> champs = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(e -> new FieldErrorDetail(e.getField(), e.getDefaultMessage()))
			.toList();
		ApiError corps = new ApiError(HttpStatus.BAD_REQUEST.value(), "VALIDATION",
				"Certains champs sont invalides.", chemin(request), clock.instant(), champs, null);
		return ResponseEntity.badRequest().body(corps);
	}

	/** Toutes les autres erreurs Spring MVC (corps illisible, méthode non supportée, 404...). */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		int statut = statusCode.value();
		if (statut >= 500) {
			log.error("Erreur {} sur {}", statut, chemin(request), ex);
		}
		ApiError corps = new ApiError(statut, codePour(statut), messagePour(statut), chemin(request),
				clock.instant(), null, null);
		return ResponseEntity.status(statusCode).headers(headers).body(corps);
	}

	private ResponseEntity<ApiError> reponse(HttpStatus statut, String code, String message, String chemin) {
		return ResponseEntity.status(statut)
			.body(new ApiError(statut.value(), code, message, chemin, clock.instant(), null, null));
	}

	private static String chemin(WebRequest request) {
		return request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : "";
	}

	private static String codePour(int statut) {
		return switch (statut) {
			case 404 -> "INTROUVABLE";
			case 405 -> "METHODE_NON_AUTORISEE";
			case 413 -> "FICHIER_TROP_VOLUMINEUX";
			case 406, 415 -> "FORMAT_NON_SUPPORTE";
			default -> statut >= 500 ? "ERREUR_INTERNE" : "REQUETE_INVALIDE";
		};
	}

	private static String messagePour(int statut) {
		return switch (statut) {
			case 404 -> "Ressource introuvable.";
			case 405 -> "Méthode HTTP non autorisée sur cette ressource.";
			case 413 -> "Le fichier dépasse la taille maximale autorisée de 5 Mo.";
			case 406, 415 -> "Format de contenu non supporté.";
			default -> statut >= 500 ? "Une erreur inattendue est survenue. Réessayez plus tard."
					: "La requête est invalide.";
		};
	}

}
