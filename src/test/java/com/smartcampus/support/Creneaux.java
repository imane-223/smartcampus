package com.smartcampus.support;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Instants de test exprimés en heure locale du campus, comme les pense un utilisateur.
 * L'horloge de test démarre le lundi 16 novembre 2026 à 10 h, heure du campus.
 */
public final class Creneaux {

	public static final ZoneId CAMPUS = ZoneId.of("Africa/Casablanca");

	private Creneaux() {
	}

	/** Le mardi 17 novembre 2026 (lendemain du départ de l'horloge) à l'heure locale donnée. */
	public static Instant mardi(int heure, int minute) {
		return local(2026, 11, 17, heure, minute);
	}

	/** Le mercredi 18 novembre 2026 à l'heure locale donnée. */
	public static Instant mercredi(int heure, int minute) {
		return local(2026, 11, 18, heure, minute);
	}

	/** Le dimanche 22 novembre 2026 à l'heure locale donnée. */
	public static Instant dimanche(int heure, int minute) {
		return local(2026, 11, 22, heure, minute);
	}

	public static Instant local(int annee, int mois, int jour, int heure, int minute) {
		return ZonedDateTime.of(annee, mois, jour, heure, minute, 0, 0, CAMPUS).toInstant();
	}

}
