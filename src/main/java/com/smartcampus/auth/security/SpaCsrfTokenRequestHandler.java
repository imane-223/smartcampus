package com.smartcampus.auth.security;

import java.util.function.Supplier;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Le client envoie le jeton du cookie en en-tête. Les attributs serveur restent masqués. */
public final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

	private final CsrfTokenRequestHandler enTete = new CsrfTokenRequestAttributeHandler();
	private final CsrfTokenRequestHandler masque = new XorCsrfTokenRequestAttributeHandler();

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> token) {
		masque.handle(request, response, token);
		token.get();
	}

	@Override
	public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
		return (StringUtils.hasText(request.getHeader(token.getHeaderName())) ? enTete : masque)
			.resolveCsrfTokenValue(request, token);
	}
}
