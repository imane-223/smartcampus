package com.smartcampus;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.smartcampus.support.Comptes;
import com.smartcampus.support.HorlogeDeTest;
import com.smartcampus.support.JournalAuditEnMemoire;

/**
 * Socle des tests d'intégration : application complète, vrai PostgreSQL 16 (Testcontainers),
 * schéma créé par Flyway et vérifié par Hibernate (ddl-auto=validate).
 * <p>
 * Toutes les classes qui en héritent partagent le même contexte Spring, donc le même conteneur.
 * Chaque test repart d'une base vide, d'une horloge remise à zéro et d'un journal vide.
 */
// Les tests pilotent l'horloge et raisonnent dans le fuseau tel que la JVM le connaît : ils restent
// cohérents quelle que soit la version des données de fuseau. La garde a ses propres tests.
@SpringBootTest(properties = "smartcampus.reservation.donnees-fuseau.si-anterieures=ALERTER")
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, DoublesDeTestConfiguration.class })
public abstract class IntegrationTestBase {

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected HorlogeDeTest horloge;

	@Autowired
	protected JournalAuditEnMemoire journal;

	@Autowired
	protected Comptes comptes;

	@Autowired
	protected com.smartcampus.support.Lieux lieux;

	@BeforeEach
	protected void remettreAZero() {
		jdbc.execute("TRUNCATE TABLE reservations, blocages, espace_equipement, espaces, equipements, batiments, utilisateurs "
				+ "RESTART IDENTITY CASCADE");
		horloge.reinitialiser();
		journal.vider();
	}

}
