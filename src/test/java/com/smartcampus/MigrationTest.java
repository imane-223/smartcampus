package com.smartcampus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Le contexte de test part d'un conteneur PostgreSQL vierge : s'il démarre, c'est que les
 * migrations se sont appliquées et que la validation Hibernate du schéma est passée.
 * Ces tests le rendent explicite et vérifient les contraintes posées dans la base.
 */
class MigrationTest extends IntegrationTestBase {

	private static final String INSERT = """
			INSERT INTO utilisateurs (courriel, mot_de_passe_hash, prenom, nom, role, numero, niveau_id)
			VALUES (?, 'x', 'Prénom', 'Nom', ?, ?, ?)
			""";

	@Autowired
	Environment environment;

	@Test
	void lesMigrationsSontAppliqueesSurUneBaseViergeEtHibernateValideLeSchema() {
		assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");

		List<String> versions = jdbc.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class);
		assertThat(versions).startsWith("1");

		Integer echecs = jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE NOT success",
				Integer.class);
		assertThat(echecs).isZero();
	}

	@Test
	void lesHorodatagesSontDesTimestamptz() {
		List<String> types = jdbc.queryForList("""
				SELECT DISTINCT data_type FROM information_schema.columns
				WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
				  AND data_type LIKE 'timestamp%'
				""", String.class);
		assertThat(types).containsOnly("timestamp with time zone");
	}

	@Test
	void unCourrielEnMajusculesEstRefuseParLaBase() {
		assertThatThrownBy(() -> jdbc.update(INSERT, "Salma@usms.ma", "ETUDIANT", "E1", 1))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_utilisateurs_courriel_minuscules");
	}

	@Test
	void lesTroisRolesExigentLeDomaineInstitutionnel() {
		assertThatThrownBy(() -> jdbc.update(INSERT, "salma@usms.ac.ma", "ETUDIANT", "E1", 1))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_utilisateurs_domaine");
		assertThatThrownBy(() -> jdbc.update(INSERT, "admin@ensakh.ma", "ADMINISTRATEUR", null, null))
			.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_utilisateurs_domaine");
		assertThat(jdbc.update(INSERT, "salma@usms.ma", "ETUDIANT", "E1", 1)).isEqualTo(1);
		assertThat(jdbc.update(INSERT, "prof@usms.ma", "ENSEIGNANT", "P1", null)).isEqualTo(1);
		assertThat(jdbc.update(INSERT, "admin@usms.ma", "ADMINISTRATEUR", null, null)).isEqualTo(1);
	}

	@Test
	void leCourrielEstUnique() {
		jdbc.update(INSERT, "salma@usms.ma", "ETUDIANT", "E1", 1);
		assertThatThrownBy(() -> jdbc.update(INSERT, "salma@usms.ma", "ETUDIANT", "E2", 1))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uq_utilisateurs_courriel");
	}

	@Test
	void unEtudiantSansNumeroEstRefuse() {
		assertThatThrownBy(() -> jdbc.update(INSERT, "salma@usms.ma", "ETUDIANT", null, 1))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_utilisateurs_profil");
	}

	@Test
	void jpaEnregistreLeRoleDansLaColonneAttendue() {
		comptes.etudiant("salma@usms.ma");
		comptes.enseignant("prof@usms.ma");
		comptes.administrateur("admin@usms.ma");

		List<String> roles = jdbc.queryForList("SELECT role FROM utilisateurs ORDER BY id", String.class);
		assertThat(roles).containsExactly("ETUDIANT", "ENSEIGNANT", "ADMINISTRATEUR");
	}

}
