package com.smartcampus.auth.dto;

import com.smartcampus.auth.model.Niveau;
import com.smartcampus.auth.model.Role;
import com.smartcampus.auth.model.Utilisateur;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class GestionComptes {

	private GestionComptes() {
	}

	public record ProfilRequest(
			@NotBlank @Email @Size(max = 254) String courriel,
			@NotBlank @Size(max = 80) String prenom,
			@NotBlank @Size(max = 80) String nom,
			@NotNull Role role,
			boolean actif,
			@Size(max = 20) String numero,
			@Size(max = 32) String codeMassar,
			@Size(max = 80) String filiere,
			@Positive Long niveauId,
			@Size(max = 32) String codeEnseignant,
			@Size(max = 80) String grade,
			@Size(max = 80) String specialite) {
	}

	public record CreationRequest(@NotNull @Valid ProfilRequest profil,
			@NotBlank @Size(max = 72) String motDePasseTemporaire) {
		@Override
		public String toString() {
			return "CreationRequest[***]";
		}
	}

	public record ReinitialisationRequest(@NotBlank @Size(max = 72) String motDePasseTemporaire) {
		@Override
		public String toString() {
			return "ReinitialisationRequest[***]";
		}
	}

	public record MotDePasseRequest(@NotBlank @Size(max = 72) String actuel,
			@NotBlank @Size(max = 72) String nouveau) {
		@Override
		public String toString() {
			return "MotDePasseRequest[***]";
		}
	}

	public record ImportRequest(@NotBlank @Size(max = 524288) String csv) {
		@Override
		public String toString() {
			return "ImportRequest[***]";
		}
	}

	public record CompteImporte(String courriel, String motDePasseTemporaire) {
		@Override
		public String toString() {
			return "CompteImporte[***]";
		}
	}

	public record NiveauResponse(Long id, String nom) {
		public static NiveauResponse depuis(Niveau niveau) {
			return niveau == null ? null : new NiveauResponse(niveau.getId(), niveau.getNom());
		}
	}

	public record CompteResponse(Long id, String courriel, String prenom, String nom, Role role, boolean actif,
			String numero, String codeMassar, String filiere, NiveauResponse niveau, String codeEnseignant,
			String grade, String specialite) {

		public static CompteResponse depuis(Utilisateur compte) {
			return new CompteResponse(compte.getId(), compte.getCourriel(), compte.getPrenom(), compte.getNom(),
					compte.role(), compte.isActif(), compte.getNumero(), compte.getCodeMassar(), compte.getFiliere(),
					NiveauResponse.depuis(compte.getNiveau()), compte.getCodeEnseignant(), compte.getGrade(),
					compte.getSpecialite());
		}
	}
}
