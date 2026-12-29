package com.smartcampus.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.smartcampus.IntegrationTestBase;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.common.audit.ActionAudit;
import com.smartcampus.support.Comptes;
import com.smartcampus.support.HorlogeDeTest;

import jakarta.servlet.http.Cookie;

class AuthControllerTest extends IntegrationTestBase {

	private static final String SALMA = "salma@usms.ma";

	private static final String MAUVAIS = "mauvais-mot-de-passe";

	// ------------------------------------------------------------------ connexion nominale

	@Test
	void uneConnexionReussieOuvreUneSessionEtRenvoieLeProfil() throws Exception {
		comptes.etudiant(SALMA);

		MvcResult resultat = connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isOk())
			.andExpect(jsonPath("$.courriel").value(SALMA))
			.andExpect(jsonPath("$.role").value("ETUDIANT"))
			.andExpect(jsonPath("$.prenom").value("Salma"))
			.andExpect(jsonPath("$.motDePasseHash").doesNotExist())
			.andReturn();

		mvc.perform(get("/api/auth/me").session(session(resultat)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.courriel").value(SALMA))
			.andExpect(jsonPath("$.role").value("ETUDIANT"));
		assertThat(journal.actions()).containsExactly(ActionAudit.CONNEXION_REUSSIE);
	}

	@Test
	void leCourrielEstInsensibleALaCasseALaConnexion() throws Exception {
		comptes.enseignant("prof@usms.ma");

		connexion("  Prof@USMS.ma ", Comptes.MOT_DE_PASSE).andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("ENSEIGNANT"));
	}

	@Test
	void sansSessionMeRepond401EtNon403() throws Exception {
		mvc.perform(get("/api/auth/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"))
			.andExpect(jsonPath("$.path").value("/api/auth/me"));
	}

	@Test
	void uneRouteProtegeeQuelconqueRepond401SansSession() throws Exception {
		mvc.perform(get("/api/nimporte-quoi"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"));
	}

	@Test
	void laDeconnexionInvalideLaSession() throws Exception {
		comptes.etudiant(SALMA);
		MockHttpSession session = session(connexion(SALMA, Comptes.MOT_DE_PASSE).andReturn());

		mvc.perform(post("/api/auth/logout").session(session).with(jetonCsrf())).andExpect(status().isNoContent());

		assertThat(session.isInvalid()).isTrue();
		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
	}

	@Test
	void lIdentifiantDeSessionChangeALaConnexion() throws Exception {
		comptes.etudiant(SALMA);
		MockHttpSession session = new MockHttpSession();
		String avant = session.getId();

		connexion(SALMA, Comptes.MOT_DE_PASSE, session).andExpect(status().isOk());

		assertThat(session.getId()).isNotEqualTo(avant);
		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}

	@Test
	void unCompteDesactiveApresConnexionNEstPlusAuthentifie() throws Exception {
		Utilisateur salma = comptes.etudiant(SALMA);
		MockHttpSession session = session(connexion(SALMA, Comptes.MOT_DE_PASSE).andReturn());

		jdbc.update("UPDATE utilisateurs SET actif = false WHERE id = ?", salma.getId());

		mvc.perform(get("/api/auth/me").session(session))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"));
	}

	// ------------------------------------------------------------------ anti-énumération

	/**
	 * Le test central de l'anti-énumération : avec un mauvais mot de passe, rien dans la réponse
	 * (statut, corps, en-têtes) ne permet de savoir si le compte existe, ni dans quel état il est.
	 */
	@Test
	void unMauvaisMotDePasseDonneUneReponseStrictementIdentiqueQuelQueSoitLeCompte() throws Exception {
		comptes.etudiant("actif@usms.ma");
		comptes.etudiantDesactive("desactive@usms.ma");
		comptes.etudiant("verrouille@usms.ma");
		verrouiller("verrouille@usms.ma");
		assertThat(comptes.parCourriel("verrouille@usms.ma").estVerrouille(horloge.instant())).isTrue();
		assertThat(comptes.parCourriel("desactive@usms.ma").isActif()).isFalse();

		Reponse inconnu = Reponse.de(connexion("inconnu@usms.ma", MAUVAIS));
		Reponse actif = Reponse.de(connexion("actif@usms.ma", MAUVAIS));
		Reponse desactive = Reponse.de(connexion("desactive@usms.ma", MAUVAIS));
		Reponse verrouille = Reponse.de(connexion("verrouille@usms.ma", MAUVAIS));

		assertThat(inconnu.statut()).isEqualTo(401);
		assertThat(inconnu.corps()).contains("\"code\":\"IDENTIFIANTS_INVALIDES\"")
			.doesNotContain("retryAt")
			.doesNotContain("verrouill")
			.doesNotContain("désactiv");
		assertThat(inconnu.entetes()).doesNotContainKey("Retry-After");

		assertThat(actif).isEqualTo(inconnu);
		assertThat(desactive).isEqualTo(inconnu);
		assertThat(verrouille).isEqualTo(inconnu);
	}

	@Test
	void lEchecQuiDeclencheLeVerrouillageNeSeDistinguePasDesAutres() throws Exception {
		comptes.etudiant(SALMA);
		Reponse premier = Reponse.de(connexion(SALMA, MAUVAIS));
		for (int i = 2; i <= 4; i++) {
			connexion(SALMA, MAUVAIS);
		}

		Reponse cinquieme = Reponse.de(connexion(SALMA, MAUVAIS));
		Reponse sixieme = Reponse.de(connexion(SALMA, MAUVAIS));

		assertThat(cinquieme).isEqualTo(premier);
		assertThat(sixieme).isEqualTo(premier);
	}

	@Test
	void lEtatDesactiveNEstReveleQuAvecLeBonMotDePasse() throws Exception {
		comptes.etudiantDesactive(SALMA);

		connexion(SALMA, MAUVAIS).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"));

		MvcResult resultat = connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("COMPTE_DESACTIVE"))
			.andReturn();
		assertThat(resultat.getRequest().getSession(false)).isNull();
	}

	// ------------------------------------------------------------------ verrouillage

	@Test
	void cinqEchecsVerrouillentLeCompteEtLe423NeSortQuAvecLeBonMotDePasse() throws Exception {
		comptes.etudiant(SALMA);

		for (int i = 1; i <= 5; i++) {
			connexion(SALMA, MAUVAIS).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"));
		}

		// Mauvais mot de passe sur un compte verrouillé : toujours 401.
		connexion(SALMA, MAUVAIS).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"))
			.andExpect(header().doesNotExist("Retry-After"));

		// Bon mot de passe : l'état est révélé, avec une durée relative et jamais d'heure locale.
		horloge.avancer(Duration.ofMinutes(5));
		MvcResult resultat = connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isLocked())
			.andExpect(jsonPath("$.code").value("COMPTE_VERROUILLE"))
			.andExpect(jsonPath("$.retryAt").value(HorlogeDeTest.DEPART.plus(Duration.ofMinutes(15)).toString()))
			.andExpect(header().string("Retry-After", "600"))
			.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("dans 10 minutes")))
			.andExpect(jsonPath("$.message").value(not(matchesPattern(".*\\d{1,2}\\s?[:hH]\\s?\\d{2}.*"))))
			.andReturn();
		assertThat(resultat.getRequest().getSession(false)).isNull();
	}

	@Test
	void quatreEchecsNeVerrouillentPasEtUnSuccesRemetLeCompteurAZero() throws Exception {
		Utilisateur salma = comptes.etudiant(SALMA);
		for (int i = 1; i <= 4; i++) {
			connexion(SALMA, MAUVAIS).andExpect(status().isUnauthorized());
		}
		assertThat(comptes.recharger(salma).getTentativesEchouees()).isEqualTo(4);

		connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isOk());

		assertThat(comptes.recharger(salma).getTentativesEchouees()).isZero();
		assertThat(comptes.recharger(salma).getVerrouilleJusquA()).isNull();
	}

	@Test
	void leCompteRedevientUtilisableALaFinDuVerrouillage() throws Exception {
		Utilisateur salma = comptes.etudiant(SALMA);
		verrouiller(SALMA);
		connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isLocked());

		horloge.avancer(Duration.ofMinutes(15));

		connexion(SALMA, Comptes.MOT_DE_PASSE).andExpect(status().isOk());
		assertThat(comptes.recharger(salma).getTentativesEchouees()).isZero();
	}

	@Test
	void leJournalTraceLesEchecsDesLeTroisiemePuisLeVerrouillage() throws Exception {
		comptes.etudiant(SALMA);

		connexion(SALMA, MAUVAIS);
		connexion(SALMA, MAUVAIS);
		assertThat(journal.actions()).isEmpty();

		connexion(SALMA, MAUVAIS);
		assertThat(journal.actions()).containsExactly(ActionAudit.CONNEXION_ECHECS_REPETES);

		connexion(SALMA, MAUVAIS);
		connexion(SALMA, MAUVAIS);
		assertThat(journal.actions()).containsExactly(ActionAudit.CONNEXION_ECHECS_REPETES,
				ActionAudit.CONNEXION_ECHECS_REPETES, ActionAudit.CONNEXION_ECHECS_REPETES,
				ActionAudit.COMPTE_VERROUILLE);
		assertThat(journal.evenements()).allSatisfy(e -> assertThat(e.cible()).isEqualTo(SALMA));
	}

	// ------------------------------------------------------------------ CSRF et validation

	@Test
	void laConnexionSansJetonCsrfEstRefusee() throws Exception {
		comptes.etudiant(SALMA);

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content(corps(SALMA, Comptes.MOT_DE_PASSE)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("JETON_CSRF_INVALIDE"));
	}

	/** Le parcours réel d'une SPA : lire le cookie, le renvoyer en en-tête. */
	@Test
	void leJetonDuCookieRenvoyeEnEnTeteEstAccepteEtRenouveleALaConnexion() throws Exception {
		comptes.etudiant(SALMA);

		MockHttpServletResponse reponseCsrf = mvc.perform(get("/api/auth/csrf"))			.andExpect(status().isNoContent())
			.andReturn()
			.getResponse();
		Cookie cookie = reponseCsrf.getCookie("XSRF-TOKEN");
		assertThat(cookie).isNotNull();
		assertThat(cookie.isHttpOnly()).isFalse();

		MockHttpServletResponse reponseLogin = mvc
			.perform(post("/api/auth/login").cookie(cookie)
				.header("X-XSRF-TOKEN", cookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(corps(SALMA, Comptes.MOT_DE_PASSE)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse();

		List<String> nouveaux = java.util.Arrays.stream(reponseLogin.getCookies())
			.filter(c -> c.getName().equals("XSRF-TOKEN") && c.getMaxAge() != 0)
			.map(Cookie::getValue)
			.toList();
		assertThat(nouveaux).hasSize(1).doesNotContain(cookie.getValue());
	}

	@Test
	void unEnTeteCsrfDifferentDuCookieEstRefuse() throws Exception {
		comptes.etudiant(SALMA);

		mvc.perform(post("/api/auth/login").cookie(new Cookie("XSRF-TOKEN", "valeur-du-cookie"))
			.header("X-XSRF-TOKEN", "autre-valeur")
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(SALMA, Comptes.MOT_DE_PASSE)))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("JETON_CSRF_INVALIDE"));
	}

	@Test
	void unCorpsIncompletDonneUneErreurDeValidationParChamp() throws Exception {
		mvc.perform(post("/api/auth/login").with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"courriel\":\"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION"))
			.andExpect(jsonPath("$.fieldErrors[?(@.field == 'courriel')]").exists())
			.andExpect(jsonPath("$.fieldErrors[?(@.field == 'motDePasse')]").exists());
	}

	@Test
	void unCorpsIllisibleDonneUne400AuFormatCommun() throws Exception {
		mvc.perform(post("/api/auth/login").with(jetonCsrf()).contentType(MediaType.APPLICATION_JSON).content("{"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"))
			.andExpect(jsonPath("$.path").value("/api/auth/login"));
	}

	// ------------------------------------------------------------------ outils

	private ResultActions connexion(String courriel, String motDePasse) throws Exception {
		return connexion(courriel, motDePasse, null);
	}

	private ResultActions connexion(String courriel, String motDePasse, MockHttpSession session) throws Exception {
		var requete = post("/api/auth/login").with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(courriel, motDePasse));
		if (session != null) {
			requete.session(session);
		}
		return mvc.perform(requete);
	}

	private void verrouiller(String courriel) throws Exception {
		for (int i = 0; i < 5; i++) {
			connexion(courriel, MAUVAIS).andExpect(status().isUnauthorized());
		}
	}

	private static String corps(String courriel, String motDePasse) {
		return "{\"courriel\":\"" + courriel + "\",\"motDePasse\":\"" + motDePasse + "\"}";
	}

	private static MockHttpSession session(MvcResult resultat) {
		MockHttpSession session = (MockHttpSession) resultat.getRequest().getSession(false);
		assertThat(session).as("une session doit avoir été créée").isNotNull();
		return session;
	}

	/** Tout ce qu'un client peut observer d'une réponse. */
	private record Reponse(int statut, String corps, Map<String, List<String>> entetes) {

		static Reponse de(ResultActions actions) throws Exception {
			MockHttpServletResponse reponse = actions.andReturn().getResponse();
			Map<String, List<String>> entetes = new TreeMap<>();
			for (String nom : reponse.getHeaderNames()) {
				entetes.put(nom, reponse.getHeaders(nom));
			}
			return new Reponse(reponse.getStatus(), reponse.getContentAsString(StandardCharsets.UTF_8), entetes);
		}

	}

}
