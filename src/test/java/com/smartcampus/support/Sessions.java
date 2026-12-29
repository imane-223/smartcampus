package com.smartcampus.support;

import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.security.UtilisateurConnecte;

/**
 * Session déjà authentifiée, telle que la connexion la laisse : le contexte de sécurité est
 * rangé dans la session HTTP sous la clé que lit le vrai HttpSessionSecurityContextRepository.
 * Évite de repasser par /api/auth/login (et son BCrypt) dans chaque test des autres modules.
 */
public final class Sessions {

	private Sessions() {
	}

	public static MockHttpSession de(Utilisateur utilisateur) {
		UtilisateurConnecte principal = UtilisateurConnecte.depuis(utilisateur);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(
						UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.autorites())));
		return session;
	}

}
