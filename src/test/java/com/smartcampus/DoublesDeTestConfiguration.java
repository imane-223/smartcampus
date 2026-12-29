package com.smartcampus;

import java.time.Clock;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smartcampus.auth.repository.UtilisateurRepository;
import com.smartcampus.auth.repository.NiveauRepository;
import com.smartcampus.room.repository.CategorieEspaceRepository;
import com.smartcampus.room.repository.BatimentRepository;
import com.smartcampus.support.Comptes;
import com.smartcampus.support.HorlogeDeTest;
import com.smartcampus.support.JournalAuditEnMemoire;

/**
 * Doublures réservées aux tests d'intégration : horloge pilotable et journal d'audit en mémoire.
 * Séparé de {@link TestcontainersConfiguration}, qui sert aussi à lancer l'application en local.
 */
@TestConfiguration(proxyBeanMethods = false)
class DoublesDeTestConfiguration {

	@Bean
	@Primary
	HorlogeDeTest horlogeDeTest() {
		return new HorlogeDeTest();
	}

	@Bean
	@Primary
	JournalAuditEnMemoire journalAuditEnMemoire() {
		return new JournalAuditEnMemoire();
	}

	@Bean
	com.smartcampus.support.Lieux lieux(com.smartcampus.room.repository.EspaceRepository espaces,
			com.smartcampus.room.repository.EquipementRepository equipements,
			CategorieEspaceRepository categories, BatimentRepository batiments, Clock clock) {
		return new com.smartcampus.support.Lieux(espaces, equipements, categories, batiments, clock);
	}

	@Bean
	Comptes comptes(UtilisateurRepository utilisateurs, NiveauRepository niveaux, PasswordEncoder passwordEncoder, Clock clock) {
		return new Comptes(utilisateurs, niveaux, passwordEncoder, clock);
	}

}
