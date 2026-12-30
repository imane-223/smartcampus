package com.smartcampus.config.demo;

import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import com.smartcampus.IntegrationTestBase;
import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.auth.repository.NiveauRepository;
import com.smartcampus.room.repository.BatimentRepository;
import com.smartcampus.room.repository.CategorieEspaceRepository;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.room.repository.EquipementRepository;
import com.smartcampus.room.repository.EspaceRepository;

class DonneesDemoTest extends IntegrationTestBase {

	@Autowired
	ApplicationContext context;

	@Autowired
	Environment environment;

	@Autowired
	UtilisateurRepository utilisateurs;

	@Autowired
	EspaceRepository espaces;

	@Autowired
	EquipementRepository equipements;

	@Autowired
	NiveauRepository niveaux;

	@Autowired
	BatimentRepository batiments;

	@Autowired
	CategorieEspaceRepository categories;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	Clock clock;

	@Autowired
	TransactionTemplate transaction;

	@Autowired
	ActiviteDemo activite;

	@Test
	void leChargeurNExistePasTantQueLeDrapeauNEstPasActive() {
		assertThat(environment.getProperty("smartcampus.demo-data.enabled")).isEqualTo("false");
		assertThat(context.getBeansOfType(DonneesDemo.class)).isEmpty();
	}

	@Test
	void leChargementCreeQuatreComptesEtUneDizaineDEspacesVaries() {
		chargeur(new MockEnvironment()).charger();

		List<String> roles = jdbc.queryForList("SELECT role FROM utilisateurs ORDER BY role", String.class);
		assertThat(roles).containsExactly("ADMINISTRATEUR", "ENSEIGNANT", "ETUDIANT", "ETUDIANT");

		assertThat(jdbc.queryForObject("SELECT count(*) FROM espaces WHERE statut = 'ACTIF'", Integer.class))
			.isGreaterThanOrEqualTo(10);
		List<String> types = jdbc.queryForList(
				"SELECT DISTINCT c.code FROM espaces e JOIN categories_espaces c ON c.id = e.categorie_id", String.class);
		assertThat(types).containsExactlyInAnyOrder("SALLE_COURS", "SALLE_MACHINES", "AMPHI", "SALLE_REUNION",
				"BIBLIOTHEQUE", "TERRAIN", "BUVETTE");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM espace_equipement", Integer.class)).isPositive();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations", Integer.class)).isGreaterThan(70);
		assertThat(jdbc.queryForList("SELECT DISTINCT statut FROM reservations", String.class))
			.containsExactlyInAnyOrder("EN_ATTENTE", "CONFIRMEE", "REFUSEE", "ANNULEE");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM signalements", Integer.class)).isEqualTo(12);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM annonces", Integer.class)).isEqualTo(3);
	}

	@Test
	void lesDonneesAfficheesNePortentPasLaMentionDemo() {
		chargeur(new MockEnvironment()).charger();

		assertThat(jdbc.queryForList("""
				SELECT motif FROM reservations UNION ALL SELECT titre FROM signalements
				UNION ALL SELECT titre FROM annonces
				UNION ALL SELECT concat_ws(' ', code_massar, code_enseignant) FROM utilisateurs
				""", String.class)).isNotEmpty().noneMatch(texte -> texte.toLowerCase().matches(".*d[ée]mo.*"));
	}

	@Test
	void lesMotsDePasseDocumentesPermettentDeSeConnecter() throws Exception {
		chargeur(new MockEnvironment()).charger();

		connexion(DonneesDemo.ADMIN, DonneesDemo.MOT_DE_PASSE_ADMIN, "ADMINISTRATEUR");
		connexion(DonneesDemo.ENSEIGNANT, DonneesDemo.MOT_DE_PASSE_ENSEIGNANT, "ENSEIGNANT");
		connexion(DonneesDemo.ETUDIANTE, DonneesDemo.MOT_DE_PASSE_ETUDIANT, "ETUDIANT");
		connexion(DonneesDemo.ETUDIANT, DonneesDemo.MOT_DE_PASSE_ETUDIANT, "ETUDIANT");
	}

	@Test
	void unSecondChargementNeDupliqueRien() {
		DonneesDemo chargeur = chargeur(new MockEnvironment());
		chargeur.charger();
		long comptesAvant = utilisateurs.count();
		long espacesAvant = espaces.count();
		long reservationsAvant = jdbc.queryForObject("SELECT count(*) FROM reservations", Long.class);

		chargeur.charger();

		assertThat(utilisateurs.count()).isEqualTo(comptesAvant);
		assertThat(espaces.count()).isEqualTo(espacesAvant);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations", Long.class)).isEqualTo(reservationsAvant);
	}

	@Test
	void rienNEstAjouteADesTablesDejaRemplies() {
		comptes.etudiant("existant@usms.ma");
		lieux.espace("EXISTANT", TypeEspace.SALLE_COURS, 10, "Bâtiment A");

		chargeur(new MockEnvironment()).charger();

		assertThat(utilisateurs.count()).isEqualTo(1);
		assertThat(espaces.count()).isEqualTo(1);
	}

	@Test
	void leChargementEstRefuseAvecUnProfilDeProduction() {
		for (String profil : List.of("prod", "production")) {
			MockEnvironment production = new MockEnvironment();
			production.setActiveProfiles(profil);

			assertThatThrownBy(() -> chargeur(production).charger()).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("production");
		}
		assertThat(utilisateurs.count()).isZero();
		assertThat(espaces.count()).isZero();
	}

	private DonneesDemo chargeur(Environment env) {
		return new DonneesDemo(utilisateurs, espaces, equipements, categories, batiments, niveaux,
				passwordEncoder, clock, env, transaction, activite);
	}

	private void connexion(String courriel, String motDePasse, String role) throws Exception {
		mvc.perform(post("/api/auth/login").with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"courriel\":\"" + courriel + "\",\"motDePasse\":\"" + motDePasse + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value(role));
	}

}
