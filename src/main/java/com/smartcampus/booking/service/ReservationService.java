package com.smartcampus.booking.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.auth.service.UtilisateurService;
import com.smartcampus.booking.dto.DecisionReservationRequest;
import com.smartcampus.booking.dto.ReservationRequest;
import com.smartcampus.booking.dto.ReservationResponse;
import com.smartcampus.booking.dto.ReservationResponse.Auteur;
import com.smartcampus.booking.dto.ReservationResponse.EspaceResume;
import com.smartcampus.booking.model.Blocage;
import com.smartcampus.booking.model.EtatReservation;
import com.smartcampus.booking.model.Reservation;
import com.smartcampus.booking.model.StatutReservation;
import com.smartcampus.booking.repository.BlocageRepository;
import com.smartcampus.booking.repository.ReservationRepository;
import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;
import com.smartcampus.common.ViolationsSql;
import com.smartcampus.common.audit.ActionAudit;
import com.smartcampus.common.audit.EvenementAudit;
import com.smartcampus.common.audit.JournalAudit;
import com.smartcampus.notification.NotificationService;
import com.smartcampus.room.model.Espace;
import com.smartcampus.room.service.EspaceService;
import com.smartcampus.room.service.PolitiqueReservationEspace;

import jakarta.persistence.criteria.Predicate;

@Service
public class ReservationService {

	private final ReservationRepository reservations;
	private final BlocageRepository blocages;
	private final EspaceService espaces;
	private final UtilisateurService utilisateurs;
	private final PolitiqueReservationEspace politique;
	private final ReglesReservation regles;
	private final JournalAudit journal;
	private final NotificationService notifications;
	private final Clock clock;

	public ReservationService(ReservationRepository reservations, BlocageRepository blocages, EspaceService espaces,
			UtilisateurService utilisateurs, PolitiqueReservationEspace politique, ReglesReservation regles,
			JournalAudit journal, NotificationService notifications, Clock clock) {
		this.reservations = reservations;
		this.blocages = blocages;
		this.espaces = espaces;
		this.utilisateurs = utilisateurs;
		this.politique = politique;
		this.regles = regles;
		this.journal = journal;
		this.notifications = notifications;
		this.clock = clock;
	}

	@Transactional
	public ReservationResponse creer(ReservationRequest requete, UtilisateurConnecte utilisateur) {
		Espace espace = espaces.chargerEnVerrouillant(requete.espaceId(), utilisateur);
		Instant maintenant = clock.instant();
		politique.exiger(utilisateur, espace);
		regles.verifier(utilisateur.role(), requete.debut(), requete.fin(), maintenant);
		exigerCreneauLibre(espace, requete.debut(), requete.fin());

		Reservation demande = reservations.save(new Reservation(espace, utilisateurs.reference(utilisateur.id()),
				requete.debut(), requete.fin(), requete.motif().strip(), maintenant));
		return versReponse(demande, utilisateur, contexte(maintenant));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public ReservationResponse decider(Long id, DecisionReservationRequest saisie, UtilisateurConnecte admin) {
		Reservation demande = chargerEnVerrouillant(id, admin);
		Instant maintenant = clock.instant();
		if (estAuteur(demande, admin)) {
			throw ApiException.accesRefuse("Vous ne pouvez pas décider de votre propre demande.");
		}
		if (demande.getStatut() != StatutReservation.EN_ATTENTE) {
			throw ApiException.conflit("DEMANDE_DEJA_TRAITEE", "Cette demande a déjà été traitée.");
		}

		boolean confirmee = saisie.confirmer();
		String motif = saisie.motif() == null || saisie.motif().isBlank() ? null : saisie.motif().strip();
		if (!confirmee && motif == null) {
			throw ApiException.regleMetier("MOTIF_DECISION_OBLIGATOIRE", "Indiquez le motif du refus.");
		}
		if (confirmee) {
			if (!demande.getDebut().isAfter(maintenant)) {
				throw ApiException.regleMetier("CRENEAU_PASSE", "Le créneau a déjà commencé.");
			}
			politique.exiger(admin, demande.getEspace());
			exigerCreneauLibre(demande.getEspace(), demande.getDebut(), demande.getFin());
		}
		var responsable = utilisateurs.reference(admin.id());
		demande.decider(confirmee, responsable, motif, maintenant);
		try {
			reservations.flush();
		}
		catch (RuntimeException ex) {
			if (ViolationsSql.estViolationExclusion(ex)) {
				throw creneauIndisponible();
			}
			throw ex;
		}
		notifier(demande, confirmee ? "Votre demande a été confirmée." : "Votre demande a été refusée.");
		if (confirmee) {
			for (Reservation concurrente : reservations.enAttenteSurCreneau(demande.getEspace().getId(),
					demande.getDebut(), demande.getFin())) {
				concurrente.decider(false, null, "Un autre créneau chevauchant cette demande a été confirmé.", maintenant);
				notifier(concurrente, "Votre demande a été refusée car un autre créneau a été confirmé.");
			}
		}
		return versReponse(demande, admin, contexte(maintenant));
	}

	@Transactional
	public ReservationResponse annuler(Long id, String motif, UtilisateurConnecte utilisateur) {
		Reservation reservation = chargerEnVerrouillant(id, utilisateur);
		Contexte contexte = contexte(clock.instant());
		DecisionAnnulation decision = decisionAnnulation(reservation, utilisateur, contexte);
		if (!decision.autorisee()) {
			throw new ApiException(decision.statut(), decision.code(), decision.motif());
		}
		reservation.annuler(utilisateurs.reference(utilisateur.id()), motif.strip(), null, contexte.maintenant());
		if (!estAuteur(reservation, utilisateur)) {
			journal.enregistrer(new EvenementAudit(ActionAudit.RESERVATION_ANNULEE_PAR_ADMIN, utilisateur.id(),
					"reservation:" + id, null));
			notifier(reservation, "L'administration a annulé votre réservation.");
		}
		return versReponse(reservation, utilisateur, contexte);
	}

	@Transactional(readOnly = true)
	public ReservationResponse consulter(Long id, UtilisateurConnecte utilisateur) {
		Reservation reservation = reservations.findById(id).orElseThrow(ReservationService::introuvable);
		if (!estAuteur(reservation, utilisateur) && !utilisateur.estAdministrateur()) {
			throw ApiException.accesRefuse("Vous ne pouvez consulter que vos propres réservations.");
		}
		return versReponse(reservation, utilisateur, contexte(clock.instant()));
	}

	@Transactional(readOnly = true)
	public PageResponse<ReservationResponse> miennes(UtilisateurConnecte utilisateur, boolean aVenir,
			int page, int size) {
		Contexte contexte = contexte(clock.instant());
		Page<Reservation> resultat = aVenir
				? reservations.aVenirDe(utilisateur.id(), contexte.maintenant(), page(page, size, Sort.by("debut", "id")))
				: reservations.findByUtilisateurId(utilisateur.id(), page(page, size, triRecent()));
		return PageResponse.depuis(resultat, r -> versReponse(r, utilisateur, contexte));
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional(readOnly = true)
	public PageResponse<ReservationResponse> toutes(Long espaceId, Long utilisateurId, Instant du, Instant au,
			EtatReservation statut, UtilisateurConnecte admin, int page, int size) {
		if (du != null && au != null && !au.isAfter(du)) {
			throw ApiException.requeteInvalide("Le paramètre « au » doit être postérieur à « du ».");
		}
		Contexte contexte = contexte(clock.instant());
		Specification<Reservation> filtre = (r, requete, cb) -> {
			List<Predicate> conditions = new ArrayList<>();
			if (espaceId != null) {
				conditions.add(cb.equal(r.get("espace").get("id"), espaceId));
			}
			if (utilisateurId != null) {
				conditions.add(cb.equal(r.get("utilisateur").get("id"), utilisateurId));
			}
			if (du != null) {
				conditions.add(cb.greaterThan(r.get("fin"), du));
			}
			if (au != null) {
				conditions.add(cb.lessThan(r.get("debut"), au));
			}
			if (statut == EtatReservation.TERMINEE) {
				conditions.add(cb.equal(r.get("statut"), StatutReservation.CONFIRMEE));
				conditions.add(cb.lessThanOrEqualTo(r.get("fin"), contexte.maintenant()));
			}
			else if (statut != null) {
				conditions.add(cb.equal(r.get("statut"), StatutReservation.valueOf(statut.name())));
				if (statut == EtatReservation.CONFIRMEE) {
					conditions.add(cb.greaterThan(r.get("fin"), contexte.maintenant()));
				}
			}
			return cb.and(conditions.toArray(Predicate[]::new));
		};
		return PageResponse.depuis(reservations.findAll(filtre, page(page, size, triRecent())),
				r -> versReponse(r, admin, contexte));
	}

	List<Reservation> impactBlocage(Long espaceId, Instant debut, Instant fin, Instant maintenant) {
		return reservations.confirmeesSurCreneau(espaceId, debut, fin).stream()
			.filter(r -> r.getFin().isAfter(maintenant)).toList();
	}

	List<ReservationResponse> decrire(List<Reservation> liste, UtilisateurConnecte admin, Instant maintenant) {
		Contexte contexte = contexte(maintenant);
		return liste.stream().map(r -> versReponse(r, admin, contexte)).toList();
	}

	void annulerPourBlocage(List<Reservation> concernees, Blocage blocage, UtilisateurConnecte admin, Instant maintenant) {
		var responsable = utilisateurs.reference(admin.id());
		for (Reservation reservation : concernees) {
			reservation.annuler(responsable, "Salle bloquée", blocage, maintenant);
			journal.enregistrer(new EvenementAudit(ActionAudit.RESERVATION_ANNULEE_PAR_ADMIN, admin.id(),
					"reservation:" + reservation.getId(), "Salle bloquée"));
			notifier(reservation, "Votre réservation a été annulée car la salle a été bloquée.");
		}
	}

	List<ReservationResponse> annuleesParBlocage(Long blocageId, UtilisateurConnecte admin, Instant maintenant) {
		return decrire(reservations.findByBlocageIdOrderByDebutAscIdAsc(blocageId), admin, maintenant);
	}

	private Reservation chargerEnVerrouillant(Long id, UtilisateurConnecte utilisateur) {
		Long espaceId = reservations.espaceDe(id).orElseThrow(ReservationService::introuvable);
		// Les réservations restent annulables même quand leur espace a été archivé.
		espaces.verrouillerPourPlanning(espaceId);
		Reservation reservation = reservations.findById(id).orElseThrow(ReservationService::introuvable);
		if (!estAuteur(reservation, utilisateur) && !utilisateur.estAdministrateur()) {
			throw ApiException.accesRefuse("Vous ne pouvez agir que sur vos propres réservations.");
		}
		return reservation;
	}

	private void exigerCreneauLibre(Espace espace, Instant debut, Instant fin) {
		if (!blocages.surCreneau(espace.getId(), debut, fin).isEmpty()) {
			throw ApiException.conflit("ESPACE_BLOQUE", "Cet espace est bloqué sur ce créneau.");
		}
		if (reservations.existeConfirmeeSurCreneau(espace.getId(), debut, fin)) {
			throw creneauIndisponible();
		}
	}

	private DecisionAnnulation decisionAnnulation(Reservation reservation, UtilisateurConnecte utilisateur,
			Contexte contexte) {
		if (!estAuteur(reservation, utilisateur) && !utilisateur.estAdministrateur()) {
			return new DecisionAnnulation(HttpStatus.FORBIDDEN, "ACCES_REFUSE",
					"Vous ne pouvez annuler que vos propres réservations.");
		}
		if (reservation.estAnnulee()) {
			return new DecisionAnnulation(HttpStatus.CONFLICT, "RESERVATION_DEJA_ANNULEE", "La réservation est déjà annulée.");
		}
		if (reservation.getStatut() == StatutReservation.REFUSEE) {
			return new DecisionAnnulation(HttpStatus.CONFLICT, "DEMANDE_REFUSEE", "La demande a déjà été refusée.");
		}
		if (!reservation.getFin().isAfter(contexte.maintenant())) {
			return new DecisionAnnulation(HttpStatus.CONFLICT, "RESERVATION_TERMINEE", "Le créneau est terminé.");
		}
		if (!utilisateur.estAdministrateur() && reservation.getDebut().isBefore(contexte.limiteAnnulation())) {
			return new DecisionAnnulation(HttpStatus.UNPROCESSABLE_ENTITY, "DELAI_ANNULATION_DEPASSE",
					"Le délai d'annulation est dépassé. Contactez l'administration.");
		}
		return DecisionAnnulation.AUTORISEE;
	}

	private ReservationResponse versReponse(Reservation reservation, UtilisateurConnecte courant, Contexte contexte) {
		boolean decision = courant.estAdministrateur() && !estAuteur(reservation, courant)
				&& reservation.getStatut() == StatutReservation.EN_ATTENTE;
		return new ReservationResponse(reservation.getId(), EspaceResume.depuis(reservation.getEspace()),
				Auteur.depuis(reservation.getUtilisateur()), reservation.getDebut(), reservation.getFin(),
				reservation.getMotif(), reservation.etat(contexte.maintenant()), reservation.getCreeLe(),
				reservation.getAnnuleeLe(), reservation.getAnnuleePar() != null
						&& !reservation.getAnnuleePar().getId().equals(reservation.getUtilisateur().getId()),
				decisionAnnulation(reservation, courant, contexte).autorisee(), reservation.getMotifAnnulation(),
				reservation.getDecideLe(), reservation.getMotifDecision(),
				courant.estAdministrateur() && reservation.getDecidePar() != null
						? Auteur.depuis(reservation.getDecidePar()) : null,
				decision, decision && reservation.getDebut().isAfter(contexte.maintenant())
						&& reservation.getEspace().isActif());
	}

	private void notifier(Reservation reservation, String message) {
		notifications.envoyer(reservation.getUtilisateur().getId(), message, "RESERVATION", reservation.getId());
	}

	private Contexte contexte(Instant maintenant) {
		Duration delai = regles.delaiAnnulation();
		return new Contexte(maintenant, maintenant.plus(delai));
	}

	private static boolean estAuteur(Reservation reservation, UtilisateurConnecte utilisateur) {
		return reservation.getUtilisateur().getId().equals(utilisateur.id());
	}

	private static PageRequest page(int page, int size, Sort tri) {
		return PageRequest.of(Math.max(0, page), PageResponse.borner(size), tri);
	}

	private static Sort triRecent() {
		return Sort.by(Sort.Direction.DESC, "debut", "id");
	}

	private static ApiException introuvable() {
		return ApiException.introuvable("Réservation introuvable.");
	}

	private static ApiException creneauIndisponible() {
		return ApiException.conflit("CRENEAU_INDISPONIBLE", "Cet espace est déjà réservé sur ce créneau.");
	}

	private record Contexte(Instant maintenant, Instant limiteAnnulation) {
	}

	private record DecisionAnnulation(HttpStatus statut, String code, String motif) {
		static final DecisionAnnulation AUTORISEE = new DecisionAnnulation(null, null, null);

		boolean autorisee() {
			return statut == null;
		}
	}
}
