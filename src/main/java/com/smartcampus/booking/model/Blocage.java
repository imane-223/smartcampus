package com.smartcampus.booking.model;

import java.time.Instant;

import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.room.model.Espace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Indisponibilité d'un espace posée par un administrateur (maintenance, travaux, examen...). */
@Entity
@Table(name = "blocages")
public class Blocage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "espace_id", nullable = false, updatable = false)
	private Espace espace;

	@Column(name = "debut", nullable = false, updatable = false)
	private Instant debut;

	@Column(name = "fin", nullable = false, updatable = false)
	private Instant fin;

	@Column(name = "motif", nullable = false, length = 200)
	private String motif;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "cree_par", nullable = false, updatable = false)
	private Utilisateur creePar;

	@Column(name = "cree_le", nullable = false, updatable = false)
	private Instant creeLe;

	@Column(name = "leve_le")
	private Instant leveLe;

	protected Blocage() {
		// JPA
	}

	public Blocage(Espace espace, Instant debut, Instant fin, String motif, Utilisateur creePar, Instant maintenant) {
		this.espace = espace;
		this.debut = debut;
		this.fin = fin;
		this.motif = motif;
		this.creePar = creePar;
		this.creeLe = maintenant;
	}

	public Long getId() {
		return id;
	}

	public Espace getEspace() {
		return espace;
	}

	public Instant getDebut() {
		return debut;
	}

	public Instant getFin() {
		return fin;
	}

	public String getMotif() {
		return motif;
	}

	public Utilisateur getCreePar() {
		return creePar;
	}

	public Instant getCreeLe() {
		return creeLe;
	}

	public Instant getLeveLe() {
		return leveLe;
	}

	public void lever(Instant maintenant) {
		leveLe = maintenant;
	}

}
