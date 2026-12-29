package com.smartcampus.config.demo;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.model.Utilisateur.Profil;
import com.smartcampus.auth.repository.NiveauRepository;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.Equipement;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.StatutEspace;
import com.smartcampus.room.repository.BatimentRepository;
import com.smartcampus.room.repository.CategorieEspaceRepository;
import com.smartcampus.room.repository.EquipementRepository;
import com.smartcampus.room.repository.EspaceRepository;

/**
 * Données de démonstration : quatre comptes aux mots de passe publics et une dizaine d'espaces.
 * <p>
 * Ce ne sont pas des données de schéma, donc jamais une migration Flyway. Le composant n'existe
 * que si {@code smartcampus.demo-data.enabled=true} (variable SMARTCAMPUS_DEMO_DATA_ENABLED),
 * désactivé par défaut. Les comptes et espaces ne sont chargés que sur les tables vides.
 * L'activité fictive est ajoutée une fois lorsqu'on retrouve les comptes de démo.
 * Avec un profil de production, le démarrage est refusé.
 */
@Component
@ConditionalOnProperty(name = "smartcampus.demo-data.enabled", havingValue = "true")
public class DonneesDemo implements ApplicationRunner {

	public static final String ADMIN = "admin@usms.ma";

	public static final String ENSEIGNANT = "youssef.elamrani@usms.ma";

	public static final String ETUDIANTE = "salma.bennani@usms.ma";

	public static final String ETUDIANT = "omar.idrissi@usms.ma";

	/** Mots de passe publics, documentés dans le README : démonstration uniquement. */
	public static final String MOT_DE_PASSE_ADMIN = "Admin-Demo-2026";

	public static final String MOT_DE_PASSE_ENSEIGNANT = "Prof-Demo-2026";

	public static final String MOT_DE_PASSE_ETUDIANT = "Etudiant-Demo-2026";

	private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

	private final UtilisateurRepository utilisateurs;

	private final EspaceRepository espaces;

	private final EquipementRepository equipements;
	private final CategorieEspaceRepository categories;
	private final BatimentRepository batiments;
	private final NiveauRepository niveaux;

	private final PasswordEncoder passwordEncoder;

	private final Clock clock;

	private final Environment environment;

	private final TransactionTemplate transaction;
	private final ActiviteDemo activite;

	public DonneesDemo(UtilisateurRepository utilisateurs, EspaceRepository espaces,
			EquipementRepository equipements, CategorieEspaceRepository categories, BatimentRepository batiments,
			NiveauRepository niveaux, PasswordEncoder passwordEncoder, Clock clock, Environment environment,
			TransactionTemplate transaction, ActiviteDemo activite) {
		this.utilisateurs = utilisateurs;
		this.espaces = espaces;
		this.equipements = equipements;
		this.categories = categories;
		this.batiments = batiments;
		this.niveaux = niveaux;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.environment = environment;
		this.transaction = transaction;
		this.activite = activite;
	}

	@Override
	public void run(ApplicationArguments args) {
		charger();
	}

	public void charger() {
		if (environment.acceptsProfiles(Profiles.of("prod", "production"))) {
			throw new IllegalStateException("SMARTCAMPUS_DEMO_DATA_ENABLED est actif avec un profil de production : "
					+ "les comptes de démonstration ont des mots de passe publics. Démarrage refusé.");
		}
		transaction.executeWithoutResult(statut -> {
			boolean comptes = chargerComptes();
			boolean lieux = chargerEspaces();
			utilisateurs.flush();
			boolean activites = activite.charger(clock.instant());
			if (comptes || lieux || activites) {
				log.warn("DONNÉES DE DÉMONSTRATION chargées (comptes : {}, espaces : {}, activité : {}). "
						+ "Les mots de passe sont publics : ne jamais activer ce drapeau en production.",
						comptes, lieux, activites);
			}
			else {
				log.info("Données de démonstration : tables déjà remplies, rien n'a été chargé.");
			}
		});
	}

	private boolean chargerComptes() {
		if (utilisateurs.count() > 0) {
			return false;
		}
		Instant maintenant = clock.instant();
		var niveau = niveaux.findByNom("2e année API").orElseThrow();
		utilisateurs.saveAll(List.of(
				new Utilisateur(new Profil(ADMIN, "Nadia", "Tazi", Role.ADMINISTRATEUR,
						null, null, null, null, null, null, null),
						passwordEncoder.encode(MOT_DE_PASSE_ADMIN), false, maintenant),
				new Utilisateur(new Profil(ENSEIGNANT, "Youssef", "El Amrani", Role.ENSEIGNANT,
						"P2026001", null, null, null, "ENS-2026-01", "Professeur", "Informatique"),
						passwordEncoder.encode(MOT_DE_PASSE_ENSEIGNANT), false, maintenant),
				new Utilisateur(new Profil(ETUDIANTE, "Salma", "Bennani", Role.ETUDIANT,
						"E2026001", "R130000001", "Génie informatique", niveau, null, null, null),
						passwordEncoder.encode(MOT_DE_PASSE_ETUDIANT), false, maintenant),
				new Utilisateur(new Profil(ETUDIANT, "Omar", "Idrissi", Role.ETUDIANT,
						"E2026002", "R130000002", "Réseaux et télécommunications", niveau, null, null, null),
						passwordEncoder.encode(MOT_DE_PASSE_ETUDIANT), false, maintenant)));
		return true;
	}

	private boolean chargerEspaces() {
		if (espaces.count() > 0 || equipements.count() > 0) {
			return false;
		}
		Instant maintenant = clock.instant();
		Map<String, Equipement> eq = new LinkedHashMap<>();
		for (Equipement equipement : equipements.saveAll(List.of(new Equipement("VIDEOPROJECTEUR", "Vidéoprojecteur"),
				new Equipement("TABLEAU_BLANC", "Tableau blanc"),
				new Equipement("TABLEAU_INTERACTIF", "Tableau interactif"),
				new Equipement("POSTES_INFORMATIQUES", "Postes informatiques"),
				new Equipement("SONORISATION", "Sonorisation"),
				new Equipement("VISIOCONFERENCE", "Visioconférence"),
				new Equipement("CLIMATISATION", "Climatisation")))) {
			eq.put(equipement.getCode(), equipement);
		}

		espaces.saveAll(List.of(
				espace("A101", "Salle de cours A101", "SALLE_COURS", 40, "Bâtiment A", 1, maintenant, eq,
						"VIDEOPROJECTEUR", "TABLEAU_BLANC"),
				espace("A102", "Salle de cours A102", "SALLE_COURS", 40, "Bâtiment A", 1, maintenant, eq,
						"TABLEAU_BLANC"),
				espace("A201", "Salle de cours A201", "SALLE_COURS", 60, "Bâtiment A", 2, maintenant, eq,
						"VIDEOPROJECTEUR", "TABLEAU_INTERACTIF", "CLIMATISATION"),
				espace("B001", "Salle machines B001", "SALLE_MACHINES", 24, "Bâtiment B", 0, maintenant, eq,
						"POSTES_INFORMATIQUES", "VIDEOPROJECTEUR"),
				espace("B002", "Salle machines B002", "SALLE_MACHINES", 30, "Bâtiment B", 0, maintenant, eq,
						"POSTES_INFORMATIQUES", "VIDEOPROJECTEUR", "CLIMATISATION"),
				espace("B105", "Laboratoire réseaux", "SALLE_MACHINES", 20, "Bâtiment B", 1, maintenant, eq,
						"POSTES_INFORMATIQUES", "TABLEAU_BLANC"),
				espace("AMPHI-1", "Amphithéâtre Ibn Khaldoun", "AMPHI", 250, "Bâtiment C", 0, maintenant,
						eq, "VIDEOPROJECTEUR", "SONORISATION", "CLIMATISATION"),
				espace("AMPHI-2", "Amphithéâtre Al Khawarizmi", "AMPHI", 150, "Bâtiment C", 0, maintenant,
						eq, "VIDEOPROJECTEUR", "SONORISATION"),
				espace("R010", "Salle de réunion R010", "SALLE_REUNION", 12, "Administration", 0,
						maintenant, eq, "VISIOCONFERENCE", "TABLEAU_BLANC"),
				espace("R110", "Salle du conseil", "SALLE_REUNION", 20, "Administration", 1, maintenant, eq,
						"VISIOCONFERENCE", "VIDEOPROJECTEUR", "CLIMATISATION"),
				espace("BIB-1", "Espace de travail en groupe", "BIBLIOTHEQUE", 12, "Bâtiment C", 0, maintenant, eq),
				espace("SP-1", "Terrain multisports", "TERRAIN", 30, "Espaces extérieurs", 0, maintenant, eq),
				espace("BUV-1", "Buvette du campus", "BUVETTE", 35, "Administration", 0, maintenant, eq),
				changerStatut(espace("A103", "Salle de cours A103", "SALLE_COURS", 40, "Bâtiment A",
						1, maintenant, eq), StatutEspace.MAINTENANCE, maintenant),
				changerStatut(espace("C001", "Ancienne salle de cours", "SALLE_COURS", 20, "Bâtiment C",
						0, maintenant, eq), StatutEspace.ARCHIVE, maintenant)));
		return true;
	}

	private Espace espace(String code, String libelle, String type, int capacite, String nomBatiment,
			int etage, Instant maintenant, Map<String, Equipement> catalogue, String... codesEquipements) {
		var categorie = categories.findByCode(type).orElseThrow();
		var batiment = batiments.findByNomIgnoreCase(nomBatiment)
			.orElseGet(() -> batiments.save(new Batiment(nomBatiment)));
		Espace espace = new Espace(code, libelle, categorie, capacite, batiment, etage, maintenant);
		espace.definirEquipements(List.of(codesEquipements).stream().map(catalogue::get).toList());
		return espace;
	}

	private static Espace changerStatut(Espace espace, StatutEspace statut, Instant maintenant) {
		espace.changerStatut(statut, maintenant);
		return espace;
	}

}
