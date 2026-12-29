package com.smartcampus.room.service;

import org.springframework.stereotype.Component;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.ApiException;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.StatutEspace;

/**
 * L'unique endroit qui décide si un utilisateur a le droit de réserver un espace.
 * <p>
 * Une seule source, deux usages : {@link #evaluer} alimente le champ {@code reservableParMoi}
 * des DTO d'espace (l'interdiction se voit dès la liste), {@link #exiger} refuse la création
 * d'une réservation. Toute nouvelle règle de ce type s'ajoute ici, et nulle part ailleurs.
 * <p>
 * Ne couvre que le droit sur l'espace : la disponibilité du créneau et la durée maximale
 * relèvent du module de réservation.
 */
@Component
public class PolitiqueReservationEspace {

	public DecisionReservation evaluer(UtilisateurConnecte utilisateur, Espace espace) {
		if (espace.getStatut() == StatutEspace.MAINTENANCE) {
			return DecisionReservation.refus("ESPACE_EN_MAINTENANCE", "Cet espace est en maintenance.");
		}
		if (espace.getStatut() == StatutEspace.ARCHIVE) {
			return DecisionReservation.refus("ESPACE_INACTIF", "Cet espace est archivé.");
		}
		return DecisionReservation.AUTORISEE;
	}

	/** Lève une erreur 422 portant le code et le motif du refus. */
	public void exiger(UtilisateurConnecte utilisateur, Espace espace) {
		DecisionReservation decision = evaluer(utilisateur, espace);
		if (!decision.autorisee()) {
			throw ApiException.regleMetier(decision.code(), decision.motif());
		}
	}

	/**
	 * @param autorisee vrai si la réservation est permise
	 * @param code      code d'erreur stable en cas de refus, sinon {@code null}
	 * @param motif     phrase affichable en cas de refus, sinon {@code null}
	 */
	public record DecisionReservation(boolean autorisee, String code, String motif) {

		static final DecisionReservation AUTORISEE = new DecisionReservation(true, null, null);

		static DecisionReservation refus(String code, String motif) {
			return new DecisionReservation(false, code, motif);
		}

	}

}
