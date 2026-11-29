package com.smartcampus.booking.model;

import java.time.Instant;

/**
 * État AFFICHÉ d'une réservation, calculé à la lecture. Jamais persisté : aucune entité ne
 * porte ce type, il n'existe que dans les réponses de l'API.
 */
public enum EtatReservation {

	EN_ATTENTE,
	CONFIRMEE,
	REFUSEE,
	ANNULEE,
	/** Réservation confirmée dont la fin est passée. */
	TERMINEE;

	public static EtatReservation de(StatutReservation statut, Instant fin, Instant maintenant) {
		return switch (statut) {
			case EN_ATTENTE -> EN_ATTENTE;
			case REFUSEE -> REFUSEE;
			case ANNULEE -> ANNULEE;
			case CONFIRMEE -> fin.isAfter(maintenant) ? CONFIRMEE : TERMINEE;
		};
	}

}
