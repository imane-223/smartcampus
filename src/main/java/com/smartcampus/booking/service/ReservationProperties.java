package com.smartcampus.booking.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.smartcampus.auth.model.Role;

/**
 * Règles de gestion des réservations ({@code smartcampus.reservation.*}).
 * <p>
 * Ce sont des décisions de l'école, pas des constantes du code : elles se changent dans la
 * configuration, sans recompiler. Aucune valeur par défaut n'est cachée ici ; une propriété
 * absente ou incohérente empêche l'application de démarrer.
 *
 * @param fuseau       fuseau horaire du campus : LE seul endroit où il est défini. Sert à évaluer
 *                     les horaires d'ouverture et est transmis au frontend pour l'affichage
 * @param dureeMin     durée minimale d'une réservation
 * @param granularite  pas sur lequel le début et la fin doivent être alignés, en heure locale
 * @param dureeMax     durée maximale selon le rôle
 * @param horizon      jusqu'à combien de temps à l'avance on peut réserver
 * @param ouverture    heure locale d'ouverture de l'école
 * @param fermeture    heure locale de fermeture de l'école
 * @param joursOuverts jours où l'école est ouverte
 */
@ConfigurationProperties("smartcampus.reservation")
public record ReservationProperties(ZoneId fuseau, Duration dureeMin, Duration granularite, DureeMax dureeMax,
		Duration horizon, LocalTime ouverture, LocalTime fermeture, Set<DayOfWeek> joursOuverts,
		Duration delaiDemande, Duration delaiAnnulation) {

	public ReservationProperties {
		exiger(fuseau != null, "fuseau est obligatoire");
		exiger(dureeMin != null && dureeMin.compareTo(Duration.ofMinutes(1)) >= 0,
				"duree-min doit être une durée positive");
		exiger(granularite != null && granularite.compareTo(Duration.ofMinutes(1)) >= 0,
				"granularite doit être une durée positive");
		exiger(granularite.toSecondsPart() == 0 && granularite.toNanosPart() == 0,
				"granularite doit être un nombre entier de minutes");
		exiger(Duration.ofDays(1).toMinutes() % granularite.toMinutes() == 0,
				"granularite doit diviser une journée (5m, 10m, 15m, 30m, 1h...)");
		exiger(dureeMin.toMinutes() * 60 == dureeMin.toSeconds()
				&& dureeMin.toMinutes() % granularite.toMinutes() == 0,
				"duree-min doit être un multiple de granularite");
		exiger(dureeMax != null, "duree-max est obligatoire");
		for (Role role : Role.values()) {
			Duration max = dureeMax.pour(role);
			exiger(max != null && max.compareTo(dureeMin) >= 0,
					"duree-max." + role.name().toLowerCase() + " doit être au moins égale à duree-min");
		}
		exiger(horizon != null && horizon.compareTo(Duration.ofDays(1)) >= 0
				&& horizon.compareTo(Duration.ofDays(365)) <= 0,
				"horizon doit être compris entre un et 365 jours");
		exiger(delaiDemande != null && !delaiDemande.isNegative() && delaiDemande.compareTo(horizon) < 0,
				"le délai de demande doit être positif et inférieur à l'horizon");
		exiger(delaiAnnulation != null && !delaiAnnulation.isNegative() && delaiAnnulation.compareTo(horizon) <= 0,
				"le délai d'annulation doit être positif et inférieur ou égal à l'horizon");
		exiger(ouverture != null && fermeture != null, "ouverture et fermeture sont obligatoires");
		exiger(ouverture.isBefore(fermeture), "ouverture doit précéder fermeture");
		exiger(ouverture.toSecondOfDay() % 60 == 0 && ouverture.getNano() == 0
				&& fermeture.toSecondOfDay() % 60 == 0 && fermeture.getNano() == 0,
				"les horaires doivent être exprimés en heures et minutes");
		exiger(Duration.between(ouverture, fermeture).compareTo(dureeMin) >= 0,
				"la plage d'ouverture doit pouvoir contenir une réservation de duree-min");
		exiger(ouverture.toSecondOfDay() % granularite.toSeconds() == 0
				&& fermeture.toSecondOfDay() % granularite.toSeconds() == 0,
				"les horaires d'ouverture et de fermeture doivent être alignés sur la granularité");
		exiger(joursOuverts != null && !joursOuverts.isEmpty(), "jours-ouverts doit contenir au moins un jour");
		joursOuverts = Set.copyOf(joursOuverts);
	}

	private static void exiger(boolean condition, String message) {
		if (!condition) {
			throw new IllegalArgumentException("smartcampus.reservation : " + message);
		}
	}

	public record DureeMax(Duration etudiant, Duration enseignant, Duration administrateur) {

		public Duration pour(Role role) {
			return switch (role) {
				case ETUDIANT -> etudiant;
				case ENSEIGNANT -> enseignant;
				case ADMINISTRATEUR -> administrateur;
			};
		}

	}

}
