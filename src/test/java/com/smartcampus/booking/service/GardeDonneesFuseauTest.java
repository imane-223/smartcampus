package com.smartcampus.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.smartcampus.booking.service.DonneesFuseauProperties.Mode;

class GardeDonneesFuseauTest {

	private static final ZoneId CASABLANCA = ZoneId.of("Africa/Casablanca");

	/** Le cas réel : JDK en 2026b alors que le retour du Maroc à GMT est entré dans tzdata 2026c. */
	@Test
	void desDonneesAnterieuresALaVersionExigeeEmpechentLeDemarrage() {
		assertThatThrownBy(() -> GardeDonneesFuseau.verifier("2026b", "2026c", Mode.REFUSER, CASABLANCA))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("2026b")
			.hasMessageContaining("2026c")
			.hasMessageContaining("Africa/Casablanca")
			.hasMessageContaining("Démarrage refusé");
		assertThatThrownBy(() -> GardeDonneesFuseau.verifier("2025z", "2026a", Mode.REFUSER, CASABLANCA))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void desDonneesAJourOuPlusRecentesSontAcceptees() {
		for (String version : new String[] { "2026c", "2026e", "2027a", "2026za" }) {
			assertThatCode(() -> GardeDonneesFuseau.verifier(version, "2026c", Mode.REFUSER, CASABLANCA))
				.as(version)
				.doesNotThrowAnyException();
		}
	}

	@Test
	void enModeAlerterDesDonneesPerimeesNEmpechentPasLeDemarrage() {
		assertThatCode(() -> GardeDonneesFuseau.verifier("2026b", "2026c", Mode.ALERTER, CASABLANCA))
			.doesNotThrowAnyException();
	}

	@Test
	void lesVersionsSeComparentParAnneePuisParLettre() {
		assertThat(GardeDonneesFuseau.comparer("2026b", "2026c")).isNegative();
		assertThat(GardeDonneesFuseau.comparer("2026c", "2026c")).isZero();
		assertThat(GardeDonneesFuseau.comparer("2026e", "2026c")).isPositive();
		assertThat(GardeDonneesFuseau.comparer("2025z", "2026a")).isNegative();
		assertThat(GardeDonneesFuseau.comparer("2026za", "2026z")).isPositive();
	}

	@Test
	void uneExigenceMalEcriteEstRefusee() {
		assertThatThrownBy(() -> new DonneesFuseauProperties("derniere", Mode.REFUSER))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new DonneesFuseauProperties("2026c", null))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
