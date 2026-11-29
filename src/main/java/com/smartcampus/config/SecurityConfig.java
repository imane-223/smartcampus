package com.smartcampus.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.smartcampus.auth.security.ApiSecurityErrorHandler;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.auth.security.UtilisateurActifFilter;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.security.SpaCsrfTokenRequestHandler;

import jakarta.servlet.DispatcherType;

/**
 * Session serveur + cookie, pas de JWT : le frontend est servi en même origine,
 * la session est plus simple et révocable.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	/** Cookie XSRF-TOKEN lisible par JavaScript : c'est le principe du double envoi pour une SPA. */
	@Bean
	CsrfTokenRepository csrfTokenRepository() {
		CookieCsrfTokenRepository depot = CookieCsrfTokenRepository.withHttpOnlyFalse();
		depot.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
		return depot;
	}

	/**
	 * Ce que Spring Security ferait dans son propre filtre de login, appliqué ici par
	 * {@code SessionLogin} : changer l'identifiant de session, puis renouveler le jeton CSRF.
	 */
	@Bean
	SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
		CsrfAuthenticationStrategy csrf = new CsrfAuthenticationStrategy(csrfTokenRepository);
		csrf.setRequestHandler(new SpaCsrfTokenRequestHandler());
		return new CompositeSessionAuthenticationStrategy(List.of(new ChangeSessionIdAuthenticationStrategy(),
				csrf));
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository securityContextRepository,
			CsrfTokenRepository csrfTokenRepository, ApiSecurityErrorHandler erreurs,
			UtilisateurRepository utilisateurs) throws Exception {
		http.authorizeHttpRequests(auth -> auth
			// Sans cela, le rendu d'une erreur (dispatch ERROR) serait lui-même refusé.
			.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
			.requestMatchers("/api/auth/login", "/api/auth/csrf").permitAll()
			.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
			.requestMatchers("/api/auth/me", "/api/auth/mot-de-passe", "/api/reservations/regles").authenticated()
			.anyRequest().access((authentication, context) ->
					new AuthorizationDecision(authentication.get().getPrincipal() instanceof UtilisateurConnecte u
							&& !u.changerMotDePasse())));

		http.csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository)
			.csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()));

		http.securityContext(context -> context.securityContextRepository(securityContextRepository)
			.requireExplicitSave(true));

		// Revalider le compte avant toute décision d'autorisation.
		http.addFilterAfter(new UtilisateurActifFilter(utilisateurs), SecurityContextHolderFilter.class);

		http.exceptionHandling(ex -> ex.authenticationEntryPoint(erreurs).accessDeniedHandler(erreurs));

		http.logout(logout -> logout.logoutUrl("/api/auth/logout")
			.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
			.invalidateHttpSession(true)
			.deleteCookies("JSESSIONID"));

		http.formLogin(AbstractHttpConfigurer::disable);
		http.httpBasic(AbstractHttpConfigurer::disable);
		http.requestCache(AbstractHttpConfigurer::disable);

		return http.build();
	}

}
