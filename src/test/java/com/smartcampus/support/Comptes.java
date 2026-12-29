package com.smartcampus.support;

import java.time.Clock;

import org.springframework.security.crypto.password.PasswordEncoder;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.model.Utilisateur.Profil;
import com.smartcampus.auth.repository.NiveauRepository;
import com.smartcampus.auth.repository.UtilisateurRepository;

/** Fabrique de comptes pour les tests. Tous partagent le même mot de passe. */
public class Comptes {

	public static final String MOT_DE_PASSE = "Correct-Cheval-9";

	private final UtilisateurRepository utilisateurs;
	private final NiveauRepository niveaux;

	private final Clock clock;

	private final String hachage;

	private int sequence;

	public Comptes(UtilisateurRepository utilisateurs, NiveauRepository niveaux, PasswordEncoder passwordEncoder, Clock clock) {
		this.utilisateurs = utilisateurs;
		this.niveaux = niveaux;
		this.clock = clock;
		this.hachage = passwordEncoder.encode(MOT_DE_PASSE);
	}

	public Utilisateur etudiant(String courriel) {
		return utilisateurs.save(new Utilisateur(new Profil(courriel, "Salma", "Bennani", Role.ETUDIANT,
				"E" + (1000 + ++sequence), "TEST" + sequence, "Génie informatique",
				niveaux.findByNom("2e année API").orElseThrow(), null, null, null), hachage, false, clock.instant()));
	}

	public Utilisateur enseignant(String courriel) {
		return utilisateurs.save(new Utilisateur(new Profil(courriel, "Youssef", "El Amrani", Role.ENSEIGNANT,
				"P" + ++sequence, null, null, null, "ENS" + sequence, "Professeur", "Informatique"),
				hachage, false, clock.instant()));
	}

	public Utilisateur administrateur(String courriel) {
		return utilisateurs.save(new Utilisateur(new Profil(courriel, "Nadia", "Tazi", Role.ADMINISTRATEUR,
				null, null, null, null, null, null, null), hachage, false, clock.instant()));
	}

	public Utilisateur etudiantDesactive(String courriel) {
		Utilisateur etudiant = etudiant(courriel);
		etudiant.desactiver(clock.instant());
		return utilisateurs.save(etudiant);
	}

	public Utilisateur parCourriel(String courriel) {
		return utilisateurs.findByCourriel(courriel).orElseThrow();
	}

	public Utilisateur recharger(Utilisateur utilisateur) {
		return utilisateurs.findById(utilisateur.getId()).orElseThrow();
	}

}
