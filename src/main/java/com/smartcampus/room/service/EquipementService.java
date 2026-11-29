package com.smartcampus.room.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.common.ApiException;
import com.smartcampus.room.dto.EquipementRequest;
import com.smartcampus.room.dto.EquipementResponse;
import com.smartcampus.room.model.Equipement;
import com.smartcampus.room.repository.EquipementRepository;

@Service
public class EquipementService {

	private final EquipementRepository equipements;

	public EquipementService(EquipementRepository equipements) {
		this.equipements = equipements;
	}

	@Transactional(readOnly = true)
	public List<EquipementResponse> lister() {
		return equipements.findAllByOrderByLibelleAsc().stream().map(EquipementResponse::depuis).toList();
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public EquipementResponse creer(EquipementRequest requete) {
		String code = requete.code().strip().toUpperCase(Locale.ROOT);
		if (equipements.existsByCode(code)) {
			throw ApiException.conflit("CODE_EQUIPEMENT_DEJA_UTILISE",
					"Un équipement porte déjà le code " + code + ".");
		}
		return EquipementResponse.depuis(equipements.save(new Equipement(code, requete.libelle().strip())));
	}

}
