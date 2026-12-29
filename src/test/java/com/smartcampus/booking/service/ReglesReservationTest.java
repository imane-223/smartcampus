package com.smartcampus.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.smartcampus.auth.model.Role;
import com.smartcampus.booking.dto.ReglesReservationResponse;
import com.smartcampus.booking.service.ReservationProperties.DureeMax;
import com.smartcampus.common.ApiException;

class ReglesReservationTest {

	private static final ZoneId CASABLANCA = ZoneId.of("Africa/Casablanca");

	private static final Set<DayOfWeek> LUNDI_AU_SAMEDI = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);

	private final ReglesReservation regles = regles(CASABLANCA);

	/** Lundi 16 novembre 2026, 10 h à Casablanca. */
	private final Instant maintenant = casa(2026, 11, 16, 10, 0);

	// ------------------------------------------------------------------ créneau de base

	@Test
	void unCreneauOrdinaireEstAccepte() {
		accepte(Role.ETUDIANT, mardi(10, 0), mardi(11, 30));
	}

	@Test
	void laFinDoitSuivreLeDebut() {
		refuse("CRENEAU_INVALIDE", Role.ETUDIANT, mardi(11, 0), mardi(10, 0));
		refuse("CRENEAU_INVALIDE", Role.ETUDIANT, mardi(10, 0), mardi(10, 0));
	}

	@Test
	void onNeReservePasDansLePasse() {
		refuse("CRENEAU_PASSE", Role.ETUDIANT, casa(2026, 11, 16, 9, 0), casa(2026, 11, 16, 11, 0));
	}

	// ------------------------------------------------------------------ durée et granularité

	@Test
	void leDebutEtLaFinSontAlignesSurLeQuartDHeure() {
		refuse("CRENEAU_NON_ALIGNE", Role.ETUDIANT, mardi(10, 3), mardi(10, 7));
		refuse("CRENEAU_NON_ALIGNE", Role.ETUDIANT, mardi(10, 0), mardi(10, 50));
		refuse("CRENEAU_NON_ALIGNE", Role.ETUDIANT, mardi(10, 0).plusSeconds(1), mardi(11, 0));
		accepte(Role.ETUDIANT, mardi(10, 15), mardi(10, 45));
	}

	@Test
	void uneReservationDureAuMoinsTrenteMinutes() {
		refuse("DUREE_MIN_NON_ATTEINTE", Role.ETUDIANT, mardi(10, 0), mardi(10, 15));
		accepte(Role.ETUDIANT, mardi(10, 0), mardi(10, 30));
	}

	@Test
	void laDureeMaximaleDependDuRole() {
		accepte(Role.ETUDIANT, mardi(10, 0), mardi(12, 0));
		refuse("DUREE_MAX_DEPASSEE", Role.ETUDIANT, mardi(10, 0), mardi(12, 15));

		accepte(Role.ENSEIGNANT, mardi(10, 0), mardi(14, 0));
		refuse("DUREE_MAX_DEPASSEE", Role.ENSEIGNANT, mardi(10, 0), mardi(14, 15));
		accepte(Role.ADMINISTRATEUR, mardi(10, 0), mardi(14, 0));
	}

	@Test
	void onNeReservePasAuDelaDeLHorizon() {
		// Trente jours après le lundi 16 novembre : mercredi 16 décembre.
		accepte(Role.ETUDIANT, casa(2026, 12, 16, 10, 0), casa(2026, 12, 16, 11, 0));
		refuse("HORIZON_DEPASSE", Role.ETUDIANT, casa(2026, 12, 16, 10, 15), casa(2026, 12, 16, 11, 15));
		refuse("HORIZON_DEPASSE", Role.ETUDIANT, casa(2026, 12, 17, 10, 0), casa(2026, 12, 17, 11, 0));
	}

	// ------------------------------------------------------------------ horaires d'ouverture

	@Test
	void leCreneauDoitTenirDansLesHeuresDOuverture() {
		accepte(Role.ETUDIANT, mardi(8, 0), mardi(9, 0));
		refuse("HORS_HORAIRES", Role.ETUDIANT, mardi(7, 45), mardi(8, 45));

		accepte(Role.ETUDIANT, mardi(19, 0), mardi(20, 0));
		refuse("HORS_HORAIRES", Role.ETUDIANT, mardi(19, 30), mardi(20, 15));
		refuse("HORS_HORAIRES", Role.ETUDIANT, mardi(21, 0), mardi(22, 0));
	}

	@Test
	void lEcoleEstFermeeLeDimanche() {
		accepte(Role.ETUDIANT, casa(2026, 11, 21, 10, 0), casa(2026, 11, 21, 11, 0));
		refuse("HORS_HORAIRES", Role.ETUDIANT, casa(2026, 11, 22, 10, 0), casa(2026, 11, 22, 11, 0));
	}

	@Test
	void leMessageDecritLesHorairesConfigures() {
		assertThatThrownBy(
				() -> regles.verifier(Role.ETUDIANT, mardi(21, 0), mardi(22, 0), maintenant))
			.hasMessageContaining("de 8 h à 20 h, du lundi au samedi");
	}

	/**
	 * Même avec une école ouverte presque toute la journée, un créneau à cheval sur minuit est
	 * refusé : c'est le changement de jour qui le disqualifie, pas l'heure.
	 */
	@Test
	void unCreneauAChevalSurDeuxJoursEstRefuse() {
		ReglesReservation presqueToujoursOuvert = new ReglesReservation(new ReservationProperties(CASABLANCA,
				Duration.ofMinutes(30), Duration.ofMinutes(15),
				new DureeMax(Duration.ofHours(2), Duration.ofHours(4), Duration.ofHours(4)), Duration.ofDays(30),
				LocalTime.of(0, 0), LocalTime.of(23, 45), EnumSet.allOf(DayOfWeek.class), Duration.ZERO, Duration.ZERO));

		assertThatCode(() -> presqueToujoursOuvert.verifier(Role.ETUDIANT, mardi(22, 0), mardi(23, 45), maintenant))
			.doesNotThrowAnyException();
		assertThatThrownBy(() -> presqueToujoursOuvert.verifier(Role.ETUDIANT, mardi(23, 0),
				casa(2026, 11, 18, 0, 30), maintenant))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("HORS_HORAIRES"));
	}

	// ------------------------------------------------------------------ heure d'été, heure d'hiver

	/**
	 * « 8 h, heure du campus » ne correspond pas au même instant UTC avant et après un changement
	 * d'heure : la règle doit suivre l'heure locale, pas un décalage fixe.
	 * <p>
	 * Le test ne suppose ni les dates ni le sens du changement : il les lit dans les données de
	 * fuseau du JDK. Celles du Maroc ont été révisées plusieurs fois (heure d'été classique, puis
	 * UTC+1 permanent sauf pendant le ramadan...) et le seront encore ; un test qui coderait
	 * « UTC+1 en novembre » casserait à la prochaine mise à jour, ou pire, validerait une erreur.
	 * Vérifié sur le fuseau du campus et sur un fuseau à heure d'été classique.
	 */
	@ParameterizedTest
	@ValueSource(strings = { "Africa/Casablanca", "Europe/Paris" })
	void lesHorairesSuiventLHeureLocaleDeChaqueCoteDUnChangementDHeure(String idFuseau) {
		ZoneId fuseau = ZoneId.of(idFuseau);
		ReglesReservation reglesDuFuseau = regles(fuseau);
		ZoneOffsetTransition changement = fuseau.getRules().nextTransition(Instant.parse("2026-01-01T00:00:00Z"));
		assertThat(changement).as("%s doit connaître un changement d'heure après le 1er janvier 2026", idFuseau)
			.isNotNull();

		LocalDate jourDuChangement = changement.getInstant().atZone(fuseau).toLocalDate();
		LocalDate avant = jourOuvre(jourDuChangement.minusDays(10));
		LocalDate apres = jourOuvre(jourDuChangement.plusDays(10));
		ZoneOffset decalageAvant = decalage(fuseau, avant);
		ZoneOffset decalageApres = decalage(fuseau, apres);
		assertThat(decalageAvant).as("le décalage doit changer entre le %s et le %s", avant, apres)
			.isNotEqualTo(decalageApres);

		// De chaque côté du changement, ce sont les heures locales qui bornent la journée.
		for (LocalDate jour : List.of(avant, apres)) {
			Instant veille = a(fuseau, jour.minusDays(1), 10, 0);
			accepte(reglesDuFuseau, veille, a(fuseau, jour, 8, 0), a(fuseau, jour, 9, 0));
			refuse(reglesDuFuseau, veille, a(fuseau, jour, 7, 0), a(fuseau, jour, 8, 0));
			accepte(reglesDuFuseau, veille, a(fuseau, jour, 19, 0), a(fuseau, jour, 20, 0));
			refuse(reglesDuFuseau, veille, a(fuseau, jour, 19, 30), a(fuseau, jour, 20, 30));
		}

		// Et la même heure UTC n'a pas le même sort des deux côtés : c'est ce qu'un décalage fixe raterait.
		boolean avantEstLePlusDecale = decalageAvant.getTotalSeconds() > decalageApres.getTotalSeconds();
		LocalDate plusDecale = avantEstLePlusDecale ? avant : apres;
		LocalDate moinsDecale = avantEstLePlusDecale ? apres : avant;

		// L'heure UTC de l'ouverture du jour le plus décalé tombe avant l'ouverture de l'autre jour.
		LocalTime ouvertureUtc = a(fuseau, plusDecale, 8, 0).atOffset(ZoneOffset.UTC).toLocalTime();
		Instant tropTot = moinsDecale.atTime(ouvertureUtc).toInstant(ZoneOffset.UTC);
		accepte(reglesDuFuseau, a(fuseau, plusDecale.minusDays(1), 10, 0), a(fuseau, plusDecale, 8, 0),
				a(fuseau, plusDecale, 9, 0));
		refuse(reglesDuFuseau, a(fuseau, moinsDecale.minusDays(1), 10, 0), tropTot, tropTot.plus(Duration.ofHours(1)));

		// L'heure UTC du dernier créneau du jour le moins décalé tombe après la fermeture de l'autre jour.
		LocalTime dernierCreneauUtc = a(fuseau, moinsDecale, 19, 0).atOffset(ZoneOffset.UTC).toLocalTime();
		Instant tropTard = plusDecale.atTime(dernierCreneauUtc).toInstant(ZoneOffset.UTC);
		refuse(reglesDuFuseau, a(fuseau, plusDecale.minusDays(1), 10, 0), tropTard,
				tropTard.plus(Duration.ofHours(1)));
	}

	private static LocalDate jourOuvre(LocalDate jour) {
		return jour.getDayOfWeek() == DayOfWeek.SUNDAY ? jour.minusDays(1) : jour;
	}

	private static ZoneOffset decalage(ZoneId fuseau, LocalDate jour) {
		return fuseau.getRules().getOffset(a(fuseau, jour, 12, 0));
	}

	private static Instant a(ZoneId fuseau, LocalDate jour, int heure, int minute) {
		return jour.atTime(heure, minute).atZone(fuseau).toInstant();
	}

	private static void accepte(ReglesReservation regles, Instant maintenant, Instant debut, Instant fin) {
		accepte(regles, maintenant, debut.toString(), fin.toString());
	}

	private static void refuse(ReglesReservation regles, Instant maintenant, Instant debut, Instant fin) {
		refuse(regles, maintenant, debut.toString(), fin.toString());
	}

	// ------------------------------------------------------------------ description

	@Test
	void lesReglesSontDecritesPourLeFormulaire() {
		ReglesReservationResponse etudiant = regles.decrire(Role.ETUDIANT);

		assertThat(etudiant.fuseau()).isEqualTo("Africa/Casablanca");
		assertThat(etudiant.dureeMinMinutes()).isEqualTo(30);
		assertThat(etudiant.granulariteMinutes()).isEqualTo(15);
		assertThat(etudiant.dureeMaxMinutes()).isEqualTo(120);
		assertThat(etudiant.horizonJours()).isEqualTo(30);
		assertThat(etudiant.ouverture()).isEqualTo("08:00");
		assertThat(etudiant.fermeture()).isEqualTo("20:00");
		assertThat(etudiant.joursOuverts()).containsExactlyElementsOf(List.copyOf(LUNDI_AU_SAMEDI));
		assertThat(regles.decrire(Role.ENSEIGNANT).dureeMaxMinutes()).isEqualTo(240);
	}

	/**
	 * Le serveur fournit lui-même les décalages, période par période : le frontend convertit avec
	 * eux, sans jamais consulter les données de fuseau du navigateur.
	 */
	@Test
	void lesDecalagesServisCouvrentLaPeriodeUtileEtSuiventLesChangementsDHeure() {
		ZoneId paris = ZoneId.of("Europe/Paris");
		Instant maintenantFixe = Instant.parse("2026-11-16T09:00:00Z");
		ReglesReservation reglesParis = new ReglesReservation(new ReservationProperties(paris,
				Duration.ofMinutes(30), Duration.ofMinutes(15),
				new DureeMax(Duration.ofHours(2), Duration.ofHours(4), Duration.ofHours(4)), Duration.ofDays(30),
				LocalTime.of(8, 0), LocalTime.of(20, 0), LUNDI_AU_SAMEDI, Duration.ZERO, Duration.ZERO),
				java.time.Clock.fixed(maintenantFixe, ZoneOffset.UTC));

		ReglesReservationResponse reponse = reglesParis.decrire(Role.ETUDIANT);

		assertThat(reponse.decalageMinutes()).isEqualTo(60);
		// Un an avant, un an après l'horizon : à Paris, au moins quatre changements d'heure.
		assertThat(reponse.decalages()).hasSizeGreaterThanOrEqualTo(5);
		assertThat(reponse.decalages().get(0).aPartirDe()).isBefore(maintenantFixe.minus(Duration.ofDays(365)));
		assertThat(reponse.decalages()).isSortedAccordingTo(
				java.util.Comparator.comparing(ReglesReservationResponse.PeriodeDecalage::aPartirDe));
		assertThat(reponse.decalages()).allSatisfy(periode -> {
			assertThat(periode.decalageMinutes())
				.isEqualTo(paris.getRules().getOffset(periode.aPartirDe()).getTotalSeconds() / 60);
			assertThat(periode.decalageMinutes())
				.isEqualTo(paris.getRules().getOffset(periode.aPartirDe().plusSeconds(86_400)).getTotalSeconds() / 60);
		});
		assertThat(reponse.decalages()).extracting(ReglesReservationResponse.PeriodeDecalage::decalageMinutes)
			.containsOnly(60, 120);
	}

	@Test
	void lesDureesEtLesJoursSEcriventEnFrancais() {
		assertThat(ReglesReservation.enClair(Duration.ofMinutes(30))).isEqualTo("30 minutes");
		assertThat(ReglesReservation.enClair(Duration.ofHours(2))).isEqualTo("2 heures");
		assertThat(ReglesReservation.enClair(Duration.ofMinutes(90))).isEqualTo("1 heure 30");
		assertThat(ReglesReservation.heureEnClair(LocalTime.of(8, 0))).isEqualTo("8 h");
		assertThat(ReglesReservation.heureEnClair(LocalTime.of(18, 30))).isEqualTo("18 h 30");
		assertThat(ReglesReservation.joursEnClair(List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)))
			.isEqualTo("le lundi, mercredi");
	}

	// ------------------------------------------------------------------ outils

	private static ReglesReservation regles(ZoneId fuseau) {
		return new ReglesReservation(new ReservationProperties(fuseau, Duration.ofMinutes(30), Duration.ofMinutes(15),
				new DureeMax(Duration.ofHours(2), Duration.ofHours(4), Duration.ofHours(4)), Duration.ofDays(30),
				LocalTime.of(8, 0), LocalTime.of(20, 0), LUNDI_AU_SAMEDI, Duration.ZERO, Duration.ZERO));
	}

	private void accepte(Role role, Instant debut, Instant fin) {
		assertThatCode(() -> regles.verifier(role, debut, fin, maintenant)).doesNotThrowAnyException();
	}

	private void refuse(String code, Role role, Instant debut, Instant fin) {
		assertThatThrownBy(() -> regles.verifier(role, debut, fin, maintenant))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.getCode()).isEqualTo(code);
				assertThat(e.getStatus().value()).isEqualTo(422);
			});
	}

	private static void accepte(ReglesReservation regles, Instant maintenant, String debut, String fin) {
		assertThatCode(
				() -> regles.verifier(Role.ETUDIANT, Instant.parse(debut), Instant.parse(fin), maintenant))
			.as("%s - %s doit être accepté", debut, fin)
			.doesNotThrowAnyException();
	}

	private static void refuse(ReglesReservation regles, Instant maintenant, String debut, String fin) {
		assertThatThrownBy(
				() -> regles.verifier(Role.ETUDIANT, Instant.parse(debut), Instant.parse(fin), maintenant))
			.as("%s - %s doit être refusé", debut, fin)
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("HORS_HORAIRES"));
	}

	private static Instant mardi(int heure, int minute) {
		return casa(2026, 11, 17, heure, minute);
	}

	private static Instant casa(int annee, int mois, int jour, int heure, int minute) {
		return ZonedDateTime.of(annee, mois, jour, heure, minute, 0, 0, CASABLANCA).toInstant();
	}

}
