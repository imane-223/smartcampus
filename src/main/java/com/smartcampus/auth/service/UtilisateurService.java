package com.smartcampus.auth.service;

import java.util.List;
import org.springframework.stereotype.Service;

import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.auth.repository.UtilisateurRepository;

/**
 * Accès aux comptes pour les autres modules, qui ne touchent pas au repository.
 * La gestion des comptes par l'administrateur s'y ajoutera en phase 5.
 */
@Service
public class UtilisateurService {

	private final UtilisateurRepository utilisateurs;

	public UtilisateurService(UtilisateurRepository utilisateurs) {
		this.utilisateurs = utilisateurs;
	}

	/**
	 * Référence vers un compte, sans requête : sert à renseigner une clé étrangère (auteur d'une
	 * réservation...) pour un utilisateur dont l'existence est déjà établie par sa session.
	 */
	public Utilisateur reference(Long id) {
		return utilisateurs.getReferenceById(id);
	}

	public List<Long> idsAdministrateursActifs() {
		return utilisateurs.idsAdministrateursActifs();
	}

}
