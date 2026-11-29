package com.smartcampus.support;

import java.util.ArrayList;
import java.util.List;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

import jakarta.servlet.http.Cookie;

/**
 * Jeton CSRF pour les tests, par le vrai mécanisme de l'application : cookie XSRF-TOKEN
 * et en-tête X-XSRF-TOKEN de même valeur.
 * <p>
 * On n'utilise volontairement pas {@code SecurityMockMvcRequestPostProcessors.csrf()} : il
 * remplace, pour tout le contexte, le dépôt de jetons du filtre par un dépôt en session, et
 * les tests ne passeraient plus par le CookieCsrfTokenRepository réellement configuré.
 */
public final class Csrf {

	public static final String COOKIE = "XSRF-TOKEN";

	public static final String EN_TETE = "X-XSRF-TOKEN";

	private static final String JETON = "jeton-csrf-de-test";

	private Csrf() {
	}

	public static RequestPostProcessor jetonCsrf() {
		return request -> {
			List<Cookie> cookies = new ArrayList<>();
			if (request.getCookies() != null) {
				cookies.addAll(List.of(request.getCookies()));
			}
			cookies.add(new Cookie(COOKIE, JETON));
			request.setCookies(cookies.toArray(Cookie[]::new));
			request.addHeader(EN_TETE, JETON);
			return request;
		};
	}

}
