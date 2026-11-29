package com.smartcampus.booking.dto;

import java.time.Instant;
import java.util.List;

import com.smartcampus.booking.dto.ReservationResponse.Auteur;
import com.smartcampus.booking.dto.ReservationResponse.EspaceResume;

/** Réservations annulées par le blocage, conservées dans son historique. */
public record BlocageResponse(Long id, EspaceResume espace, Instant debut, Instant fin, String motif,
		Auteur creePar, Instant creeLe, Instant leveLe, List<ReservationResponse> reservationsConcernees) {
}
