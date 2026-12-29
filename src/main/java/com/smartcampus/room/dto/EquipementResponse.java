package com.smartcampus.room.dto;

import com.smartcampus.room.model.Equipement;

public record EquipementResponse(Long id, String code, String libelle) {

	public static EquipementResponse depuis(Equipement equipement) {
		return new EquipementResponse(equipement.getId(), equipement.getCode(), equipement.getLibelle());
	}

}
