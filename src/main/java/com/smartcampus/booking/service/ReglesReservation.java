package com.smartcampus.booking.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.Clock;
import java.time.format.TextStyle;
import java.time.zone.ZoneOffsetTransition;
import java.util.ArrayList;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;

import com.smartcampus.booking.dto.ReglesReservationResponse.PeriodeDecalage;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.smartcampus.auth.model.Role;
import com.smartcampus.booking.dto.ReglesReservationResponse;
import com.smartcampus.common.ApiException;

/**
 * Toutes les règles de gestion portant sur le créneau d'une réservation, au même endroit :
 * ordre et passé, alignement, durée minimale, durée maximale par rôle, horizon, horaires
 * d'ouverture. Les valeurs viennent de {@link ReservationProperties}.
 * <p>
 * Les horodatages sont en UTC ; l'alignement et les horaires d'ouverture sont évalués en heure
 * locale du campus, seule lecture qui ait un sens pour « 8 h - 20 h du lundi au samedi ».
 * <p>
 * Ne couvre ni le droit sur l'espace (PolitiqueReservationEspace) ni la disponibilité du créneau.
 */
@Component
public class ReglesReservation {

	private final Supplier<ReservationProperties> configuration;

	private final Clock clock;

	@Autowired
	public ReglesReservation(ParametresReservationService parametres, Clock clock) {
		this(parametres::charger, clock);
	}

	private ReglesReservation(Supplier<ReservationProperties> configuration, Clock clock) {
		this.configuration = configuration;
		this.clock = clock;
	}

	public ReglesReservation(ReservationProperties regles) {
		this(() -> regles, Clock.systemUTC());
	}

	ReglesReservation(ReservationProperties regles, Clock clock) {
		this(() -> regles, clock);
	}

	/** Lève une erreur 422 décrivant la première règle violée. */
	public void verifier(Role role, Instant debut, Instant fin, Instant maintenant) {
		ReservationProperties regles = configuration.get();
		if (!fin.isAfter(debut)) {
			throw ApiException.regleMetier("CRENEAU_INVALIDE", "La fin doit être postérieure au début.");
		}
		if (debut.isBefore(maintenant)) {
			throw ApiException.regleMetier("CRENEAU_PASSE", "Le créneau demandé est déjà commencé ou passé.");
		}
		if (debut.isBefore(maintenant.plus(regles.delaiDemande()))) {
			throw ApiException.regleMetier("DELAI_DEMANDE_INSUFFISANT",
					"Déposez votre demande au moins " + enClair(regles.delaiDemande()) + " avant le début.");
		}

		ZonedDateTime debutLocal = debut.atZone(regles.fuseau());
		ZonedDateTime finLocal = fin.atZone(regles.fuseau());
		if (!estAligne(debutLocal, regles) || !estAligne(finLocal, regles)) {
			throw ApiException.regleMetier("CRENEAU_NON_ALIGNE", "Le début et la fin doivent tomber sur un multiple de "
					+ enClair(regles.granularite()) + " (par exemple " + exempleAligne(regles) + ").");
		}

		Duration duree = Duration.between(debut, fin);
		if (duree.compareTo(regles.dureeMin()) < 0) {
			throw ApiException.regleMetier("DUREE_MIN_NON_ATTEINTE",
					"Une réservation dure au moins " + enClair(regles.dureeMin()) + ".");
		}
		Duration max = regles.dureeMax().pour(role);
		if (duree.compareTo(max) > 0) {
			throw ApiException.regleMetier("DUREE_MAX_DEPASSEE",
					"Une réservation ne peut pas dépasser " + enClair(max) + " pour votre profil.");
		}
		if (debut.isAfter(maintenant.plus(regles.horizon()))) {
			throw ApiException.regleMetier("HORIZON_DEPASSE",
					"On ne peut pas réserver plus de " + regles.horizon().toDays() + " jours à l'avance.");
		}

		// Horaires d'ouverture, en heure locale. Un créneau à cheval sur deux jours est refusé :
		// il traverse forcément une fermeture.
		boolean memeJour = debutLocal.toLocalDate().equals(finLocal.toLocalDate());
		boolean jourOuvert = regles.joursOuverts().contains(debutLocal.getDayOfWeek());
		boolean dansLaPlage = !debutLocal.toLocalTime().isBefore(regles.ouverture())
				&& !finLocal.toLocalTime().isAfter(regles.fermeture());
		if (!memeJour || !jourOuvert || !dansLaPlage) {
			throw ApiException.regleMetier("HORS_HORAIRES", "Le créneau doit tenir dans les heures d'ouverture : "
					+ horairesEnClair(regles) + ".");
		}
	}

	public ReglesReservationResponse decrire(Role role) {
		ReservationProperties regles = configuration.get();
		Instant maintenant = clock.instant();
		return new ReglesReservationResponse(regles.fuseau().getId(),
				regles.fuseau().getRules().getOffset(maintenant).getTotalSeconds() / 60, decalages(maintenant, regles),
				(int) regles.dureeMin().toMinutes(),
				(int) regles.granularite().toMinutes(), (int) regles.dureeMax().pour(role).toMinutes(),
				(int) regles.horizon().toDays(), regles.ouverture().toString(), regles.fermeture().toString(),
				regles.joursOuverts().stream().sorted().toList(), (int) regles.delaiDemande().toMinutes(),
				(int) regles.delaiAnnulation().toMinutes());
	}

	Duration delaiAnnulation() {
		return configuration.get().delaiAnnulation();
	}

	/** Marge autour de la période utile : l'historique affiché et les réservations à venir. */
	private static final Duration MARGE_DECALAGES = Duration.ofDays(366);

	/**
	 * Décalage du campus par rapport à UTC, période par période, d'un an en arrière jusqu'à un an
	 * après l'horizon de réservation. Le frontend convertit avec CES valeurs et jamais à partir du
	 * nom du fuseau : son navigateur a ses propres données de fuseau, qui peuvent contredire
	 * celles du serveur. Une seule source pour la règle et pour l'affichage.
	 */
	private List<PeriodeDecalage> decalages(Instant maintenant, ReservationProperties regles) {
		var reglesDuFuseau = regles.fuseau().getRules();
		Instant debut = maintenant.minus(MARGE_DECALAGES);
		Instant fin = maintenant.plus(regles.horizon()).plus(MARGE_DECALAGES);
		List<PeriodeDecalage> periodes = new ArrayList<>();
		periodes.add(new PeriodeDecalage(debut, reglesDuFuseau.getOffset(debut).getTotalSeconds() / 60));
		for (ZoneOffsetTransition changement = reglesDuFuseau.nextTransition(debut); changement != null
				&& changement.getInstant().isBefore(fin); changement = reglesDuFuseau
					.nextTransition(changement.getInstant())) {
			periodes.add(new PeriodeDecalage(changement.getInstant(),
					changement.getOffsetAfter().getTotalSeconds() / 60));
		}
		return periodes;
	}

	private static boolean estAligne(ZonedDateTime instantLocal, ReservationProperties regles) {
		long minutesDuJour = instantLocal.getHour() * 60L + instantLocal.getMinute();
		return instantLocal.getSecond() == 0 && instantLocal.getNano() == 0
				&& minutesDuJour % regles.granularite().toMinutes() == 0;
	}

	private static String exempleAligne(ReservationProperties regles) {
		LocalTime premier = regles.ouverture();
		return heureEnClair(premier) + " ou " + heureEnClair(premier.plus(regles.granularite()));
	}

	private static String horairesEnClair(ReservationProperties regles) {
		return "de " + heureEnClair(regles.ouverture()) + " à " + heureEnClair(regles.fermeture()) + ", "
				+ joursEnClair(regles.joursOuverts().stream().sorted().toList());
	}

	/** « 8 h » ou « 8 h 30 ». */
	static String heureEnClair(LocalTime heure) {
		return heure.getHour() + " h" + (heure.getMinute() == 0 ? "" : " %02d".formatted(heure.getMinute()));
	}

	/** « 30 minutes », « 2 heures », « 1 heure 30 ». */
	static String enClair(Duration duree) {
		long heures = duree.toHours();
		int minutes = duree.toMinutesPart();
		if (heures == 0) {
			return minutes + (minutes > 1 ? " minutes" : " minute");
		}
		return heures + (heures > 1 ? " heures" : " heure") + (minutes == 0 ? "" : " %02d".formatted(minutes));
	}

	/** « du lundi au samedi » pour une suite de jours consécutifs, sinon la liste. */
	static String joursEnClair(List<DayOfWeek> jours) {
		boolean consecutifs = jours.size() >= 3
				&& jours.get(jours.size() - 1).getValue() - jours.get(0).getValue() == jours.size() - 1;
		if (consecutifs) {
			return "du " + nom(jours.get(0)) + " au " + nom(jours.get(jours.size() - 1));
		}
		return "le " + String.join(", ", jours.stream().map(ReglesReservation::nom).toList());
	}

	private static String nom(DayOfWeek jour) {
		return jour.getDisplayName(TextStyle.FULL, Locale.FRENCH);
	}

}
