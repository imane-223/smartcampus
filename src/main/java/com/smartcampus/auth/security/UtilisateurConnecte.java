package com.smartcampus.auth.security;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;

/**
 * Identité stockée dans la session. Ne contient ni l'entité JPA ni le hachage du mot de passe.
 */
public record UtilisateurConnecte(Long id, String courriel, String prenom, String nom, Role role,
		long versionSession, boolean changerMotDePasse)
		implements AuthenticatedPrincipal, Serializable {

	public static UtilisateurConnecte depuis(Utilisateur utilisateur) {
		return new UtilisateurConnecte(utilisateur.getId(), utilisateur.getCourriel(), utilisateur.getPrenom(),
				utilisateur.getNom(), utilisateur.role(), utilisateur.getVersionSession(),
				utilisateur.isChangerMotDePasse());
	}

	public Collection<? extends GrantedAuthority> autorites() {
		return List.of(new SimpleGrantedAuthority(role.autorite()));
	}

	public boolean estAdministrateur() {
		return role == Role.ADMINISTRATEUR;
	}

	@Override
	public String getName() {
		return courriel;
	}

}
