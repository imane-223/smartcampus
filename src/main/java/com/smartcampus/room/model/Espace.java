package com.smartcampus.room.model;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "espaces")
public class Espace {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "code", nullable = false, length = 20)
	private String code;

	@Column(name = "libelle", nullable = false, length = 120)
	private String libelle;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "categorie_id", nullable = false)
	private CategorieEspace categorie;

	@Column(name = "capacite", nullable = false)
	private int capacite;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "batiment_id", nullable = false)
	private Batiment batiment;

	@Column(name = "etage", nullable = false)
	private int etage;

	@Enumerated(EnumType.STRING)
	@Column(name = "statut", nullable = false, length = 20)
	private StatutEspace statut = StatutEspace.ACTIF;

	@Column(name = "cree_le", nullable = false, updatable = false)
	private Instant creeLe;

	@Column(name = "modifie_le", nullable = false)
	private Instant modifieLe;

	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(name = "espace_equipement", joinColumns = @JoinColumn(name = "espace_id"),
			inverseJoinColumns = @JoinColumn(name = "equipement_id"))
	private Set<Equipement> equipements = new LinkedHashSet<>();

	protected Espace() {
		// JPA
	}

	public Espace(String code, String libelle, CategorieEspace categorie, int capacite, Batiment batiment, int etage,
			Instant maintenant) {
		this.code = code;
		this.libelle = libelle;
		this.categorie = categorie;
		this.capacite = capacite;
		this.batiment = batiment;
		this.etage = etage;
		this.creeLe = maintenant;
		this.modifieLe = maintenant;
	}

	public void modifier(String code, String libelle, CategorieEspace categorie, int capacite, Batiment batiment,
			int etage, StatutEspace statut, Collection<Equipement> equipements, Instant maintenant) {
		this.code = code;
		this.libelle = libelle;
		this.categorie = categorie;
		this.capacite = capacite;
		this.batiment = batiment;
		this.etage = etage;
		this.statut = statut;
		definirEquipements(equipements);
		this.modifieLe = maintenant;
	}

	public void definirEquipements(Collection<Equipement> nouveaux) {
		equipements.clear();
		equipements.addAll(nouveaux);
	}

	public void changerStatut(StatutEspace statut, Instant maintenant) {
		this.statut = statut;
		modifieLe = maintenant;
	}

	public Long getId() {
		return id;
	}

	public String getCode() {
		return code;
	}

	public String getLibelle() {
		return libelle;
	}

	public CategorieEspace getCategorie() {
		return categorie;
	}

	public int getCapacite() {
		return capacite;
	}

	public Batiment getBatiment() {
		return batiment;
	}

	public int getEtage() {
		return etage;
	}

	public boolean isActif() {
		return statut == StatutEspace.ACTIF;
	}

	public StatutEspace getStatut() {
		return statut;
	}

	public Instant getCreeLe() {
		return creeLe;
	}

	public Instant getModifieLe() {
		return modifieLe;
	}

	public Set<Equipement> getEquipements() {
		return equipements;
	}

}
