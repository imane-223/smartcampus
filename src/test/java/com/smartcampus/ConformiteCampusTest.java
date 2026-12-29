package com.smartcampus;

import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.support.Sessions;

class ConformiteCampusTest extends IntegrationTestBase {

	private MockHttpSession admin;
	private MockHttpSession etudiant;
	private MockHttpSession prof;

	@BeforeEach
	void comptesDeTest() {
		admin = Sessions.de(comptes.administrateur("admin@usms.ma"));
		etudiant = Sessions.de(comptes.etudiant("etudiant@usms.ma"));
		prof = Sessions.de(comptes.enseignant("prof@usms.ma"));
	}

	@Test
	void lesCategoriesEtBatimentsRestentModifiablesEtSontProtegesQuandIlsSontUtilises() throws Exception {
		String nouvelleCategorie = """
				{"code":"ATELIER_NUM","nom":"Atelier numérique"}
				""";
		executer(post("/api/categories-espaces"), etudiant, nouvelleCategorie).andExpect(status().isForbidden());
		long categorie = id(executer(post("/api/categories-espaces"), admin, nouvelleCategorie));
		long batiment = id(executer(post("/api/batiments"), admin, "{\"nom\":\"Pavillon D\"}"));
		id(executer(post("/api/espaces"), admin, """
				{"code":"D101","libelle":"Atelier D101","categorieId":%d,"batimentId":%d,
				 "capacite":20,"etage":0,"statut":"MAINTENANCE","equipementIds":[]}
				""".formatted(categorie, batiment)));
		executer(put("/api/categories-espaces/{id}", categorie), admin, """
				{"code":"ATELIER","nom":"Atelier pédagogique"}
				""").andExpect(status().isOk());
		executer(put("/api/batiments/{id}", batiment), admin, "{\"nom\":\"Pavillon nord\"}").andExpect(status().isOk());

		mvc.perform(get("/api/espaces").session(etudiant).param("categorieId", Long.toString(categorie))
			.param("batimentId", Long.toString(batiment)).param("statut", "MAINTENANCE"))
			.andExpect(status().isOk()).andExpect(jsonPath("$.content[0].categorie").value("Atelier pédagogique"))
			.andExpect(jsonPath("$.content[0].batiment").value("Pavillon nord"))
			.andExpect(jsonPath("$.content[0].reservableParMoi").value(false));

		executer(delete("/api/batiments/{id}", batiment), admin, null)
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BATIMENT_UTILISE"));
		executer(delete("/api/categories-espaces/{id}", categorie), admin, null)
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORIE_UTILISEE"));
		long libre = id(executer(post("/api/batiments"), admin, "{\"nom\":\"Pavillon libre\"}"));
		long autreCategorie = id(executer(post("/api/categories-espaces"), admin, """
				{"code":"FOYER","nom":"Foyer"}
				"""));
		executer(delete("/api/batiments/{id}", libre), admin, null).andExpect(status().isNoContent());
		executer(delete("/api/categories-espaces/{id}", autreCategorie), admin, null).andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("SELECT count(*) FROM batiments WHERE id = ?", Integer.class, libre)).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM categories_espaces WHERE id = ?", Integer.class,
				autreCategorie)).isZero();
	}

	@Test
	void leChangementDeRoleInvalideLaSessionEtLeCsvCreeLesComptes() throws Exception {
		Long compte = jdbc.queryForObject("SELECT id FROM utilisateurs WHERE courriel = 'etudiant@usms.ma'", Long.class);
		executer(put("/api/utilisateurs/{id}", compte), admin, """
				{"courriel":"etudiant@usms.ma","prenom":"Salma","nom":"Bennani","role":"ENSEIGNANT","actif":true,
				 "numero":"P002","codeEnseignant":"ENS002","grade":"Professeur","specialite":"Informatique"}
				""").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ENSEIGNANT"));
		mvc.perform(get("/api/espaces").session(etudiant)).andExpect(status().isUnauthorized());

		String csv = """
				{"csv":"courriel;prenom;nom;role;numero;codeMassar;filiere;niveau;codeEnseignant;grade;specialite\\n
				import@usms.ma;Dina;Test;ETUDIANT;E42;MASSAR42;Informatique;2e année API;;;"}""".replace("\n", "");
		String reponse = executer(post("/api/utilisateurs/import"), admin, csv).andExpect(status().isCreated())
			.andExpect(jsonPath("$[0].courriel").value("import@usms.ma"))
			.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		String motDePasse = JsonPath.read(reponse, "$[0].motDePasseTemporaire");
		var connexion = executer(post("/api/auth/login"), null,
				"{\"courriel\":\"import@usms.ma\",\"motDePasse\":\"" + motDePasse + "\"}")
			.andExpect(status().isOk()).andExpect(jsonPath("$.changerMotDePasse").value(true)).andReturn();
		var session = (MockHttpSession) connexion.getRequest().getSession(false);
		mvc.perform(get("/api/espaces").session(session)).andExpect(status().isForbidden());
		executer(post("/api/auth/mot-de-passe"), session, """
				{"actuel":"%s","nouveau":"MotDePasse-De-Test-2026"}
				""".formatted(motDePasse)).andExpect(status().isOk())
			.andExpect(jsonPath("$.changerMotDePasse").value(false));
		mvc.perform(get("/api/espaces").session(session)).andExpect(status().isOk());
	}

	@Test
	void unSignalementEstPriveEtLesAnnoncesSuiventLePublicEtLExpiration() throws Exception {
		var salle = lieux.espace("A101", TypeEspace.SALLE_COURS, 20, "Pavillon");
		long signalement = id(executer(post("/api/signalements"), etudiant, """
				{"espaceId":%d,"categorie":"MATERIEL","titre":"Projecteur","description":"Le projecteur ne s’allume pas."}
				""".formatted(salle.getId())));
		mvc.perform(get("/api/signalements/{id}", signalement).session(prof)).andExpect(status().isNotFound());
		executer(put("/api/signalements/{id}/statut", signalement), admin, "{\"statut\":\"EN_COURS\"}")
			.andExpect(status().isOk());
		executer(post("/api/signalements/{id}/commentaires", signalement), admin, "{\"contenu\":\"Intervention prévue\"}")
			.andExpect(status().isNoContent());
		mvc.perform(get("/api/signalements/{id}", signalement).session(etudiant))
			.andExpect(jsonPath("$.signalement.statut").value("EN_COURS"))
			.andExpect(jsonPath("$.commentaires[0].contenu").value("Intervention prévue"));
		mvc.perform(get("/api/notifications").session(etudiant)).andExpect(jsonPath("$.totalElements").value(2));

		id(executer(post("/api/annonces"), admin, """
				{"titre":"Annonce étudiants","contenu":"Information","publicRole":"ETUDIANT","expireLe":"%s"}
				""".formatted(horloge.instant().plus(Duration.ofHours(1)))));
		mvc.perform(get("/api/annonces").session(etudiant)).andExpect(jsonPath("$.totalElements").value(1));
		mvc.perform(get("/api/annonces").session(prof)).andExpect(jsonPath("$.totalElements").value(0));
		horloge.avancer(Duration.ofHours(1));
		mvc.perform(get("/api/annonces").session(etudiant)).andExpect(jsonPath("$.totalElements").value(0));

		mvc.perform(get("/api/statistiques").session(admin)).andExpect(jsonPath("$.signalementsOuverts").value(1));
		mvc.perform(get("/api/statistiques/export").session(prof)).andExpect(status().isForbidden());
		mvc.perform(get("/api/statistiques/export").session(admin)).andExpect(status().isOk())
			.andExpect(header().string("Content-Disposition", "attachment; filename=\"smartcampus-statistiques.csv\""));
	}

	@Test
	void seulsLesDestinatairesPeuventTelechargerLaFicheEtLAdminPeutLaRetirer() throws Exception {
		byte[] pdf = "%PDF-1.7\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
		var fiche = new MockMultipartFile("fiche", "programme.pdf", "application/pdf", pdf);
		var saisie = new MockMultipartFile("annonce", "", MediaType.APPLICATION_JSON_VALUE, """
				{"titre":"Programme","contenu":"Information","publicRole":"ETUDIANT","expireLe":"%s"}
				""".formatted(horloge.instant().plus(Duration.ofHours(1))).getBytes(StandardCharsets.UTF_8));
		mvc.perform(multipart("/api/annonces").file(saisie).file(fiche).session(etudiant).with(jetonCsrf()))
			.andExpect(status().isForbidden());
		var fauxPdf = new MockMultipartFile("fiche", "programme.pdf", "application/pdf", "<html>faux PDF</html>".getBytes());
		mvc.perform(multipart("/api/annonces").file(saisie).file(fauxPdf).session(admin).with(jetonCsrf()))
			.andExpect(status().isBadRequest());
		assertThat(jdbc.queryForObject("SELECT count(*) FROM annonces", Integer.class)).isZero();
		long annonce = id(mvc.perform(multipart("/api/annonces").file(saisie).file(fiche).session(admin).with(jetonCsrf()))
			.andExpect(jsonPath("$.ficheNom").value("programme.pdf")));

		mvc.perform(get("/api/annonces/{id}/fiche", annonce)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/annonces/{id}/fiche", annonce).session(prof)).andExpect(status().isNotFound());
		mvc.perform(get("/api/annonces/{id}/fiche", annonce).session(etudiant)).andExpect(status().isOk())
			.andExpect(content().bytes(pdf)).andExpect(header().string("Cache-Control", "no-store"));
		executer(put("/api/annonces/{id}", annonce), admin, new String(saisie.getBytes(), StandardCharsets.UTF_8))
			.andExpect(status().isOk()).andExpect(jsonPath("$.ficheNom").value("programme.pdf"));
		mvc.perform(multipart(HttpMethod.PUT, "/api/annonces/{id}", annonce).file(saisie)
			.param("retirerFiche", "true").session(admin).with(jetonCsrf()))
			.andExpect(status().isOk()).andExpect(jsonPath("$.ficheNom").isEmpty());
		mvc.perform(get("/api/annonces/{id}/fiche", annonce).session(etudiant)).andExpect(status().isNotFound());
	}

	@Test
	void lesParametresSontAppliquesImmediatementEtReservesALAdministration() throws Exception {
		String parametres = """
				{"ouverture":"08:00","fermeture":"20:00","joursOuverts":["MONDAY","TUESDAY","WEDNESDAY",
				  "THURSDAY","FRIDAY","SATURDAY"],"delaiDemandeMinutes":540,"delaiAnnulationMinutes":1440,
				  "horizonJours":30,"granulariteMinutes":15,"dureeMinMinutes":30,
				  "maxEtudiantMinutes":120,"maxEnseignantMinutes":240,"maxAdminMinutes":240}
				""";
		executer(put("/api/parametres/reservation"), etudiant, parametres).andExpect(status().isForbidden());
		executer(put("/api/parametres/reservation"), admin, parametres.replace("08:00", "08:05"))
			.andExpect(status().is(422)).andExpect(jsonPath("$.code").value("PARAMETRES_INCOHERENTS"));
		executer(put("/api/parametres/reservation"), admin, parametres).andExpect(status().isOk());
		mvc.perform(get("/api/reservations/regles").session(etudiant)).andExpect(status().isOk())
			.andExpect(jsonPath("$.delaiDemandeMinutes").value(540));
		assertThat(jdbc.queryForObject("SELECT valeur FROM parametres WHERE cle = 'reservation.demande'", String.class))
			.isEqualTo("540");
	}

	private ResultActions executer(MockHttpServletRequestBuilder builder, MockHttpSession session, String corps)
			throws Exception {
		builder.with(jetonCsrf());
		if (session != null) builder.session(session);
		if (corps != null) builder.contentType(MediaType.APPLICATION_JSON).content(corps);
		return mvc.perform(builder);
	}

	private static long id(ResultActions resultat) throws Exception {
		String contenu = resultat.andExpect(status().isCreated()).andReturn().getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return ((Number) JsonPath.read(contenu, "$.id")).longValue();
	}
}
