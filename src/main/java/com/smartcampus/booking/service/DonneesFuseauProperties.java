package com.smartcampus.booking.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Exigence sur les données de fuseau du JDK ({@code smartcampus.reservation.donnees-fuseau.*}).
 *
 * @param versionMin    version minimale des données de fuseau (format tzdata : « 2026c »)
 * @param siAnterieures que faire quand le JDK embarque des données plus anciennes
 */
@ConfigurationProperties("smartcampus.reservation.donnees-fuseau")
public record DonneesFuseauProperties(String versionMin, Mode siAnterieures) {

	public DonneesFuseauProperties {
		if (versionMin == null || !versionMin.matches("\\d{4}[a-z]+")) {
			throw new IllegalArgumentException("smartcampus.reservation.donnees-fuseau.version-min doit être "
					+ "une version tzdata, par exemple 2026c");
		}
		if (siAnterieures == null) {
			throw new IllegalArgumentException(
					"smartcampus.reservation.donnees-fuseau.si-anterieures doit valoir REFUSER ou ALERTER");
		}
	}

	public enum Mode {

		/** L'application ne démarre pas. */
		REFUSER,
		/** L'application démarre et journalise une alerte. À réserver au poste de développement. */
		ALERTER

	}

}
