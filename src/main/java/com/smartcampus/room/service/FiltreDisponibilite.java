package com.smartcampus.room.service;

import java.time.Instant;
import java.util.Set;

/**
 * Port déclaré par le module des espaces et implémenté par le module de réservation.
 * <p>
 * La recherche d'espaces doit pouvoir écarter ceux qui sont pris sur un créneau, mais
 * {@code room} ne doit pas dépendre de {@code booking}. C'est donc {@code room} qui définit ce
 * dont il a besoin, et {@code booking} qui le fournit : le sens des dépendances est respecté.
 */
public interface FiltreDisponibilite {

	/** Identifiants des espaces réservés ou bloqués sur tout ou partie du créneau [debut, fin). */
	Set<Long> espacesIndisponibles(Instant debut, Instant fin);

}
