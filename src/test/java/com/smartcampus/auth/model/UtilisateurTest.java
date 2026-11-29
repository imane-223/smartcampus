package com.smartcampus.auth.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class UtilisateurTest {

	private static final Instant T0 = Instant.parse("2026-11-16T09:00:00Z");

	private static final Duration QUINZE_MINUTES = Duration.ofMinutes(15);

	@Test
	void chaqueRoleUtiliseLeMemeDomaineInstitutionnel() {
		assertThat(Role.courrielInstitutionnel("a@usms.ma")).isTrue();
		assertThat(Role.courrielInstitutionnel("a@usms.ac.ma")).isFalse();
		assertThat(Role.courrielInstitutionnel("a@ensakh.ma")).isFalse();
		assertThat(Role.courrielInstitutionnel("@usms.ma")).isFalse();
		assertThat(Role.courrielInstitutionnel("a@b@usms.ma")).isFalse();
	}

	@Test
	void unCompteRefuseUnDomaineExterne() {
		assertThatThrownBy(() -> etudiant("salma@usms.ac.ma")).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("@usms.ma");
	}

	@Test
	void leCourrielEstNormaliseEnMinuscules() {
		Utilisateur etudiant = etudiant("  Salma.Bennani@USMS.ma ");
		assertThat(etudiant.getCourriel()).isEqualTo("salma.bennani@usms.ma");
		assertThat(etudiant.role()).isEqualTo(Role.ETUDIANT);
	}

	@Test
	void leCinquiemeEchecVerrouilleLeCompte() {
		Utilisateur etudiant = etudiant("salma@usms.ma");

		for (int i = 1; i <= 4; i++) {
			assertThat(etudiant.enregistrerEchec(T0, 5, QUINZE_MINUTES)).isEqualTo(i);
			assertThat(etudiant.estVerrouille(T0)).isFalse();
		}
		assertThat(etudiant.enregistrerEchec(T0, 5, QUINZE_MINUTES)).isEqualTo(5);

		assertThat(etudiant.estVerrouille(T0)).isTrue();
		assertThat(etudiant.getVerrouilleJusquA()).isEqualTo(T0.plus(QUINZE_MINUTES));
		assertThat(etudiant.estVerrouille(T0.plus(QUINZE_MINUTES))).isFalse();
	}

	@Test
	void unEchecPendantLeVerrouillageNeLeProlongePas() {
		Utilisateur etudiant = etudiant("salma@usms.ma");
		for (int i = 0; i < 5; i++) {
			etudiant.enregistrerEchec(T0, 5, QUINZE_MINUTES);
		}

		etudiant.enregistrerEchec(T0.plusSeconds(600), 5, QUINZE_MINUTES);

		assertThat(etudiant.getTentativesEchouees()).isEqualTo(5);
		assertThat(etudiant.getVerrouilleJusquA()).isEqualTo(T0.plus(QUINZE_MINUTES));
	}

	@Test
	void apresUnVerrouillageEchuLeCompteurRepartDeZero() {
		Utilisateur etudiant = etudiant("salma@usms.ma");
		for (int i = 0; i < 5; i++) {
			etudiant.enregistrerEchec(T0, 5, QUINZE_MINUTES);
		}
		Instant plusTard = T0.plus(QUINZE_MINUTES).plusSeconds(1);

		assertThat(etudiant.enregistrerEchec(plusTard, 5, QUINZE_MINUTES)).isEqualTo(1);
		assertThat(etudiant.estVerrouille(plusTard)).isFalse();
	}

	private static Utilisateur etudiant(String courriel) {
		return new Utilisateur(new Utilisateur.Profil(courriel, "Salma", "Bennani", Role.ETUDIANT,
				"E1", null, null, null, null, null, null), "h", false, T0);
	}
}
