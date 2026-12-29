package com.smartcampus.booking;

import static com.smartcampus.support.Creneaux.mardi;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import com.smartcampus.IntegrationTestBase;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.dto.ReservationRequest;
import com.smartcampus.booking.dto.DecisionReservationRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import com.smartcampus.booking.service.ReservationService;
import com.smartcampus.common.ApiException;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.TypeEspace;

/**
 * La règle centrale tient-elle quand deux requêtes arrivent en même temps ?
 * <p>
 * La vérification applicative ne le garantit pas : deux transactions simultanées la passent
 * toutes les deux, aucune ne voyant l'insertion non validée de l'autre. Ces tests prouvent que
 * c'est la contrainte d'exclusion de la base qui tranche. Ils échouent si on la retire.
 */
class ReservationConcurrenceTest extends IntegrationTestBase {

	private static final String INSERT = """
			INSERT INTO reservations (espace_id, utilisateur_id, debut, fin, motif, statut, annulee_le, annulee_par, motif_annulation)
			VALUES (?, ?, ?, ?, 'test', ?, ?, ?, CASE WHEN ? = 'ANNULEE' THEN 'Test' END)
			""";

	@Autowired
	DataSource dataSource;

	@Autowired
	ReservationService reservationService;

	private Espace salle;

	private Utilisateur salma;

	private Utilisateur omar;

	private void decider(long id, UtilisateurConnecte admin) {
		var contexte = SecurityContextHolder.createEmptyContext();
		contexte.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(admin, null, admin.autorites()));
		SecurityContextHolder.setContext(contexte);
		try {
			reservationService.decider(id, new DecisionReservationRequest(true, null), admin);
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

	@BeforeEach
	void preparer() {
		salle = lieux.espace("A101", TypeEspace.SALLE_COURS, 40, "Bâtiment A");
		salma = comptes.etudiant("salma@usms.ma");
		omar = comptes.etudiant("omar@usms.ma");
	}

	/** Sans passer par l'application : la base refuse seule un chevauchement. */
	@Test
	void laBaseRefuseSeuleDeuxReservationsConfirmeesQuiSeChevauchent() {
		inserer(mardi(10, 0), mardi(12, 0), "CONFIRMEE");

		assertThatThrownBy(() -> inserer(mardi(11, 0), mardi(13, 0), "CONFIRMEE"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ex_reservations_chevauchement");

		// Hors du champ de la contrainte : créneaux qui se touchent, et réservations annulées.
		inserer(mardi(12, 0), mardi(13, 0), "CONFIRMEE");
		inserer(mardi(9, 0), mardi(10, 0), "CONFIRMEE");
		inserer(mardi(10, 0), mardi(12, 0), "ANNULEE");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations", Integer.class)).isEqualTo(4);
	}

	/**
	 * TERMINEE n'est jamais écrit : une réservation passée reste CONFIRMEE en base, donc toujours
	 * couverte par la contrainte d'exclusion. L'API, elle, l'affiche comme terminée.
	 */
	@Test
	void uneReservationPasseeResteConfirmeeEnBaseEtProtegeeParLaContrainte() {
		long id = reservationService.creer(new ReservationRequest(salle.getId(), mardi(10, 0), mardi(11, 0),
				"Révision"), UtilisateurConnecte.depuis(salma)).id();
		var admin = UtilisateurConnecte.depuis(comptes.administrateur("admin@usms.ma"));
		decider(id, admin);
		horloge.avancer(Duration.ofDays(7));

		assertThat(reservationService.miennes(UtilisateurConnecte.depuis(salma), false, 0, 20).content())
			.extracting(r -> r.statut().name())
			.containsExactly("TERMINEE");
		assertThat(jdbc.queryForList("SELECT DISTINCT statut FROM reservations", String.class))
			.containsExactly("CONFIRMEE");
		assertThatThrownBy(() -> inserer(mardi(10, 30), mardi(11, 30), "CONFIRMEE"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ex_reservations_chevauchement");
	}

	/** TERMINEE est un état affiché, pas un statut : la base refuse de le stocker. */
	@Test
	void laBaseRefuseDeStockerLeStatutTerminee() {
		assertThatThrownBy(() -> inserer(mardi(10, 0), mardi(11, 0), "TERMINEE"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_reservations_statut");
	}

	/** L'énumération Java persistée et le CHECK de la colonne acceptent exactement les mêmes valeurs. */
	@Test
	void lEnumerationDesStatutsEtLeCheckDeLaColonneSontIdentiques() {
		String definition = jdbc.queryForObject(
				"SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'ck_reservations_statut'",
				String.class);
		java.util.regex.Matcher valeurs = java.util.regex.Pattern.compile("'([A-Z_]+)'").matcher(definition);
		List<String> enBase = new ArrayList<>();
		while (valeurs.find()) {
			enBase.add(valeurs.group(1));
		}

		assertThat(enBase).containsExactlyInAnyOrder(java.util.Arrays
			.stream(com.smartcampus.booking.model.StatutReservation.values())
			.map(Enum::name)
			.toArray(String[]::new));
	}

	/**
	 * Deux transactions ouvertes en même temps sur le même créneau, pas à pas. La seconde
	 * insertion ne peut pas voir la première, encore non validée : elle attend, puis est
	 * refusée dès que la première valide.
	 */
	@Test
	void deDeuxTransactionsSimultaneesSurLeMemeCreneauUneSeuleValide() throws Exception {
		ExecutorService executeur = Executors.newSingleThreadExecutor();
		try (Connection premiere = dataSource.getConnection(); Connection seconde = dataSource.getConnection()) {
			premiere.setAutoCommit(false);
			seconde.setAutoCommit(false);

			inserer(premiere, salma, mardi(10, 0), mardi(12, 0));

			Future<String> secondeInsertion = executeur.submit(() -> {
				try {
					inserer(seconde, omar, mardi(11, 0), mardi(13, 0));
					seconde.commit();
					return "VALIDEE";
				}
				catch (SQLException ex) {
					seconde.rollback();
					return ex.getSQLState();
				}
			});

			// Tant que la première transaction est ouverte, la seconde est en attente.
			assertThatThrownBy(() -> secondeInsertion.get(500, TimeUnit.MILLISECONDS))
				.isInstanceOf(TimeoutException.class);

			premiere.commit();

			assertThat(secondeInsertion.get(10, TimeUnit.SECONDS)).as("SQLSTATE exclusion_violation")
				.isEqualTo("23P01");
		}
		finally {
			executeur.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations WHERE statut = 'CONFIRMEE'", Integer.class))
			.isEqualTo(1);
	}

	/** Si la première transaction abandonne, la seconde passe : la base n'a pas refusé à tort. */
	@Test
	void siLaPremiereTransactionAbandonneLaSecondeValide() throws Exception {
		ExecutorService executeur = Executors.newSingleThreadExecutor();
		try (Connection premiere = dataSource.getConnection(); Connection seconde = dataSource.getConnection()) {
			premiere.setAutoCommit(false);
			seconde.setAutoCommit(false);
			inserer(premiere, salma, mardi(10, 0), mardi(12, 0));

			Future<String> secondeInsertion = executeur.submit(() -> {
				inserer(seconde, omar, mardi(11, 0), mardi(13, 0));
				seconde.commit();
				return "VALIDEE";
			});
			premiere.rollback();

			assertThat(secondeInsertion.get(10, TimeUnit.SECONDS)).isEqualTo("VALIDEE");
		}
		finally {
			executeur.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT utilisateur_id FROM reservations", Long.class))
			.isEqualTo(omar.getId());
	}

	/**
	 * Le service face à une écriture qui ne passe pas par lui (donc pas par son verrou), encore
	 * non validée : sa vérification applicative ne voit rien, il tente l'insertion, et c'est la
	 * base qui le refuse. Il doit alors répondre l'erreur métier 409, pas une erreur technique.
	 */
	@Test
	void quandLaBaseRefuseLaValidationLeServiceRepondCreneauIndisponible() throws Exception {
		var admin = UtilisateurConnecte.depuis(comptes.administrateur("admin@usms.ma"));
		ReservationRequest requete = new ReservationRequest(salle.getId(), mardi(11, 0), mardi(13, 0), "Révision");
		long id = reservationService.creer(requete, UtilisateurConnecte.depuis(salma)).id();
		ExecutorService executeur = Executors.newSingleThreadExecutor();
		try (Connection horsService = dataSource.getConnection()) {
			horsService.setAutoCommit(false);
			inserer(horsService, omar, mardi(10, 0), mardi(12, 0));
			Future<String> validation = executeur.submit(() -> {
				try {
					decider(id, admin);
					return "CONFIRMEE";
				}
				catch (ApiException ex) {
					return ex.getStatus().value() + " " + ex.getCode();
				}
			});
			assertThatThrownBy(() -> validation.get(500, TimeUnit.MILLISECONDS))
				.isInstanceOf(TimeoutException.class);
			horsService.commit();
			assertThat(validation.get(10, TimeUnit.SECONDS)).isEqualTo("409 CRENEAU_INDISPONIBLE");
		}
		finally {
			executeur.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations WHERE statut = 'CONFIRMEE'", Integer.class))
			.isEqualTo(1);
	}

	/**
	 * Le service réel, sous charge : pour chaque créneau, huit utilisateurs le demandent au même
	 * instant. Un seul l'obtient, les sept autres reçoivent l'erreur métier 409 — jamais une
	 * erreur technique, jamais un double.
	 */
	@Test
	void sousRequetesSimultaneesUnSeulUtilisateurObtientChaqueCreneau() throws Exception {
		int creneaux = 6;
		int concurrents = 8;
		var admin = UtilisateurConnecte.depuis(comptes.administrateur("admin@usms.ma"));
		List<UtilisateurConnecte> utilisateurs = new ArrayList<>();
		for (int i = 0; i < concurrents; i++) {
			utilisateurs.add(UtilisateurConnecte.depuis(comptes.etudiant("etudiant" + i + "@usms.ma")));
		}
		ExecutorService executeur = Executors.newFixedThreadPool(concurrents);
		try {
			for (int c = 0; c < creneaux; c++) {
				Instant debut = mardi(8, 0).plus(Duration.ofHours(c));
				ReservationRequest requete = new ReservationRequest(salle.getId(), debut,
						debut.plus(Duration.ofHours(1)), "Course au créneau");
				CountDownLatch depart = new CountDownLatch(1);
				List<Future<String>> tentatives = new ArrayList<>();
				for (UtilisateurConnecte utilisateur : utilisateurs) {
					long id = reservationService.creer(requete, utilisateur).id();
					Callable<String> tentative = () -> {
						depart.await();
						try {
							decider(id, admin);
							return "CONFIRMEE";
						}
						catch (ApiException ex) {
							return ex.getCode();
						}
					};
					tentatives.add(executeur.submit(tentative));
				}
				depart.countDown();

				List<String> resultats = new ArrayList<>();
				for (Future<String> tentative : tentatives) {
					resultats.add(tentative.get(30, TimeUnit.SECONDS));
				}
				assertThat(resultats).as("créneau n°%d", c).containsOnlyOnce("CONFIRMEE");
				assertThat(resultats).as("créneau n°%d", c)
					.filteredOn(r -> !r.equals("CONFIRMEE"))
					.hasSize(concurrents - 1)
					.containsOnly("DEMANDE_DEJA_TRAITEE");
			}
		}
		finally {
			executeur.shutdownNow();
		}

		assertThat(jdbc.queryForObject("SELECT count(*) FROM reservations WHERE statut = 'CONFIRMEE'", Integer.class))
			.isEqualTo(creneaux);
		Integer doubles = jdbc.queryForObject("""
				SELECT count(*) FROM reservations a JOIN reservations b
				  ON a.espace_id = b.espace_id AND a.id < b.id
				 AND a.statut = 'CONFIRMEE' AND b.statut = 'CONFIRMEE'
				 AND a.debut < b.fin AND a.fin > b.debut
				""", Integer.class);
		assertThat(doubles).as("paires de réservations confirmées qui se chevauchent").isZero();
	}

	// ------------------------------------------------------------------ outils

	private void inserer(Instant debut, Instant fin, String statut) {
		boolean annulee = statut.equals("ANNULEE");
		jdbc.update(INSERT, salle.getId(), salma.getId(), Timestamp.from(debut), Timestamp.from(fin), statut,
				annulee ? Timestamp.from(horloge.instant()) : null, annulee ? salma.getId() : null, statut);
	}

	private void inserer(Connection connexion, Utilisateur auteur, Instant debut, Instant fin) throws SQLException {
		try (PreparedStatement insertion = connexion.prepareStatement(INSERT)) {
			insertion.setLong(1, salle.getId());
			insertion.setLong(2, auteur.getId());
			insertion.setTimestamp(3, Timestamp.from(debut));
			insertion.setTimestamp(4, Timestamp.from(fin));
			insertion.setString(5, "CONFIRMEE");
			insertion.setTimestamp(6, null);
			insertion.setObject(7, null, java.sql.Types.BIGINT);
			insertion.setString(8, "CONFIRMEE");
			insertion.executeUpdate();
		}
	}

}
