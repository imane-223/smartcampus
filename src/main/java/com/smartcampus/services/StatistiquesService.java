package com.smartcampus.services;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.booking.service.ReservationProperties;
import com.smartcampus.common.ApiException;

@Service
public class StatistiquesService {

	private final JdbcTemplate jdbc;
	private final ReservationProperties regles;
	private final Clock clock;

	public StatistiquesService(JdbcTemplate jdbc, ReservationProperties regles, Clock clock) {
		this.jdbc = jdbc;
		this.regles = regles;
		this.clock = clock;
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Statistiques lire(LocalDate du, LocalDate au) {
		Instant maintenant = clock.instant();
		LocalDate aujourdhui = maintenant.atZone(regles.fuseau()).toLocalDate();
		LocalDate debut = du == null ? aujourdhui.minusDays(29) : du;
		LocalDate fin = au == null ? aujourdhui : au;
		if (fin.isBefore(debut) || fin.isAfter(debut.plusDays(365))
				|| debut.getYear() < 1900 || fin.getYear() > 9999) {
			throw ApiException.requeteInvalide("Choisissez une période d'au plus 366 jours.");
		}
		Timestamp borneDebut = horodatage(debut);
		Timestamp borneFin = horodatage(fin.plusDays(1));
		Timestamp reference = Timestamp.from(maintenant);

		long enAttente = compter("SELECT count(*) FROM reservations WHERE statut = 'EN_ATTENTE'");
		long prochaines = compter("""
				SELECT count(*) FROM reservations
				WHERE statut = 'CONFIRMEE' AND fin > ? AND debut < ?
				""", reference, Timestamp.from(maintenant.plusSeconds(7 * 86400L)));
		long signalements = compter("SELECT count(*) FROM signalements WHERE statut IN ('OUVERT', 'EN_COURS')");
		long total = compter("SELECT count(*) FROM reservations WHERE debut >= ? AND debut < ?", borneDebut, borneFin);
		long refusees = compter("""
				SELECT count(*) FROM reservations WHERE statut = 'REFUSEE' AND debut >= ? AND debut < ?
				""", borneDebut, borneFin);
		long decidees = compter("""
				SELECT count(*) FROM reservations WHERE debut >= ? AND debut < ?
				  AND (statut IN ('REFUSEE', 'CONFIRMEE') OR (statut = 'ANNULEE' AND decide_le IS NOT NULL))
				""", borneDebut, borneFin);

		List<Mesure> jours = jdbc.query("""
				SELECT CAST(debut AT TIME ZONE ? AS date) AS jour, count(*) AS total
				FROM reservations WHERE debut >= ? AND debut < ? GROUP BY 1 ORDER BY 1
				""", (rs, ligne) -> new Mesure(rs.getString("jour"), rs.getLong("total")), regles.fuseau().getId(),
				borneDebut, borneFin);
		List<Mesure> salles = jdbc.query("""
				SELECT e.code, e.libelle, count(*) AS total
				FROM reservations r JOIN espaces e ON e.id = r.espace_id
				WHERE r.debut >= ? AND r.debut < ?
				GROUP BY e.id, e.code, e.libelle ORDER BY total DESC, e.code
				""", (rs, ligne) -> new Mesure(rs.getString("code") + " · " + rs.getString("libelle"), rs.getLong("total")),
				borneDebut, borneFin);
		List<Mesure> etats = jdbc.query("""
				SELECT CASE WHEN statut = 'CONFIRMEE' AND fin <= ? THEN 'TERMINEE' ELSE statut END AS etat, count(*) AS total
				FROM reservations WHERE debut >= ? AND debut < ? GROUP BY 1 ORDER BY 1
				""", (rs, ligne) -> new Mesure(rs.getString("etat"), rs.getLong("total")), reference, borneDebut, borneFin);

		Double taux = decidees == 0 ? null : 100.0 * refusees / decidees;
		return new Statistiques(debut, fin, enAttente, prochaines, signalements, total, taux, jours, salles,
				salles.stream().limit(5).toList(), etats);
	}

	public String exporter(Statistiques stats) {
		StringBuilder csv = new StringBuilder("Section;Libellé;Valeur\r\n");
		ajouter(csv, "Période", "Du", stats.du().toString());
		ajouter(csv, "Période", "Au", stats.au().toString());
		ajouter(csv, "Synthèse", "Demandes en attente", Long.toString(stats.enAttente()));
		ajouter(csv, "Synthèse", "Réservations des sept prochains jours", Long.toString(stats.prochaines()));
		ajouter(csv, "Synthèse", "Signalements ouverts", Long.toString(stats.signalementsOuverts()));
		ajouter(csv, "Synthèse", "Demandes sur la période", Long.toString(stats.total()));
		ajouter(csv, "Synthèse", "Taux de refus (%)", stats.tauxRefus() == null ? "" : "%.2f".formatted(stats.tauxRefus()));
		ajouterMesures(csv, "Par jour", stats.jours());
		ajouterMesures(csv, "Par salle", stats.salles());
		ajouterMesures(csv, "Salles les plus demandées", stats.sallesLesPlusDemandees());
		ajouterMesures(csv, "Par état", stats.etats());
		return "\uFEFF" + csv;
	}

	private long compter(String requete, Object... args) {
		return jdbc.queryForObject(requete, Long.class, args);
	}

	private Timestamp horodatage(LocalDate date) {
		return Timestamp.from(date.atStartOfDay(regles.fuseau()).toInstant());
	}

	private static void ajouterMesures(StringBuilder csv, String section, List<Mesure> mesures) {
		mesures.forEach(mesure -> ajouter(csv, section, mesure.libelle(), Long.toString(mesure.total())));
	}

	private static void ajouter(StringBuilder csv, String section, String libelle, String valeur) {
		csv.append(cellule(section)).append(';').append(cellule(libelle)).append(';').append(cellule(valeur)).append("\r\n");
	}

	private static String cellule(String valeur) {
		String texte = valeur.stripLeading();
		if (!texte.isEmpty() && "=+-@".indexOf(texte.charAt(0)) >= 0) {
			valeur = "'" + valeur;
		}
		return "\"" + valeur.replace("\"", "\"\"") + "\"";
	}

	public record Mesure(String libelle, long total) {
	}

	public record Statistiques(LocalDate du, LocalDate au, long enAttente, long prochaines, long signalementsOuverts,
			long total, Double tauxRefus, List<Mesure> jours, List<Mesure> salles,
			List<Mesure> sallesLesPlusDemandees, List<Mesure> etats) {
	}
}
