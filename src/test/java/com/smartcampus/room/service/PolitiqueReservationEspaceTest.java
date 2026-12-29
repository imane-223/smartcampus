package com.smartcampus.room.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.CategorieEspace;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.StatutEspace;

class PolitiqueReservationEspaceTest {

	private static final Instant T0 = Instant.parse("2026-11-16T09:00:00Z");

	private final PolitiqueReservationEspace politique = new PolitiqueReservationEspace();

	@ParameterizedTest
	@EnumSource(Role.class)
	void lesTroisRolesPeuventDemanderUnEspaceActif(Role role) {
		assertThat(politique.evaluer(utilisateur(role), espace()).autorisee()).isTrue();
	}

	@ParameterizedTest
	@EnumSource(value = StatutEspace.class, names = { "MAINTENANCE", "ARCHIVE" })
	void personneNePeutReserverUnEspaceIndisponible(StatutEspace statut) {
		Espace espace = espace();
		espace.changerStatut(statut, T0);
		for (Role role : Role.values()) {
			assertThat(politique.evaluer(utilisateur(role), espace).autorisee()).isFalse();
		}
	}

	@Test
	void exigerRefuseAvecLeCodeEtLeMotifDeLaDecision() {
		UtilisateurConnecte etudiant = utilisateur(Role.ETUDIANT);
		Espace salle = espace();
		salle.changerStatut(StatutEspace.MAINTENANCE, T0);
		var decision = politique.evaluer(etudiant, salle);

		assertThatThrownBy(() -> politique.exiger(etudiant, salle)).isInstanceOfSatisfying(ApiException.class, e -> {
			assertThat(e.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
			assertThat(e.getCode()).isEqualTo(decision.code());
			assertThat(e.getMessage()).isEqualTo(decision.motif());
		});
	}

	private static UtilisateurConnecte utilisateur(Role role) {
		return new UtilisateurConnecte(1L, "test@usms.ma", "Prénom", "Nom", role, 0, false);
	}

	private static Espace espace() {
		return new Espace("X1", "Espace X1", new CategorieEspace("AMPHI", "Amphithéâtre"), 30,
				new Batiment("Bâtiment A"), 0, T0);
	}
}
