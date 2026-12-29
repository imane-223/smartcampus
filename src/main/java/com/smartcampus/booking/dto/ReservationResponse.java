package com.smartcampus.booking.dto;

import java.time.Instant;

import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.booking.model.EtatReservation;
import com.smartcampus.room.model.Espace;

/**
 * @param statut                     état à afficher, calculé à la lecture (TERMINEE n'existe pas en base)
 * @param annuleeParUnAdministrateur vrai si l'annulation n'est pas le fait de l'auteur
 * @param annulableParMoi            vrai si l'utilisateur qui fait la requête peut l'annuler maintenant
 */
public record ReservationResponse(Long id, EspaceResume espace, Auteur auteur, Instant debut, Instant fin,
		String motif, EtatReservation statut, Instant creeLe, Instant annuleeLe, boolean annuleeParUnAdministrateur,
		boolean annulableParMoi, String motifAnnulation, Instant decideLe, String motifDecision,
		Auteur decidePar, boolean decidableParMoi, boolean confirmableParMoi) {

	public record EspaceResume(Long id, String code, String libelle, String type, String categorie) {

		public static EspaceResume depuis(Espace espace) {
			return new EspaceResume(espace.getId(), espace.getCode(), espace.getLibelle(),
					espace.getCategorie().getCode(), espace.getCategorie().getNom());
		}

	}

	public record Auteur(Long id, String prenom, String nom, String courriel) {

		public static Auteur depuis(Utilisateur utilisateur) {
			return new Auteur(utilisateur.getId(), utilisateur.getPrenom(), utilisateur.getNom(),
					utilisateur.getCourriel());
		}

	}

}
