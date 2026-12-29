package com.smartcampus.booking.controller;

import static com.smartcampus.support.Creneaux.dimanche;
import static com.smartcampus.support.Creneaux.mardi;
import static com.smartcampus.support.Creneaux.mercredi;
import static com.smartcampus.support.Csrf.jetonCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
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
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.common.audit.ActionAudit;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.support.Sessions;

class ReservationControllerTest extends IntegrationTestBase {

	private Utilisateur salmaCompte;

	private MockHttpSession salma;

	private MockHttpSession omar;

	private MockHttpSession enseignant;

	private MockHttpSession admin;

	private Espace salle;

	private Espace autreSalle;

	private Espace amphi;

	@BeforeEach
	void preparer() {
		salmaCompte = comptes.etudiant("salma@usms.ma");
		salma = Sessions.de(salmaCompte);
		omar = Sessions.de(comptes.etudiant("omar@usms.ma"));
		enseignant = Sessions.de(comptes.enseignant("prof@usms.ma"));
		admin = Sessions.de(comptes.administrateur("admin@usms.ma"));

		salle = lieux.espace("A101", TypeEspace.SALLE_COURS, 40, "Bâtiment A");
		autreSalle = lieux.espace("A102", TypeEspace.SALLE_COURS, 40, "Bâtiment A");
		amphi = lieux.espace("AMPHI-1", TypeEspace.AMPHI, 250, "Bâtiment C");
	}

	// ------------------------------------------------------------------ création

	@Test
	void uneDemandeValideEstCreeeEnAttente() throws Exception {
		reserver(salma, salle, mardi(10, 0), mardi(11, 30)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.espace.code").value("A101"))
			.andExpect(jsonPath("$.auteur.courriel").value("salma@usms.ma"))
			.andExpect(jsonPath("$.debut").value(mardi(10, 0).toString()))
			.andExpect(jsonPath("$.fin").value(mardi(11, 30).toString()))
			.andExpect(jsonPath("$.motif").value("Révision"))
			.andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
			.andExpect(jsonPath("$.annulableParMoi").value(true));

		assertThat(jdbc.queryForObject("SELECT statut FROM reservations WHERE utilisateur_id = ?", String.class,
				salmaCompte.getId()))
			.isEqualTo("EN_ATTENTE");
	}

	@Test
	void sansSessionOuSansJetonCsrfRienNEstCree() throws Exception {
		mvc.perform(post("/api/reservations").with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(salle, mardi(10, 0), mardi(11, 0)))).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/reservations").session(salma)
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(salle, mardi(10, 0), mardi(11, 0))))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("JETON_CSRF_INVALIDE"));

		assertThat(nombreDeReservations()).isZero();
	}

	@Test
	void unCorpsIncompletEstRefuseChampParChamp() throws Exception {
		mvc.perform(post("/api/reservations").session(salma)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"espaceId\":" + salle.getId() + ",\"motif\":\" \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION"))
			.andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("debut", "fin", "motif")));
	}

	// ------------------------------------------------------------------ chevauchement

	/** La règle centrale : aucun chevauchement entre réservations confirmées d'un même espace. */
	@Test
	void toutChevauchementAvecUneReservationConfirmeeEstRefuse() throws Exception {
		confirmer(reserver(salma, salle, mardi(10, 0), mardi(12, 0)));

		Instant[][] chevauchants = { { mardi(10, 0), mardi(12, 0) }, // identique
				{ mardi(9, 0), mardi(10, 30) }, // déborde sur le début
				{ mardi(11, 30), mardi(13, 0) }, // déborde sur la fin
				{ mardi(10, 30), mardi(11, 30) }, // à l'intérieur
				{ mardi(9, 0), mardi(13, 0) } // englobe
		};
		for (Instant[] creneau : chevauchants) {
			reserver(enseignant, salle, creneau[0], creneau[1]).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CRENEAU_INDISPONIBLE"));
		}

		assertThat(nombreDeReservations()).isEqualTo(1);
	}

	@Test
	void deuxCreneauxQuiSeTouchentNeSeChevauchentPas() throws Exception {
		reserver(salma, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());

		reserver(omar, salle, mardi(11, 0), mardi(12, 0)).andExpect(status().isCreated());
		reserver(enseignant, salle, mardi(9, 0), mardi(10, 0)).andExpect(status().isCreated());
	}

	@Test
	void leMemeCreneauResteLibreSurUnAutreEspace() throws Exception {
		reserver(salma, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());

		reserver(omar, autreSalle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());
	}

	@Test
	void uneReservationAnnuleeLibereSonCreneau() throws Exception {
		long id = confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		reserver(omar, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isConflict());

		annuler(salma, id).andExpect(status().isOk());

		reserver(omar, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());
	}

	// ------------------------------------------------------------------ droit sur l'espace

	/** Une seule source, deux usages : le refus porte le motif déjà annoncé dans la liste. */
	@Test
	void unEtudiantPeutDemanderUnAmphitheatre() throws Exception {
		reserver(salma, amphi, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
	}

	@Test
	void unEspaceInactifOuInexistantEstIntrouvable() throws Exception {
		Espace enTravaux = lieux.espaceInactif("A103", TypeEspace.SALLE_COURS);

		reserver(salma, enTravaux, mardi(10, 0), mardi(11, 0)).andExpect(status().isNotFound());
		mvc.perform(post("/api/reservations").session(salma)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(999_999L, mardi(10, 0), mardi(11, 0), "Révision"))).andExpect(status().isNotFound());
	}

	// ------------------------------------------------------------------ règles de gestion

	@Test
	void laDureeMaximaleEstPlusLonguePourUnEnseignant() throws Exception {
		reserver(salma, salle, mardi(10, 0), mardi(12, 15)).andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("DUREE_MAX_DEPASSEE"));
		reserver(salma, salle, mardi(10, 0), mardi(12, 0)).andExpect(status().isCreated());

		reserver(enseignant, autreSalle, mardi(10, 0), mardi(14, 0)).andExpect(status().isCreated());
		reserver(enseignant, autreSalle, mardi(14, 0), mardi(18, 15)).andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("DUREE_MAX_DEPASSEE"));
	}

	@Test
	void lesReglesDeCreneauSontAppliqueesParLeServeur() throws Exception {
		refuse(mardi(10, 3), mardi(10, 7), "CRENEAU_NON_ALIGNE");
		refuse(mardi(10, 0), mardi(10, 15), "DUREE_MIN_NON_ATTEINTE");
		refuse(mardi(19, 30), mardi(20, 30), "HORS_HORAIRES");
		refuse(mardi(7, 0), mardi(8, 0), "HORS_HORAIRES");
		refuse(dimanche(10, 0), dimanche(11, 0), "HORS_HORAIRES");
		refuse(mardi(11, 0), mardi(10, 0), "CRENEAU_INVALIDE");
		refuse(horloge.instant().minus(Duration.ofHours(1)), horloge.instant(), "CRENEAU_PASSE");
		refuse(mardi(10, 0).plus(Duration.ofDays(35)), mardi(11, 0).plus(Duration.ofDays(35)), "HORIZON_DEPASSE");

		assertThat(nombreDeReservations()).isZero();
	}

	/** Les valeurs servies viennent d'application.properties, via la classe de configuration. */
	@Test
	void lesReglesConfigureesSontExposeesSelonLeRole() throws Exception {
		mvc.perform(get("/api/reservations/regles").session(salma))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fuseau").value("Africa/Casablanca"))
			.andExpect(jsonPath("$.decalageMinutes").value(
					com.smartcampus.support.Creneaux.CAMPUS.getRules().getOffset(horloge.instant()).getTotalSeconds()
							/ 60))
			.andExpect(jsonPath("$.decalages[0].aPartirDe").isString())
			.andExpect(jsonPath("$.decalages[0].decalageMinutes").isNumber())
			.andExpect(jsonPath("$.dureeMinMinutes").value(30))
			.andExpect(jsonPath("$.granulariteMinutes").value(15))
			.andExpect(jsonPath("$.dureeMaxMinutes").value(120))
			.andExpect(jsonPath("$.horizonJours").value(30))
			.andExpect(jsonPath("$.ouverture").value("08:00"))
			.andExpect(jsonPath("$.fermeture").value("20:00"))
			.andExpect(jsonPath("$.joursOuverts")
				.value(contains("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")));
		mvc.perform(get("/api/reservations/regles").session(enseignant))
			.andExpect(jsonPath("$.dureeMaxMinutes").value(240));
	}

	// ------------------------------------------------------------------ annulation

	@Test
	void chacunAnnuleSaPropreReservationAVenir() throws Exception {
		long id = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));

		annuler(salma, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.statut").value("ANNULEE"))
			.andExpect(jsonPath("$.annuleeLe").value(horloge.instant().toString()))
			.andExpect(jsonPath("$.annuleeParUnAdministrateur").value(false))
			.andExpect(jsonPath("$.annulableParMoi").value(false));

		assertThat(jdbc.queryForObject("SELECT annulee_par FROM reservations WHERE id = ?", Long.class, id))
			.isEqualTo(salmaCompte.getId());
		assertThat(journal.actions()).isEmpty();
	}

	/** Ni un autre étudiant, ni un enseignant : seul l'auteur, ou un administrateur. */
	@Test
	void unEtudiantNePeutPasAnnulerLaReservationDUnAutre() throws Exception {
		long id = confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));

		annuler(omar, id).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
		annuler(enseignant, id).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("ACCES_REFUSE"));

		assertThat(jdbc.queryForObject("SELECT statut FROM reservations WHERE id = ?", String.class, id))
			.isEqualTo("CONFIRMEE");
		assertThat(jdbc.queryForObject("SELECT annulee_le IS NULL FROM reservations WHERE id = ?", Boolean.class, id))
			.isTrue();
		// Et le créneau est toujours pris.
		reserver(omar, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isConflict());
	}

	@Test
	void unEtudiantNePeutPasNonPlusConsulterLaReservationDUnAutre() throws Exception {
		long id = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));

		mvc.perform(get("/api/reservations/{id}", id).session(omar)).andExpect(status().isForbidden());
		mvc.perform(get("/api/reservations/{id}", id).session(salma))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.annulableParMoi").value(true));
		mvc.perform(get("/api/reservations/{id}", id).session(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.annulableParMoi").value(true));
	}

	@Test
	void lAdministrateurAnnuleToutesLesReservationsEtLeJournalLeTrace() throws Exception {
		long id = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));

		annuler(admin, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.statut").value("ANNULEE"))
			.andExpect(jsonPath("$.annuleeParUnAdministrateur").value(true));

		assertThat(journal.actions()).containsExactly(ActionAudit.RESERVATION_ANNULEE_PAR_ADMIN);
		assertThat(journal.evenements().get(0).cible()).isEqualTo("reservation:" + id);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE objet_id = ?", Integer.class, id))
			.isEqualTo(1);
	}

	@Test
	void lAdministrateurQuiAnnuleSaPropreReservationNEstPasJournalise() throws Exception {
		long id = idDe(reserver(admin, salle, mardi(10, 0), mardi(11, 0)));

		annuler(admin, id).andExpect(status().isOk())
			.andExpect(jsonPath("$.annuleeParUnAdministrateur").value(false));

		assertThat(journal.actions()).isEmpty();
	}

	@Test
	void uneReservationNeSAnnulePasDeuxFois() throws Exception {
		long id = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		annuler(salma, id).andExpect(status().isOk());

		annuler(salma, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("RESERVATION_DEJA_ANNULEE"));
		annuler(salma, 999_999).andExpect(status().isNotFound());
	}

	@Test
	void uneReservationCommenceeNEstPlusAnnulableParSonAuteurMaisLEstParLAdministrateur() throws Exception {
		long id = confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		horloge.avancer(Duration.between(horloge.instant(), mardi(10, 30)));

		mvc.perform(get("/api/reservations/{id}", id).session(salma))
			.andExpect(jsonPath("$.statut").value("CONFIRMEE"))
			.andExpect(jsonPath("$.annulableParMoi").value(false));
		annuler(salma, id).andExpect(status().is(422))
			.andExpect(jsonPath("$.code").value("DELAI_ANNULATION_DEPASSE"));

		annuler(admin, id).andExpect(status().isOk());
	}

	@Test
	void uneReservationPasseeEstTermineeEtPlusPersonneNeLAnnule() throws Exception {
		long id = confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		horloge.avancer(Duration.between(horloge.instant(), mardi(11, 0)));

		mvc.perform(get("/api/reservations/{id}", id).session(salma))
			.andExpect(jsonPath("$.statut").value("TERMINEE"))
			.andExpect(jsonPath("$.annulableParMoi").value(false));
		annuler(salma, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("RESERVATION_TERMINEE"));
		annuler(admin, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("RESERVATION_TERMINEE"));
	}

	// ------------------------------------------------------------------ listes

	@Test
	void mesReservationsNeContiennentQueLesMiennes() throws Exception {
		long premiere = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		reserver(salma, salle, mercredi(14, 0), mercredi(15, 0)).andExpect(status().isCreated());
		reserver(omar, autreSalle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());
		annuler(salma, premiere);

		mvc.perform(get("/api/reservations/miennes").session(salma))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(2))
			.andExpect(jsonPath("$.content[*].statut").value(contains("EN_ATTENTE", "ANNULEE")))
			.andExpect(jsonPath("$.content[*].auteur.courriel")
				.value(contains("salma@usms.ma", "salma@usms.ma")));

		mvc.perform(get("/api/reservations/miennes").param("aVenir", "true").session(salma))
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].debut").value(mercredi(14, 0).toString()));

		mvc.perform(get("/api/reservations/miennes").session(enseignant))
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void seulLAdministrateurVoitToutesLesReservations() throws Exception {
		reserver(salma, salle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());
		reserver(omar, autreSalle, mardi(10, 0), mardi(11, 0)).andExpect(status().isCreated());
		reserver(enseignant, amphi, mercredi(10, 0), mercredi(12, 0)).andExpect(status().isCreated());

		mvc.perform(get("/api/reservations").session(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(3))
			.andExpect(jsonPath("$.content[*].auteur.courriel")
				.value(containsInAnyOrder("salma@usms.ma", "omar@usms.ma", "prof@usms.ma")));
		mvc.perform(get("/api/reservations").param("espaceId", salle.getId().toString()).session(admin))
			.andExpect(jsonPath("$.content[*].auteur.courriel").value(contains("salma@usms.ma")));
		mvc.perform(get("/api/reservations").param("du", mercredi(0, 0).toString()).session(admin))
			.andExpect(jsonPath("$.content[*].espace.code").value(contains("AMPHI-1")));

		for (MockHttpSession session : new MockHttpSession[] { salma, enseignant }) {
			mvc.perform(get("/api/reservations").session(session))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
		}
	}

	// ------------------------------------------------------------------ disponibilité

	@Test
	void lesCreneauxOccupesNeRevelentNiAuteurNiMotifAuxAutresUtilisateurs() throws Exception {
		confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		confirmer(reserver(omar, salle, mardi(14, 0), mardi(15, 0)));
		confirmer(reserver(omar, salle, mercredi(10, 0), mercredi(11, 0)));

		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).param("du", mardi(0, 0).toString())
			.param("au", mercredi(0, 0).toString())
			.session(salma))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").value(hasSize(2)))
			.andExpect(jsonPath("$[0].debut").value(mardi(10, 0).toString()))
			.andExpect(jsonPath("$[0].nature").value("RESERVATION"))
			.andExpect(jsonPath("$[0].aMoi").value(true))
			.andExpect(jsonPath("$[0].motif").value("Révision"))
			.andExpect(jsonPath("$[1].aMoi").value(false))
			.andExpect(jsonPath("$[1].motif").value(nullValue()))
			.andExpect(jsonPath("$[1].auteur").value(nullValue()))
			.andExpect(jsonPath("$[1].reservationId").value(nullValue()));

		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).param("du", mardi(0, 0).toString())
			.param("au", mercredi(0, 0).toString())
			.session(admin))
			.andExpect(jsonPath("$[0].auteur").value("Salma Bennani"))
			.andExpect(jsonPath("$[1].auteur").isNotEmpty())
			.andExpect(jsonPath("$[1].motif").value("Révision"))
			.andExpect(jsonPath("$[1].reservationId").isNumber());
	}

	@Test
	void laPeriodeConsulteeEstBornee() throws Exception {
		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).param("du", mardi(0, 0).toString())
			.param("au", mardi(0, 0).plus(Duration.ofDays(40)).toString())
			.session(salma)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).param("du", mardi(12, 0).toString())
			.param("au", mardi(10, 0).toString())
			.session(salma)).andExpect(status().isBadRequest());
		mvc.perform(get("/api/espaces/{id}/disponibilites", salle.getId()).session(salma))
			.andExpect(status().isBadRequest());
	}

	@Test
	void laRechercheDEspacesEcarteCeuxQuiSontPrisSurLeCreneau() throws Exception {
		long id = confirmer(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));

		mvc.perform(get("/api/espaces").param("debut", mardi(10, 30).toString())
			.param("fin", mardi(11, 30).toString())
			.session(omar)).andExpect(jsonPath("$.content[*].code").value(contains("A102", "AMPHI-1")));
		// Un créneau qui touche seulement la réservation laisse l'espace disponible.
		mvc.perform(get("/api/espaces").param("debut", mardi(11, 0).toString())
			.param("fin", mardi(12, 0).toString())
			.session(omar)).andExpect(jsonPath("$.content[*].code").value(contains("A101", "A102", "AMPHI-1")));
		// Le filtre se combine avec les autres.
		mvc.perform(get("/api/espaces").param("debut", mardi(10, 0).toString())
			.param("fin", mardi(11, 0).toString())
			.param("type", "SALLE_COURS")
			.session(omar)).andExpect(jsonPath("$.content[*].code").value(contains("A102")));

		annuler(salma, id);
		mvc.perform(get("/api/espaces").param("debut", mardi(10, 30).toString())
			.param("fin", mardi(11, 30).toString())
			.session(omar)).andExpect(jsonPath("$.totalElements").value(3));
	}

	@Test
	void leFiltreDeDisponibiliteExigeUnCreneauComplet() throws Exception {
		mvc.perform(get("/api/espaces").param("debut", mardi(10, 0).toString()).session(salma))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
		mvc.perform(get("/api/espaces").param("debut", mardi(11, 0).toString())
			.param("fin", mardi(10, 0).toString())
			.session(salma)).andExpect(status().isBadRequest());
	}

	@Test
	void laPremiereValidationFaitRefuserLesDemandesConcurrentes() throws Exception {
		long premiere = idDe(reserver(salma, salle, mardi(10, 0), mardi(11, 0)));
		long seconde = idDe(reserver(omar, salle, mardi(10, 30), mardi(11, 30)));
		long propre = idDe(reserver(admin, autreSalle, mardi(10, 0), mardi(11, 0)));
		decider(salma, premiere).andExpect(status().isForbidden());
		decider(admin, propre).andExpect(status().isForbidden());
		decider(admin, premiere).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
		mvc.perform(get("/api/reservations/{id}", seconde).session(omar))
			.andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("REFUSEE"));
		decider(admin, seconde).andExpect(status().isConflict());
	}

	@Test
	void laDemandeDansLesHuitHeuresEtLAnnulationSansMotifSontRefusees() throws Exception {
		horloge.avancer(Duration.between(horloge.instant(), mardi(3, 0)));
		refuse(mardi(10, 0), mardi(11, 0), "DELAI_DEMANDE_INSUFFISANT");
		long id = idDe(reserver(salma, salle, mardi(11, 0), mardi(12, 0)));
		mvc.perform(post("/api/reservations/{id}/annulation", id).session(salma).with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\" \"}")).andExpect(status().isBadRequest());
		annuler(salma, id).andExpect(status().is(422)).andExpect(jsonPath("$.code").value("DELAI_ANNULATION_DEPASSE"));
	}

	private long confirmer(ResultActions demande) throws Exception {
		long id = idDe(demande);
		decider(admin, id).andExpect(status().isOk());
		return id;
	}

	private ResultActions decider(MockHttpSession session, long id) throws Exception {
		return mvc.perform(post("/api/reservations/{id}/decision", id).session(session).with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"confirmer\":true}"));
	}

	// ------------------------------------------------------------------ outils

	private ResultActions reserver(MockHttpSession session, Espace espace, Instant debut, Instant fin)
			throws Exception {
		return mvc.perform(post("/api/reservations").session(session)
			.with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(corps(espace, debut, fin)));
	}

	private ResultActions annuler(MockHttpSession session, long id) throws Exception {
		return mvc.perform(post("/api/reservations/{id}/annulation", id).session(session).with(jetonCsrf())
			.contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Changement de planning\"}"));
	}

	private void refuse(Instant debut, Instant fin, String code) throws Exception {
		reserver(salma, salle, debut, fin).andExpect(status().is(422)).andExpect(jsonPath("$.code").value(code));
	}

	private int nombreDeReservations() {
		return jdbc.queryForObject("SELECT count(*) FROM reservations", Integer.class);
	}

	private static long idDe(ResultActions actions) throws Exception {
		String corps = actions.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return ((Number) JsonPath.read(corps, "$.id")).longValue();
	}

	private static String corps(Espace espace, Instant debut, Instant fin) {
		return corps(espace.getId(), debut, fin, "Révision");
	}

	private static String corps(Long espaceId, Instant debut, Instant fin, String motif) {
		return "{\"espaceId\":%d,\"debut\":\"%s\",\"fin\":\"%s\",\"motif\":\"%s\"}".formatted(espaceId, debut, fin,
				motif);
	}

}
