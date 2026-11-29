package com.smartcampus.room.dto;

import java.util.Comparator;
import java.util.List;

import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.StatutEspace;
import com.smartcampus.room.service.PolitiqueReservationEspace.DecisionReservation;

/**
 * @param reservableParMoi   vrai si l'utilisateur qui fait la requête a le droit de réserver cet espace
 * @param motifNonReservable phrase affichable quand {@code reservableParMoi} est faux, sinon {@code null}
 */
public record EspaceResponse(Long id, String code, String libelle, String type, Long categorieId, String categorie,
		int capacite, String batiment, Long batimentId, int etage, boolean actif, StatutEspace statut,
		List<EquipementResponse> equipements, boolean reservableParMoi, String motifNonReservable) {

	public static EspaceResponse depuis(Espace espace, DecisionReservation decision) {
		List<EquipementResponse> equipements = espace.getEquipements()
			.stream()
			.map(EquipementResponse::depuis)
			.sorted(Comparator.comparing(EquipementResponse::libelle))
			.toList();
		return new EspaceResponse(espace.getId(), espace.getCode(), espace.getLibelle(), espace.getCategorie().getCode(),
				espace.getCategorie().getId(), espace.getCategorie().getNom(), espace.getCapacite(),
				espace.getBatiment().getNom(), espace.getBatiment().getId(), espace.getEtage(), espace.isActif(),
				espace.getStatut(), equipements,
				decision.autorisee(), decision.motif());
	}

}
