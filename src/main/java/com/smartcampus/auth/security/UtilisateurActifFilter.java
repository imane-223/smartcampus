package com.smartcampus.auth.security;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.smartcampus.auth.repository.UtilisateurRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Invalide une session dès que le compte ou ses droits ont changé. */
public final class UtilisateurActifFilter extends OncePerRequestFilter {

	private final UtilisateurRepository utilisateurs;

	public UtilisateurActifFilter(UtilisateurRepository utilisateurs) {
		this.utilisateurs = utilisateurs;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
		if (authentification != null && authentification.isAuthenticated()
				&& authentification.getPrincipal() instanceof UtilisateurConnecte utilisateur
				&& !utilisateurs.existsByIdAndActifTrueAndVersionSession(utilisateur.id(), utilisateur.versionSession())) {
			SecurityContextHolder.clearContext();
			HttpSession session = request.getSession(false);
			if (session != null) {
				try {
					session.invalidate();
				}
				catch (IllegalStateException ignored) {
					// Une autre requête a déjà invalidé cette session.
				}
			}
		}
		chain.doFilter(request, response);
	}

}
