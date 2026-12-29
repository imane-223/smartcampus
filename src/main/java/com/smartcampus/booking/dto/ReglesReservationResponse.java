package com.smartcampus.booking.dto;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;

/**
 * Règles applicables à l'utilisateur courant, pour que le formulaire de réservation guide la
 * saisie au lieu de laisser découvrir les refus. Le serveur reste seul juge.
 *
 * @param fuseau          nom du fuseau du campus, POUR INFORMATION SEULEMENT (libellé). Ne jamais
 *                        s'en servir pour convertir une heure côté client
 * @param decalageMinutes décalage actuel du campus par rapport à UTC, en minutes
 * @param decalages       décalage par période, calculé par le serveur : la seule base de
 *                        conversion entre un instant UTC et l'heure du campus côté client
 * @param ouverture       heure locale d'ouverture, « HH:mm »
 * @param fermeture       heure locale de fermeture, « HH:mm »
 */
public record ReglesReservationResponse(String fuseau, int decalageMinutes, List<PeriodeDecalage> decalages,
		int dureeMinMinutes, int granulariteMinutes, int dureeMaxMinutes, int horizonJours, String ouverture,
		String fermeture, List<DayOfWeek> joursOuverts, int delaiDemandeMinutes, int delaiAnnulationMinutes) {

	/**
	 * @param aPartirDe       instant à partir duquel ce décalage s'applique, jusqu'à la période suivante
	 * @param decalageMinutes heure du campus = UTC + ce nombre de minutes
	 */
	public record PeriodeDecalage(Instant aPartirDe, int decalageMinutes) {
	}

}
