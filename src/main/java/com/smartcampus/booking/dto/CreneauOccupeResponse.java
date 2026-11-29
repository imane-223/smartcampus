package com.smartcampus.booking.dto;

import java.time.Instant;

/**
 * Un créneau pendant lequel un espace n'est pas libre.
 *
 * @param nature        RESERVATION ou BLOCAGE
 * @param aMoi          vrai si c'est une réservation de l'utilisateur courant
 * @param motif         toujours présent pour un blocage ; pour une réservation, seulement si elle
 *                      est à l'utilisateur courant ou s'il est administrateur
 * @param auteur        nom de l'auteur d'une réservation, pour l'administrateur seulement
 * @param reservationId identifiant de la réservation, dans les mêmes conditions que le motif
 */
public record CreneauOccupeResponse(Instant debut, Instant fin, Nature nature, boolean aMoi, String motif,
		String auteur, Long reservationId) {

	public enum Nature {

		RESERVATION,
		BLOCAGE

	}

}
