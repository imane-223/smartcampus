package com.smartcampus.booking.model;

import java.time.Instant;

import com.smartcampus.auth.model.Utilisateur;
import com.smartcampus.room.model.Espace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reservations")
public class Reservation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "espace_id", nullable = false, updatable = false)
	private Espace espace;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "utilisateur_id", nullable = false, updatable = false)
	private Utilisateur utilisateur;

	@Column(name = "debut", nullable = false, updatable = false)
	private Instant debut;

	@Column(name = "fin", nullable = false, updatable = false)
	private Instant fin;

	@Column(name = "motif", nullable = false, length = 200)
	private String motif;

	@Enumerated(EnumType.STRING)
	@Column(name = "statut", nullable = false, length = 20)
	private StatutReservation statut = StatutReservation.EN_ATTENTE;

	@Column(name = "cree_le", nullable = false, updatable = false)
	private Instant creeLe;

	@Column(name = "annulee_le")
	private Instant annuleeLe;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "annulee_par")
	private Utilisateur annuleePar;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "decide_par")
	private Utilisateur decidePar;

	@Column(name = "decide_le")
	private Instant decideLe;

	@Column(name = "motif_decision", length = 200)
	private String motifDecision;

	@Column(name = "motif_annulation", length = 200)
	private String motifAnnulation;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "blocage_id")
	private Blocage blocage;

	@Column(name = "modifie_le", nullable = false)
	private Instant modifieLe;

	protected Reservation() {
		// JPA
	}

	public Reservation(Espace espace, Utilisateur utilisateur, Instant debut, Instant fin, String motif,
			Instant maintenant) {
		this.espace = espace;
		this.utilisateur = utilisateur;
		this.debut = debut;
		this.fin = fin;
		this.motif = motif;
		this.creeLe = maintenant;
		this.modifieLe = maintenant;
	}

	public void annuler(Utilisateur par, String motif, Blocage blocage, Instant maintenant) {
		statut = StatutReservation.ANNULEE;
		annuleeLe = maintenant;
		annuleePar = par;
		motifAnnulation = motif;
		this.blocage = blocage;
		modifieLe = maintenant;
	}

	public void decider(boolean confirmee, Utilisateur par, String motif, Instant maintenant) {
		statut = confirmee ? StatutReservation.CONFIRMEE : StatutReservation.REFUSEE;
		decidePar = par;
		decideLe = maintenant;
		motifDecision = motif;
		modifieLe = maintenant;
	}

	public Instant getDecideLe() {
		return decideLe;
	}

	public Utilisateur getDecidePar() {
		return decidePar;
	}

	public String getMotifDecision() {
		return motifDecision;
	}

	public String getMotifAnnulation() {
		return motifAnnulation;
	}

	/** État à présenter : une réservation confirmée dont la fin est passée est terminée. */
	public EtatReservation etat(Instant maintenant) {
		return EtatReservation.de(statut, fin, maintenant);
	}

	public boolean estAnnulee() {
		return statut == StatutReservation.ANNULEE;
	}

	public Long getId() {
		return id;
	}

	public Espace getEspace() {
		return espace;
	}

	public Utilisateur getUtilisateur() {
		return utilisateur;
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

	public StatutReservation getStatut() {
		return statut;
	}

	public Instant getCreeLe() {
		return creeLe;
	}

	public Instant getAnnuleeLe() {
		return annuleeLe;
	}

	public Utilisateur getAnnuleePar() {
		return annuleePar;
	}

}
