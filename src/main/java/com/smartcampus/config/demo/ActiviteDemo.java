package com.smartcampus.config.demo;

import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.booking.service.ReservationProperties;

@Component
class ActiviteDemo {

	private static final String JEU = "activite-campus-v1";
	private static final List<String> MOTIFS = List.of("Travail en groupe", "Atelier de programmation",
			"Répétition de présentation", "Soutien pédagogique", "Réunion du club robotique", "Séance de révision");
	private static final List<String> ESPACES = List.of("A101", "A102", "A201", "B001", "B002", "B105",
			"AMPHI-1", "AMPHI-2", "R010", "R110", "BIB-1");

	private final JdbcTemplate jdbc;
	private final UtilisateurRepository utilisateurs;
	private final PasswordEncoder encodeur;
	private final ZoneId fuseau;

	ActiviteDemo(JdbcTemplate jdbc, UtilisateurRepository utilisateurs, PasswordEncoder encodeur,
			ReservationProperties regles) {
		this.jdbc = jdbc;
		this.utilisateurs = utilisateurs;
		this.encodeur = encodeur;
		this.fuseau = regles.fuseau();
	}

	boolean charger(Instant maintenant) {
		if (Boolean.TRUE.equals(jdbc.queryForObject(
				"SELECT EXISTS (SELECT 1 FROM chargements_demo WHERE cle = ?)", Boolean.class, JEU))) {
			return false;
		}
		Utilisateur admin = trouverCompte(DonneesDemo.ADMIN, Role.ADMINISTRATEUR, DonneesDemo.MOT_DE_PASSE_ADMIN);
		List<Long> participants = java.util.stream.Stream.of(
				trouverCompte(DonneesDemo.ENSEIGNANT, Role.ENSEIGNANT, DonneesDemo.MOT_DE_PASSE_ENSEIGNANT),
				trouverCompte(DonneesDemo.ETUDIANTE, Role.ETUDIANT, DonneesDemo.MOT_DE_PASSE_ETUDIANT),
				trouverCompte(DonneesDemo.ETUDIANT, Role.ETUDIANT, DonneesDemo.MOT_DE_PASSE_ETUDIANT))
			.filter(Objects::nonNull).map(Utilisateur::getId).toList();
		List<Long> espaces = jdbc.queryForList("""
				SELECT id FROM espaces WHERE code IN (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) AND statut = 'ACTIF'
				ORDER BY code FOR UPDATE
				""", Long.class, ESPACES.toArray());
		if (admin == null || participants.isEmpty() || espaces.size() < 3 || jdbc.update("""
				INSERT INTO chargements_demo (cle, administrateur_id) VALUES (?, ?) ON CONFLICT DO NOTHING
				""", JEU, admin.getId()) == 0) {
			return false;
		}
		chargerReservations(maintenant, admin.getId(), participants, espaces);
		chargerSignalements(maintenant, admin.getId(), participants, espaces);
		chargerAnnonces(maintenant, admin.getId());
		return true;
	}

	private Utilisateur trouverCompte(String courriel, Role role, String motDePasse) {
		return utilisateurs.findByCourriel(courriel)
			.filter(u -> u.isActif() && u.role() == role && encodeur.matches(motDePasse, u.getMotDePasseHash()))
			.orElse(null);
	}

	private void chargerReservations(Instant maintenant, long admin, List<Long> participants, List<Long> espaces) {
		LocalDate aujourdHui = maintenant.atZone(fuseau).toLocalDate();
		for (int jour = -29; jour <= 6; jour++) {
			LocalDate date = aujourdHui.plusDays(jour);
			if (jour == 0 || date.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
			int index = jour + 29;
			for (int i = 0; i < 2 + index % 4; i++) {
				long espace = espaces.get((index * 2 + i) % espaces.size());
				long participant = participants.get((index + i) % participants.size());
				Instant debut = date.atTime(9 + i * 2, 0).atZone(fuseau).toInstant();
				String statut = jour > 0 && i % 3 == 0 ? "EN_ATTENTE" : switch ((index + i * 3) % 10) {
					case 0, 4 -> "REFUSEE";
					case 7 -> "ANNULEE";
					default -> "CONFIRMEE";
				};
				ajouterReservation(maintenant, admin, espace, participant, debut, statut,
						MOTIFS.get((index + i) % MOTIFS.size()));
			}
		}
	}

	private void ajouterReservation(Instant maintenant, long admin, long espace, long participant,
			Instant debut, String statut, String motif) {
		Instant reference = debut.isBefore(maintenant) ? debut : maintenant;
		Timestamp creeLe = Timestamp.from(reference.minus(6, ChronoUnit.DAYS));
		boolean decidee = !statut.equals("EN_ATTENTE");
		boolean annulee = statut.equals("ANNULEE");
		Timestamp decideLe = decidee ? Timestamp.from(reference.minus(4, ChronoUnit.DAYS)) : null;
		Timestamp annuleeLe = annulee ? Timestamp.from(reference.minus(2, ChronoUnit.DAYS)) : null;
		Timestamp fin = Timestamp.from(debut.plus(1, ChronoUnit.HOURS));
		jdbc.update("""
				INSERT INTO reservations (espace_id, utilisateur_id, debut, fin, motif, statut, cree_le, modifie_le,
				    decide_par, decide_le, motif_decision, annulee_par, annulee_le, motif_annulation)
				SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
				WHERE NOT EXISTS (SELECT 1 FROM blocages WHERE espace_id = ? AND leve_le IS NULL AND fin > ? AND debut < ?)
				ON CONFLICT DO NOTHING
				""", espace, participant, Timestamp.from(debut), fin, "[Démo] " + motif, statut, creeLe,
				annulee ? annuleeLe : decidee ? decideLe : creeLe, decidee ? admin : null, decideLe,
				statut.equals("REFUSEE") ? "Créneau indisponible pour cette activité." : null,
				annulee ? participant : null, annuleeLe, annulee ? "Atelier reporté." : null,
				espace, Timestamp.from(debut), fin);
	}

	private void chargerSignalements(Instant maintenant, long admin, List<Long> participants, List<Long> espaces) {
		List<String> titres = List.of("Vidéoprojecteur sans signal", "Tables à nettoyer", "Porte difficile à refermer",
				"Intermittence du Wi-Fi", "Câble HDMI manquant", "Éclairage du couloir", "Tableau à réparer",
				"Climatisation à vérifier", "Affichage d’orientation", "Micro sans fil à remplacer", "Sol à nettoyer",
				"Chaise instable");
		List<String> categories = List.of("MATERIEL", "PROPRETE", "SECURITE", "AUTRE");
		List<String> statuts = List.of("OUVERT", "EN_COURS", "OUVERT", "RESOLU", "EN_COURS", "FERME");
		for (int i = 0; i < titres.size(); i++) {
			Timestamp creeLe = Timestamp.from(maintenant.minus(i + 2L, ChronoUnit.DAYS));
			Timestamp modifieLe = Timestamp.from(maintenant.minus(i + 1L, ChronoUnit.DAYS));
			String statut = statuts.get(i % statuts.size());
			jdbc.update("""
					INSERT INTO signalements (espace_id, signale_par, categorie, titre, description, statut,
					    traite_par, cree_le, modifie_le, ferme_le) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
					""", espaces.get(i % espaces.size()), participants.get(i % participants.size()),
					categories.get(i % categories.size()), "[Démo] " + titres.get(i),
					"Exemple de signalement pour visualiser le suivi des interventions.", statut,
					statut.equals("OUVERT") ? null : admin, creeLe, modifieLe, statut.equals("FERME") ? modifieLe : null);
		}
	}

	private void chargerAnnonces(Instant maintenant, long admin) {
		Timestamp publiee = Timestamp.from(maintenant.minus(1, ChronoUnit.HOURS));
		Timestamp expire = Timestamp.from(maintenant.plus(21, ChronoUnit.DAYS));
		jdbc.update("""
				INSERT INTO annonces (auteur_id, titre, contenu, public_type, public_valeur, publiee_le, expire_le, cree_le)
				VALUES (?, '[Démo] Forum des clubs', 'Découvrez les activités et les associations du campus.',
				    'CAMPUS', NULL, ?, ?, ?),
				(?, '[Démo] Ateliers de révision', 'Consultez les salles disponibles pour vos séances de travail.',
				    'ROLE', 'ETUDIANT', ?, ?, ?),
				(?, '[Démo] Réunions pédagogiques', 'Pensez à réserver une salle pour votre prochaine réunion.',
				    'ROLE', 'ENSEIGNANT', ?, ?, ?)
				""", admin, publiee, expire, publiee, admin, publiee, expire, publiee, admin, publiee, expire, publiee);
	}
}
