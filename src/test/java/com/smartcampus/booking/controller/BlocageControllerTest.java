package com.smartcampus.booking.controller;

import static com.smartcampus.support.Creneaux.local;
import static com.smartcampus.support.Creneaux.mardi;
import static com.smartcampus.support.Creneaux.mercredi;
import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.smartcampus.IntegrationTestBase;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.support.Sessions;

class BlocageControllerTest extends IntegrationTestBase {

	private MockHttpSession salma;

	private MockHttpSession enseignant;

	private MockHttpSession admin;

	private Espace salle;

	private Espace autreSalle;

	@BeforeEach
	void preparer() {
		salma = Sessions.de(comptes.etudiant("salma@usms.ma"));
		enseignant = Sessions.de(comptes.enseignant("prof@usms.ma"));
		admin = Sessions.de(comptes.administrateur("admin@usms.ma"));
		salle = lieux.espace("A101", TypeEspace.SALLE_COURS, 40, "Bâtiment A");
		autreSalle = lieux.espace("A102", TypeEspace.SALLE_COURS, 40, "Bâtiment A");
	}

	@Test
	void lApercuPrecedeLAnnulationAutomatiqueEtLaNotification() throws Exception {
		long reservation = reserver(salma, salle, mardi(10, 0), mardi(11, 0));
		long autre = reserver(enseignant, autreSalle, mardi(10, 0), mardi(11, 0));

		mvc.perform(get("/api/blocages/apercu").session(admin)
			.param("espaceId", salle.getId().toString()).param("debut", mardi(9, 0).toString())
			.param("fin", mardi(12, 0).toString())).andExpect(status().isOk())
			.andExpect(jsonPath("$[0].statut").value("CONFIRMEE"));
		bloquer(admin, salle, mardi(9, 0), mardi(12, 0), "Travaux").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("IMPACT_BLOCAGE_MODIFIE"));

		String corps = corps(salle, mardi(9, 0), mardi(12, 0), "Travaux");
		corps = corps.substring(0, corps.length() - 1) + ",\"reservationsConfirmees\":[" + reservation + "]}";
		long id = idDe(mvc.perform(post("/api/blocages").session(admin).with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON).content(corps))
			.andExpect(jsonPath("$.reservationsConcernees[0].motifAnnulation").value("Salle bloquée")));

		mvc.perform(get("/api/blocages/{id}", id).session(admin)).andExpect(status().isOk())
			.andExpect(jsonPath("$.reservationsConcernees[0].statut").value("ANNULEE"));
		assertThat(jdbc.queryForObject("SELECT statut FROM reservations WHERE id = ?", String.class, autre))
			.isEqualTo("CONFIRMEE");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE objet_id = ?", Integer.class, reservation))
			.isEqualTo(2);
	}

	@Test
	void deuxBlocagesActifsNePeuventPasSeChevaucher() throws Exception {
		bloquer(admin, salle, mardi(9, 0), mardi(12, 0), "Travaux").andExpect(status().isCreated());
		bloquer(admin, salle, mardi(11, 0), mardi(13, 0), "Autres travaux").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("BLOCAGE_CHEVAUCHEMENT"));
		bloquer(admin, salle, mardi(12, 0), mardi(13, 0), "Autres travaux").andExpect(status().isCreated());
	}

	@Test
	void aucuneNouvelleReservationSurUnCreneauBloque() throws Exception {
		bloquer(admin, salle, mardi(12, 0), mardi(16, 0), "Nettoyage").andExpect(status().isCreated());

		for (Instant[] creneau : new Instant[][] { { mardi(12, 0), mardi(13, 0) }, { mardi(11, 0), mardi(12, 30) },
				{ mardi(15, 30), mardi(16, 30) } }) {
			tenterDeReserver(salma, salle, creneau[0], creneau[1]).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ESPACE_BLOQUE"));
		}
		// Même l'administrateur ne réserve pas un créneau bloqué.
		tenterDeReserver(admin, salle, mardi(12, 0), mardi(13, 0)).andExpect(status().isConflict());

		// Les créneaux qui touchent le blocage, et les autres espaces, restent libres.
		tenterDeReserver(salma, salle, mardi(11, 0), mardi(12, 0)).andExpect(status().isCreated());
		tenterDeReserver(salma, salle, mardi(16, 0), mardi(17, 0)).andExpect(status().isCreated());
		tenterDeReserver(salma, autreSalle, mardi(12, 0), mardi(13, 0)).andExpect(status().isCreated());
	}

	@Test
	void unBlocageApparaitDansLesDisponibilitesEtDansLaRecherche() throws Exception {
		bloquer(admin, salle, mardi(12, 0), mardi(16, 0), "Nettoyage").andExpect(status().isCreated());

		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).param("du", mardi(0, 0).toString())
			.param("au", mercredi(0, 0).toString())
			.session(salma))
			.andExpect(jsonPath("$").value(hasSize(1)))
			.andExpect(jsonPath("$[0].nature").value("BLOCAGE"))
			.andExpect(jsonPath("$[0].motif").value("Nettoyage"))
			.andExpect(jsonPath("$[0].aMoi").value(false));

		mvc.perform(get("/api/espaces").param("debut", mardi(13, 0).toString())
			.param("fin", mardi(14, 0).toString())
			.session(salma)).andExpect(jsonPath("$.content[*].code").value(contains("A102")));
	}

	@Test
	void leverUnBlocageRendLeCreneauReservable() throws Exception {
		long blocage = idDe(bloquer(admin, salle, mardi(12, 0), mardi(16, 0), "Nettoyage"));
		tenterDeReserver(salma, salle, mardi(12, 0), mardi(13, 0)).andExpect(status().isConflict());

		mvc.perform(delete("/api/blocages/{id}", blocage).session(admin).with(jetonCsrf()))
			.andExpect(status().isNoContent());

		tenterDeReserver(salma, salle, mardi(12, 0), mardi(13, 0)).andExpect(status().isCreated());
		mvc.perform(get("/api/blocages/{id}", blocage).session(admin)).andExpect(status().isOk())
			.andExpect(jsonPath("$.leveLe").isNotEmpty());
	}

	@Test
	void seulLAdministrateurPoseConsulteEtLeveLesBlocages() throws Exception {
		long blocage = idDe(bloquer(admin, salle, mardi(12, 0), mardi(16, 0), "Nettoyage"));

		for (MockHttpSession session : new MockHttpSession[] { salma, enseignant }) {
			bloquer(session, salle, mercredi(12, 0), mercredi(16, 0), "Détournement")
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
			mvc.perform(get("/api/blocages").session(session)).andExpect(status().isForbidden());
			mvc.perform(get("/api/blocages/{id}", blocage).session(session)).andExpect(status().isForbidden());
			mvc.perform(delete("/api/blocages/{id}", blocage).session(session).with(jetonCsrf()))
				.andExpect(status().isForbidden());
		}

		assertThat(jdbc.queryForObject("SELECT count(*) FROM blocages", Integer.class)).isEqualTo(1);
	}

	@Test
	void unBlocagePeutDurerPlusieursJoursMaisPasEtreIncoherentNiPasse() throws Exception {
		// Des travaux durent des jours, nuits et dimanche compris : les horaires d'ouverture ne s'appliquent pas.
		bloquer(admin, salle, local(2026, 11, 20, 18, 0), local(2026, 11, 23, 7, 30), "Peinture")
			.andExpect(status().isCreated());

		bloquer(admin, salle, mardi(12, 0), mardi(12, 0), "Vide").andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("CRENEAU_INVALIDE"));
		bloquer(admin, salle, horloge.instant().minus(Duration.ofHours(3)), horloge.instant().minus(Duration.ofHours(1)),
				"Passé")
			.andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("CRENEAU_PASSE"));
		mvc.perform(post("/api/blocages").session(admin)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"espaceId\":" + salle.getId() + "}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION"));
	}

	@Test
	void lesBlocagesTerminesNeSontListesQueSurDemande() throws Exception {
		bloquer(admin, salle, mardi(12, 0), mardi(16, 0), "Nettoyage").andExpect(status().isCreated());
		horloge.avancer(Duration.ofDays(3));

		mvc.perform(get("/api/blocages").session(admin)).andExpect(jsonPath("$").value(hasSize(0)));
		mvc.perform(get("/api/blocages").param("inclureTermines", "true").session(admin))
			.andExpect(jsonPath("$").value(hasSize(1)));
	}

	// ------------------------------------------------------------------ outils

	private ResultActions bloquer(MockHttpSession session, Espace espace, Instant debut, Instant fin, String motif)
			throws Exception {
		return mvc.perform(post("/api/blocages").session(session)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(espace, debut, fin, motif)));
	}

	private ResultActions tenterDeReserver(MockHttpSession session, Espace espace, Instant debut, Instant fin)
			throws Exception {
		return mvc.perform(post("/api/reservations").session(session)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(espace, debut, fin, "Révision")));
	}

	private long reserver(MockHttpSession session, Espace espace, Instant debut, Instant fin) throws Exception {
		long id = idDe(tenterDeReserver(session, espace, debut, fin));
		mvc.perform(post("/api/reservations/{id}/decision", id).session(admin).with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"confirmer\":true}")).andExpect(status().isOk());
		return id;
	}

	private static long idDe(ResultActions actions) throws Exception {
		String corps = actions.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return ((Number) JsonPath.read(corps, "$.id")).longValue();
	}

	private static String corps(Espace espace, Instant debut, Instant fin, String motif) {
		return "{\"espaceId\":%d,\"debut\":\"%s\",\"fin\":\"%s\",\"motif\":\"%s\"}".formatted(espace.getId(), debut,
				fin, motif);
	}

}
