package com.smartcampus.room.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories_espaces")
public class CategorieEspace {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 40)
	private String code;

	@Column(nullable = false, length = 100)
	private String nom;

	protected CategorieEspace() {
	}

	public CategorieEspace(String code, String nom) {
		modifier(code, nom);
	}

	public void modifier(String code, String nom) {
		this.code = code;
		this.nom = nom;
	}

	public Long getId() {
		return id;
	}

	public String getCode() {
		return code;
	}

	public String getNom() {
		return nom;
	}
}
