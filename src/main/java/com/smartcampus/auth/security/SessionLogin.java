package com.smartcampus.auth.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Ouvre la session d'un utilisateur dont les identifiants viennent d'être vérifiés.
 * Comme le login est un contrôleur et non un filtre Spring Security, rien de ceci n'est
 * fait pour nous : il faut l'enchaîner explicitement.
 */
@Component
public class SessionLogin {

	private final SecurityContextRepository securityContextRepository;

	private final SessionAuthenticationStrategy sessionAuthenticationStrategy;

	private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

	public SessionLogin(SecurityContextRepository securityContextRepository,
			SessionAuthenticationStrategy sessionAuthenticationStrategy) {
		this.securityContextRepository = securityContextRepository;
		this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
	}

	public void ouvrir(UtilisateurConnecte utilisateur, HttpServletRequest request, HttpServletResponse response) {
		Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(utilisateur, null,
				utilisateur.autorites());

		// 1. Nouvel identifiant de session (anti-fixation) et renouvellement du jeton CSRF.
		sessionAuthenticationStrategy.onAuthentication(authentication, request, response);

		// 2. Sauvegarde explicite du contexte : sans elle, la requête suivante serait anonyme.
		SecurityContext context = holder.createEmptyContext();
		context.setAuthentication(authentication);
		holder.setContext(context);
		securityContextRepository.saveContext(context, request, response);

		// 3. Le nouveau jeton CSRF est différé : on le matérialise pour que son cookie parte
		// dans cette réponse et que le client puisse enchaîner sans appel supplémentaire.
		if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
			token.getToken();
		}
	}

}
