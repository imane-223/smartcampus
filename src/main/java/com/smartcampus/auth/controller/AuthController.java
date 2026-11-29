package com.smartcampus.auth.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.dto.LoginRequest;
import com.smartcampus.auth.dto.GestionComptes.MotDePasseRequest;
import com.smartcampus.auth.dto.UtilisateurResponse;
import com.smartcampus.auth.security.SessionLogin;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.auth.service.GestionComptesService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * POST /api/auth/logout n'apparaît pas ici : il est traité par le filtre de déconnexion de
 * Spring Security (voir SecurityConfig).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final GestionComptesService comptes;

	private final SessionLogin sessionLogin;

	public AuthController(AuthService authService, SessionLogin sessionLogin, GestionComptesService comptes) {
		this.authService = authService;
		this.sessionLogin = sessionLogin;
		this.comptes = comptes;
	}

	@PostMapping("/login")
	public UtilisateurResponse login(@Valid @RequestBody LoginRequest requete, HttpServletRequest request,
			HttpServletResponse response) {
		UtilisateurConnecte utilisateur = authService.authentifier(requete.courriel(), requete.motDePasse());
		sessionLogin.ouvrir(utilisateur, request, response);
		return authService.profil(utilisateur.id());
	}

	@GetMapping("/me")
	public UtilisateurResponse me(@AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		return authService.profil(utilisateur.id());
	}

	@PostMapping("/mot-de-passe")
	public UtilisateurResponse changerMotDePasse(@Valid @RequestBody MotDePasseRequest saisie,
			@AuthenticationPrincipal UtilisateurConnecte utilisateur, HttpServletRequest request,
			HttpServletResponse response) {
		UtilisateurConnecte compte = comptes.changerMotDePasse(utilisateur, saisie.actuel(), saisie.nouveau());
		sessionLogin.ouvrir(compte, request, response);
		return authService.profil(compte.id());
	}

	/**
	 * Dépose le cookie XSRF-TOKEN. Le client relit ce cookie et renvoie sa valeur dans l'en-tête
	 * X-XSRF-TOKEN de chaque requête modifiante. Le jeton n'est pas répété dans le corps :
	 * la forme rendue côté serveur est masquée et ne serait pas acceptée telle quelle en en-tête.
	 */
	@GetMapping("/csrf")
	public ResponseEntity<Void> csrf(CsrfToken token) {
		token.getToken();
		return ResponseEntity.noContent().build();
	}

}
