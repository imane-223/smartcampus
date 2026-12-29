package com.smartcampus.room.controller;

import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.smartcampus.IntegrationTestBase;
import com.smartcampus.room.model.Equipement;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.support.Sessions;

class EspaceControllerTest extends IntegrationTestBase {

	private MockHttpSession etudiant;

	private MockHttpSession enseignant;

	private MockHttpSession admin;

	private Equipement videoprojecteur;

	private Espace salleCours;

	private Espace salleMachines;

	private Espace amphi;

	private Espace salleReunion;

	private Espace enTravaux;

	@BeforeEach
	void preparer() {
		etudiant = Sessions.de(comptes.etudiant("salma@usms.ma"));
		enseignant = Sessions.de(comptes.enseignant("prof@usms.ma"));
		admin = Sessions.de(comptes.administrateur("admin@usms.ma"));

		videoprojecteur = lieux.equipement("VIDEOPROJECTEUR", "Vidéoprojecteur");
		Equipement tableau = lieux.equipement("TABLEAU_BLANC", "Tableau blanc");
		salleCours = lieux.espace("A101", TypeEspace.SALLE_COURS, 40, "Bâtiment A", videoprojecteur, tableau);
		salleMachines = lieux.espace("B001", TypeEspace.SALLE_MACHINES, 24, "Bâtiment B");
		amphi = lieux.espace("AMPHI-1", TypeEspace.AMPHI, 250, "Bâtiment C", videoprojecteur);
		salleReunion = lieux.espace("R010", TypeEspace.SALLE_REUNION, 12, "Administration");
		enTravaux = lieux.espaceInactif("A103", TypeEspace.SALLE_COURS);
	}

	// ------------------------------------------------------------------ lecture

	@Test
	void sansSessionLaListeRepond401() throws Exception {
		mvc.perform(get("/api/espaces"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"));
	}

	@Test
	void laListeEstPagineeTrieeParCodeEtPorteLesEquipements() throws Exception {
		mvc.perform(get("/api/espaces").session(enseignant))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].code").value(contains("A101", "AMPHI-1", "B001", "R010")))
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.totalElements").value(4))
			.andExpect(jsonPath("$.content[0].equipements[*].code")
				.value(contains("TABLEAU_BLANC", "VIDEOPROJECTEUR")))
			.andExpect(jsonPath("$.content[0].capacite").value(40))
			.andExpect(jsonPath("$.content[0].batiment").value("Bâtiment A"));

		mvc.perform(get("/api/espaces").param("size", "3").param("page", "1").session(enseignant))
			.andExpect(jsonPath("$.content[*].code").value(contains("R010")))
			.andExpect(jsonPath("$.totalElements").value(4));
	}

	@Test
	void unEtudiantPeutDemanderUnAmphitheatreOuUneSalleMachines() throws Exception {
		mvc.perform(get("/api/espaces").session(etudiant))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].code").value(contains("A101", "AMPHI-1", "B001", "R010")))
			.andExpect(jsonPath("$.content[*].reservableParMoi").value(contains(true, true, true, true)));

		mvc.perform(get("/api/espaces/{id}", amphi.getId()).session(etudiant))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.reservableParMoi").value(true));
	}

	@Test
	void unEnseignantPeutToutReserver() throws Exception {
		mvc.perform(get("/api/espaces").session(enseignant))
			.andExpect(jsonPath("$.content[*].reservableParMoi").value(contains(true, true, true, true)));
	}

	@Test
	void lesFiltresSeCombinent() throws Exception {
		mvc.perform(get("/api/espaces").param("type", "AMPHI").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("AMPHI-1")));
		mvc.perform(get("/api/espaces").param("capaciteMin", "40").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("A101", "AMPHI-1")));
		mvc.perform(get("/api/espaces").param("batiment", "bâtiment b").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("B001")));
		mvc.perform(get("/api/espaces").param("q", "amphi").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("AMPHI-1")));
		mvc.perform(get("/api/espaces").param("type", "SALLE_COURS").param("capaciteMin", "100").session(etudiant))
			.andExpect(jsonPath("$.content").value(hasSize(0)))
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void leFiltreParEquipementExigeTousLesEquipementsDemandes() throws Exception {
		String projecteur = videoprojecteur.getId().toString();
		String tableau = jdbc.queryForObject("SELECT id FROM equipements WHERE code = 'TABLEAU_BLANC'", String.class);

		mvc.perform(get("/api/espaces").param("equipementIds", projecteur).session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("A101", "AMPHI-1")))
			.andExpect(jsonPath("$.totalElements").value(2));
		mvc.perform(get("/api/espaces").param("equipementIds", projecteur + "," + tableau).session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("A101")))
			.andExpect(jsonPath("$.content[0].equipements").value(hasSize(2)));
		mvc.perform(get("/api/espaces").param("equipementIds", projecteur).param("capaciteMin", "100").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("AMPHI-1")));
		mvc.perform(get("/api/espaces").param("equipementIds", "999999").session(etudiant))
			.andExpect(jsonPath("$.totalElements").value(0));
		mvc.perform(get("/api/espaces").param("equipementIds", "").session(etudiant))
			.andExpect(jsonPath("$.totalElements").value(4));
	}

	@Test
	void lesJokersSaisisDansLaRechercheSontPrisLitteralement() throws Exception {
		mvc.perform(get("/api/espaces").param("q", "%").session(etudiant))
			.andExpect(jsonPath("$.content").value(hasSize(0)));
		mvc.perform(get("/api/espaces").param("q", "A_01").session(etudiant))
			.andExpect(jsonPath("$.content").value(hasSize(0)));
	}

	@Test
	void unTypeInconnuDonneUne400AuFormatCommun() throws Exception {
		mvc.perform(get("/api/espaces").param("type", "PISCINE").session(etudiant))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
	}

	@Test
	void laListeDesBatimentsNeContientQueCeuxDesEspacesActifs() throws Exception {
		Espace annexe = lieux.espace("Z900", TypeEspace.SALLE_COURS, 20, "Annexe fermée");
		jdbc.update("UPDATE espaces SET statut = 'ARCHIVE' WHERE id = ?", annexe.getId());

		mvc.perform(get("/api/espaces/batiments").session(etudiant))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").value(contains("Administration", "Bâtiment A", "Bâtiment B", "Bâtiment C")));
	}

	// ------------------------------------------------------------------ espaces inactifs

	@Test
	void unEspaceInactifEstInvisiblePourUnNonAdministrateur() throws Exception {
		mvc.perform(get("/api/espaces").param("inclureInactifs", "true").session(etudiant))
			.andExpect(jsonPath("$.content[*].code").value(contains("A101", "AMPHI-1", "B001", "R010")));
		mvc.perform(get("/api/espaces").param("inclureInactifs", "true").session(enseignant))
			.andExpect(jsonPath("$.totalElements").value(4));

		mvc.perform(get("/api/espaces/{id}", enTravaux.getId()).session(etudiant))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("INTROUVABLE"));
	}

	@Test
	void lAdministrateurVoitLesInactifsSurDemandeEtIlsNeSontPasReservables() throws Exception {
		mvc.perform(get("/api/espaces").session(admin)).andExpect(jsonPath("$.totalElements").value(4));

		mvc.perform(get("/api/espaces").param("inclureInactifs", "true").session(admin))
			.andExpect(jsonPath("$.totalElements").value(5))
			.andExpect(jsonPath("$.content[?(@.code == 'A103')].actif").value(contains(false)))
			.andExpect(jsonPath("$.content[?(@.code == 'A103')].reservableParMoi").value(contains(false)));

		mvc.perform(get("/api/espaces/{id}", enTravaux.getId()).session(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.motifNonReservable").value("Cet espace est archivé."));
	}

	@Test
	void unEspaceInexistantDonne404() throws Exception {
		mvc.perform(get("/api/espaces/{id}", 999_999).session(admin))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("INTROUVABLE"));
	}

	// ------------------------------------------------------------------ administration

	@Test
	void lAdministrateurCreeUnEspaceAvecSesEquipements() throws Exception {
		mvc.perform(post("/api/espaces").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps("a205", "Salle A205", "SALLE_COURS", 35, "[" + videoprojecteur.getId() + "]")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.code").value("A205"))
			.andExpect(jsonPath("$.actif").value(true))
			.andExpect(jsonPath("$.equipements[*].code").value(contains("VIDEOPROJECTEUR")))
			.andExpect(jsonPath("$.reservableParMoi").value(true));

		mvc.perform(get("/api/espaces").param("q", "A205").session(etudiant))
			.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void seulLAdministrateurPeutCreerOuModifierUnEspace() throws Exception {
		for (MockHttpSession session : new MockHttpSession[] { etudiant, enseignant }) {
			mvc.perform(post("/api/espaces").session(session)
				.with(jetonCsrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(corps("A205", "Salle A205", "SALLE_COURS", 35, "[]")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCES_REFUSE"));

			mvc.perform(put("/api/espaces/{id}", salleCours.getId()).session(session)
				.with(jetonCsrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(corps("A101", "Détourné", "SALLE_COURS", 1, "[]")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
		}

		assertThat(jdbc.queryForObject("SELECT count(*) FROM espaces", Integer.class)).isEqualTo(5);
		assertThat(jdbc.queryForObject("SELECT libelle FROM espaces WHERE code = 'A101'", String.class))
			.isEqualTo("Espace A101");
	}

	@Test
	void laCreationExigeUnJetonCsrfMemePourUnAdministrateur() throws Exception {
		mvc.perform(post("/api/espaces").session(admin)
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps("A205", "Salle A205", "SALLE_COURS", 35, "[]")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("JETON_CSRF_INVALIDE"));
	}

	@Test
	void unCodeDejaPrisEstRefuseEn409QuelleQueSoitLaCasse() throws Exception {
		mvc.perform(post("/api/espaces").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps("a101", "Doublon", "SALLE_COURS", 35, "[]")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CODE_ESPACE_DEJA_UTILISE"));
	}

	@Test
	void lesChampsInvalidesSontSignalesUnParUn() throws Exception {
		mvc.perform(post("/api/espaces").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"A 205\",\"libelle\":\"\",\"capacite\":0,\"batiment\":\"Bâtiment A\",\"etage\":1}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION"))
			.andExpect(jsonPath("$.fieldErrors[*].field")
				.value(containsInAnyOrder("code", "libelle", "capacite")));
	}

	@Test
	void unEquipementInconnuEstRefuse() throws Exception {
		mvc.perform(post("/api/espaces").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps("A205", "Salle A205", "SALLE_COURS", 35, "[999999]")))
			.andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("EQUIPEMENT_INCONNU"));
	}

	@Test
	void lAdministrateurModifieEtDesactiveUnEspace() throws Exception {
		String desactive = """
				{"code":"A101","libelle":"Salle A101 rénovée","type":"SALLE_COURS","capacite":48,
				 "batiment":"Bâtiment A","etage":1,"actif":false,"equipementIds":[]}
				""";

		mvc.perform(put("/api/espaces/{id}", salleCours.getId()).session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(desactive))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.libelle").value("Salle A101 rénovée"))
			.andExpect(jsonPath("$.capacite").value(48))
			.andExpect(jsonPath("$.actif").value(false))
			.andExpect(jsonPath("$.equipements").value(hasSize(0)));

		mvc.perform(get("/api/espaces/{id}", salleCours.getId()).session(etudiant)).andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("SELECT count(*) FROM espace_equipement WHERE espace_id = ?", Integer.class,
				salleCours.getId()))
			.isZero();
	}

	@Test
	void modifierVersLeCodeDUnAutreEspaceEstRefuse() throws Exception {
		mvc.perform(put("/api/espaces/{id}", salleReunion.getId()).session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps("B001", "Salle", "SALLE_REUNION", 12, "[]")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CODE_ESPACE_DEJA_UTILISE"));

		assertThat(salleMachines.getCode()).isEqualTo("B001");
	}

	// ------------------------------------------------------------------ équipements

	@Test
	void toutUtilisateurConnecteListeLesEquipementsMaisSeulLAdministrateurEnCree() throws Exception {
		mvc.perform(get("/api/equipements").session(etudiant))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].code").value(contains("TABLEAU_BLANC", "VIDEOPROJECTEUR")));

		String corps = "{\"code\":\"sonorisation\",\"libelle\":\"Sonorisation\"}";
		mvc.perform(post("/api/equipements").session(enseignant)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps)).andExpect(status().isForbidden());
		mvc.perform(post("/api/equipements").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps)).andExpect(status().isCreated()).andExpect(jsonPath("$.code").value("SONORISATION"));
		mvc.perform(post("/api/equipements").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CODE_EQUIPEMENT_DEJA_UTILISE"));
	}

	// ------------------------------------------------------------------ contraintes de la base

	@Test
	void laBaseRefuseUneCapaciteNulleUneCategorieInconnueEtUnCodeEnDouble() {
		String insert = """
				INSERT INTO espaces (code, libelle, categorie_id, capacite, batiment_id)
				VALUES (?, 'x', ?, ?, (SELECT id FROM batiments WHERE nom = 'Bâtiment A'))
				""";
		Long categorie = jdbc.queryForObject("SELECT id FROM categories_espaces WHERE code = 'SALLE_COURS'", Long.class);
		assertThatThrownBy(() -> jdbc.update(insert, "Z1", categorie, 0))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_espaces_capacite");
		assertThatThrownBy(() -> jdbc.update(insert, "Z1", -1, 20))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("espaces_categorie_id_fkey");
		assertThatThrownBy(() -> jdbc.update(insert, "A101", categorie, 20))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uq_espaces_code");
	}

	private static String corps(String code, String libelle, String type, int capacite, String equipementIds) {
		return """
				{"code":"%s","libelle":"%s","type":"%s","capacite":%d,"batiment":"Bâtiment A","etage":2,
				 "equipementIds":%s}
				""".formatted(code, libelle, type, capacite, equipementIds);
	}

}
