package com.smartcampus.booking.model;

/**
 * Statut PERSISTÉ d'une réservation : exactement les valeurs de la colonne
 * {@code reservations.statut} et de son CHECK.
 * <p>
 * « Terminée » n'en fait pas partie, et ne peut donc pas être écrit en base : c'est un état
 * déduit de la date de fin, porté par un autre type, {@link EtatReservation}. Une réservation
 * passée reste CONFIRMEE, donc toujours couverte par la contrainte d'exclusion.
 */
public enum StatutReservation {

	EN_ATTENTE,
	CONFIRMEE,
	REFUSEE,
	ANNULEE

}
