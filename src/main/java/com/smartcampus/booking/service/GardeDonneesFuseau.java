package com.smartcampus.booking.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.zone.ZoneRulesProvider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.smartcampus.booking.service.DonneesFuseauProperties.Mode;

/**
 * Refuse de démarrer si les données de fuseau du JDK sont trop anciennes.
 * <p>
 * Les règles de changement d'heure sont des décisions politiques, livrées comme des données
 * (tzdata) et figées dans chaque version du JDK. Un JDK antérieur à une décision l'ignore : le
 * code est juste, mais l'heure du campus est fausse. Cas vécu : le Maroc est repassé à GMT de
 * façon permanente le 20 septembre 2026 (tzdata 2026c) ; un JDK en 2026b le place encore à
 * UTC+1 et décale d'une heure les horaires d'ouverture, sans aucune erreur visible.
 * Une heure de décalage silencieuse est pire qu'un refus de démarrer.
 */
@Component
public class GardeDonneesFuseau {

	private static final Logger log = LoggerFactory.getLogger(GardeDonneesFuseau.class);

	public GardeDonneesFuseau(ReservationProperties regles, DonneesFuseauProperties exigence) {
		ZoneId fuseau = regles.fuseau();
		String versionJdk = ZoneRulesProvider.getVersions(fuseau.getId()).lastKey();
		Instant maintenant = Instant.now();
		log.info("Fuseau du campus : {} ; heure locale selon la JVM : {} (UTC{}) ; données de fuseau du JDK : {}",
				fuseau, maintenant.atZone(fuseau).toLocalTime().withNano(0), fuseau.getRules().getOffset(maintenant),
				versionJdk);
		verifier(versionJdk, exigence.versionMin(), exigence.siAnterieures(), fuseau);
	}

	static void verifier(String versionJdk, String versionMin, Mode siAnterieures, ZoneId fuseau) {
		if (comparer(versionJdk, versionMin) >= 0) {
			return;
		}
		String message = ("Les données de fuseau du JDK (%s) sont antérieures à la version exigée (%s) : l'heure "
				+ "locale calculée pour %s peut être fausse, et avec elle les horaires d'ouverture. "
				+ "Mettez à jour le JDK (Java %s) vers une version embarquant tzdata %s ou plus récent.")
			.formatted(versionJdk, versionMin, fuseau, Runtime.version(), versionMin);
		if (siAnterieures == Mode.REFUSER) {
			throw new IllegalStateException(message + " Démarrage refusé. (Sur un poste de développement "
					+ "uniquement : SMARTCAMPUS_FUSEAU_SI_ANTERIEURES=ALERTER.)");
		}
		String cadre = "!".repeat(100);
		log.error("\n{}\n!! DONNÉES DE FUSEAU PÉRIMÉES — L'HEURE DU CAMPUS EST PEUT-ÊTRE FAUSSE\n!! {}\n"
				+ "!! Mode ALERTER : l'application démarre quand même. Ne jamais utiliser ce mode en production.\n{}",
				cadre, message, cadre);
	}

	/**
	 * Compare deux versions tzdata (« 2026b », « 2026c », « 2027a »...) : l'année, puis la lettre.
	 * Au-delà de « z », tzdata passe à « za », « zb »... : à année égale, la plus longue est la plus récente.
	 */
	static int comparer(String a, String b) {
		int annee = Integer.compare(Integer.parseInt(a.substring(0, 4)), Integer.parseInt(b.substring(0, 4)));
		if (annee != 0) {
			return annee;
		}
		String suffixeA = a.substring(4);
		String suffixeB = b.substring(4);
		int longueur = Integer.compare(suffixeA.length(), suffixeB.length());
		return longueur != 0 ? longueur : suffixeA.compareTo(suffixeB);
	}

}
