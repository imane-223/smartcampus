package com.smartcampus.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Horloge figée que les tests avancent à la main : le temps ne passe que si le test le décide.
 */
public class HorlogeDeTest extends Clock {

	public static final Instant DEPART = Creneaux.local(2026, 11, 16, 6, 0);

	private volatile Instant maintenant = DEPART;

	public void avancer(Duration duree) {
		maintenant = maintenant.plus(duree);
	}

	public void reinitialiser() {
		maintenant = DEPART;
	}

	@Override
	public Instant instant() {
		return maintenant;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}

}
