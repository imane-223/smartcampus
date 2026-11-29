package com.smartcampus.support;

import java.time.Clock;
import java.util.List;

import com.smartcampus.room.model.Equipement;
import com.smartcampus.room.model.Batiment;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.model.StatutEspace;
import com.smartcampus.room.model.TypeEspace;
import com.smartcampus.room.repository.BatimentRepository;
import com.smartcampus.room.repository.CategorieEspaceRepository;
import com.smartcampus.room.repository.EquipementRepository;
import com.smartcampus.room.repository.EspaceRepository;

/** Fabrique d'espaces et d'équipements pour les tests. */
public class Lieux {

	private final EspaceRepository espaces;

	private final EquipementRepository equipements;
	private final CategorieEspaceRepository categories;
	private final BatimentRepository batiments;

	private final Clock clock;

	public Lieux(EspaceRepository espaces, EquipementRepository equipements, CategorieEspaceRepository categories,
			BatimentRepository batiments, Clock clock) {
		this.espaces = espaces;
		this.equipements = equipements;
		this.categories = categories;
		this.batiments = batiments;
		this.clock = clock;
	}

	public Espace espace(String code, TypeEspace type, int capacite, String batiment, Equipement... avec) {
		var categorie = categories.findByCode(type.name()).orElseThrow();
		var lieu = batiments.findByNomIgnoreCase(batiment).orElseGet(() -> batiments.save(new Batiment(batiment)));
		Espace espace = new Espace(code, "Espace " + code, categorie, capacite, lieu, 0, clock.instant());
		espace.definirEquipements(List.of(avec));
		return espaces.save(espace);
	}

	public Espace espaceInactif(String code, TypeEspace type) {
		Espace espace = espace(code, type, 30, "Bâtiment A");
		espace.changerStatut(StatutEspace.ARCHIVE, clock.instant());
		return espaces.save(espace);
	}

	public Equipement equipement(String code, String libelle) {
		return equipements.save(new Equipement(code, libelle));
	}

}
