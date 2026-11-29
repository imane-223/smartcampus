package com.smartcampus.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.model.Utilisateur.Profil;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.audit.JournalAudit;

/**
 * L'égalisation du temps de réponse ne se mesure pas de façon fiable au chronomètre :
 * on vérifie sa cause, à savoir qu'une comparaison BCrypt a lieu dans tous les cas.
 */
class AuthServiceTest {

	private static final Instant T0 = Instant.parse("2026-11-16T09:00:00Z");

	private static final String HACHAGE_FACTICE = "$2a$10$factice";

	private final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);

	private final PasswordEncoder encoder = mock(PasswordEncoder.class);

	private AuthService service;

	@BeforeEach
	void preparer() {
		when(encoder.encode(anyString())).thenReturn(HACHAGE_FACTICE);
		service = new AuthService(utilisateurs, encoder, mock(JournalAudit.class),
				new AuthProperties(5, 3, Duration.ofMinutes(15)), Clock.fixed(T0, ZoneOffset.UTC));
	}

	@Test
	void unCompteInconnuDeclencheQuandMemeUneComparaisonBCrypt() {
		when(utilisateurs.findByCourrielPourMiseAJour("inconnu@usms.ma")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.authentifier("inconnu@usms.ma", "secret"))
			.isInstanceOf(ApiException.class)
			.extracting(e -> ((ApiException) e).getCode())
			.isEqualTo("IDENTIFIANTS_INVALIDES");

		verify(encoder, times(1)).matches("secret", HACHAGE_FACTICE);
	}

	@Test
	void unCompteConnuDeclencheExactementUneComparaisonBCrypt() {
		Utilisateur etudiant = new Utilisateur(new Profil("salma@usms.ma", "Salma", "Bennani", Role.ETUDIANT,
				"E1", null, null, null, null, null, null), "$2a$10$reel", false, T0);
		when(utilisateurs.findByCourrielPourMiseAJour("salma@usms.ma")).thenReturn(Optional.of(etudiant));
		when(encoder.matches("mauvais", "$2a$10$reel")).thenReturn(false);

		assertThatThrownBy(() -> service.authentifier("salma@usms.ma", "mauvais"))
			.isInstanceOf(ApiException.class);

		verify(encoder, times(1)).matches(any(), anyString());
		assertThat(etudiant.getTentativesEchouees()).isEqualTo(1);
	}

	@Test
	void unMotDePasseTropLongPourBCryptEstRefuseSansErreurEtAvecUneComparaison() {
		Utilisateur etudiant = new Utilisateur(new Profil("salma@usms.ma", "Salma", "Bennani", Role.ETUDIANT,
				"E1", null, null, null, null, null, null), "$2a$10$reel", false, T0);
		when(utilisateurs.findByCourrielPourMiseAJour("salma@usms.ma")).thenReturn(Optional.of(etudiant));

		assertThatThrownBy(() -> service.authentifier("salma@usms.ma", "x".repeat(73)))
			.isInstanceOf(ApiException.class)
			.extracting(e -> ((ApiException) e).getCode())
			.isEqualTo("IDENTIFIANTS_INVALIDES");

		verify(encoder, times(1)).matches(any(), eq(HACHAGE_FACTICE));
	}

	@Test
	void laDureeEstRelativeEtArrondieALaMinuteSuperieure() {
		assertThat(AuthService.dureeRelative(Duration.ofMinutes(15))).isEqualTo("dans 15 minutes");
		assertThat(AuthService.dureeRelative(Duration.ofSeconds(61))).isEqualTo("dans 2 minutes");
		assertThat(AuthService.dureeRelative(Duration.ofSeconds(60))).isEqualTo("dans 1 minute");
		assertThat(AuthService.dureeRelative(Duration.ofSeconds(20))).isEqualTo("dans moins d'une minute");
	}

}
