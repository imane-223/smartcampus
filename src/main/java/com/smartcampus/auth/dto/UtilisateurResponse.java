package com.smartcampus.auth.dto;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;

public record UtilisateurResponse(Long id, String courriel, String prenom, String nom, Role role,
		boolean changerMotDePasse) {

	public static UtilisateurResponse depuis(Utilisateur utilisateur) {
		return new UtilisateurResponse(utilisateur.getId(), utilisateur.getCourriel(), utilisateur.getPrenom(),
				utilisateur.getNom(), utilisateur.role(), utilisateur.isChangerMotDePasse());
	}

}
