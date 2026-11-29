package com.smartcampus.booking.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.smartcampus.booking.service.ReservationProperties.DureeMax;

/** Une configuration incohérente doit empêcher le démarrage, pas produire des règles absurdes. */
class ReservationPropertiesTest {

	private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

	private static final DureeMax DUREE_MAX = new DureeMax(Duration.ofHours(2), Duration.ofHours(4),
			Duration.ofHours(4));

	private static final Set<DayOfWeek> JOURS = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);

	@Test
	void uneConfigurationCoherenteEstAcceptee() {
		assertThatCode(() -> proprietes(Duration.ofMinutes(30), Duration.ofMinutes(15), DUREE_MAX, Duration.ofDays(30),
				LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS))
			.doesNotThrowAnyException();
	}

	@Test
	void uneProprieteManquanteEstRefusee() {
		refusee("fuseau", () -> new ReservationProperties(null, Duration.ofMinutes(30), Duration.ofMinutes(15),
				DUREE_MAX, Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS, Duration.ZERO, Duration.ZERO));
		refusee("duree-min", () -> proprietes(null, Duration.ofMinutes(15), DUREE_MAX, Duration.ofDays(30),
				LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
		refusee("duree-max", () -> proprietes(Duration.ofMinutes(30), Duration.ofMinutes(15), null,
				Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
		refusee("duree-max.enseignant",
				() -> proprietes(Duration.ofMinutes(30), Duration.ofMinutes(15),
						new DureeMax(Duration.ofHours(2), null, Duration.ofHours(4)), Duration.ofDays(30),
						LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
		refusee("jours-ouverts", () -> proprietes(Duration.ofMinutes(30), Duration.ofMinutes(15), DUREE_MAX,
				Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), Set.of()));
	}

	@Test
	void uneGranulariteQuiNeDivisePasLaJourneeEstRefusee() {
		refusee("granularite", () -> proprietes(Duration.ofMinutes(28), Duration.ofMinutes(7), DUREE_MAX,
				Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
		refusee("granularite", () -> proprietes(Duration.ofMinutes(30), Duration.ofSeconds(90), DUREE_MAX,
				Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
	}

	@Test
	void laDureeMinimaleEstUnMultipleDeLaGranularite() {
		refusee("duree-min", () -> proprietes(Duration.ofMinutes(20), Duration.ofMinutes(15), DUREE_MAX,
				Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
	}

	@Test
	void uneDureeMaximaleInferieureALaMinimaleEstRefusee() {
		refusee("duree-max.etudiant",
				() -> proprietes(Duration.ofHours(1), Duration.ofMinutes(15),
						new DureeMax(Duration.ofMinutes(30), Duration.ofHours(4), Duration.ofHours(4)),
						Duration.ofDays(30), LocalTime.of(8, 0), LocalTime.of(20, 0), JOURS));
	}

	@Test
	void lOuvertureDoitPrecederLaFermeture() {
		refusee("ouverture", () -> proprietes(Duration.ofMinutes(30), Duration.ofMinutes(15), DUREE_MAX,
				Duration.ofDays(30), LocalTime.of(20, 0), LocalTime.of(8, 0), JOURS));
	}

	private static ReservationProperties proprietes(Duration dureeMin, Duration granularite, DureeMax dureeMax,
			Duration horizon, LocalTime ouverture, LocalTime fermeture, Set<DayOfWeek> jours) {
		return new ReservationProperties(FUSEAU, dureeMin, granularite, dureeMax, horizon, ouverture, fermeture,
				jours, Duration.ZERO, Duration.ZERO);
	}

	private static void refusee(String propriete, Runnable construction) {
		assertThatThrownBy(construction::run).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("smartcampus.reservation")
			.hasMessageContaining(propriete);
	}

}
