package com.smartcampus.booking.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.smartcampus.booking.model.Reservation;

/**
 * Partout, deux créneaux semi-ouverts [debut, fin) se chevauchent si et seulement si
 * {@code a.debut < b.fin and a.fin > b.debut} : la même définition que tstzrange && en base.
 */
public interface ReservationRepository
		extends JpaRepository<Reservation, Long>, JpaSpecificationExecutor<Reservation> {

	@Query("select r.espace.id from Reservation r where r.id = :id")
	Optional<Long> espaceDe(@Param("id") Long id);

	@Query("""
			select count(r) > 0 from Reservation r
			where r.espace.id = :espaceId
			  and r.statut = com.smartcampus.booking.model.StatutReservation.CONFIRMEE
			  and r.debut < :fin and r.fin > :debut
			""")
	boolean existeConfirmeeSurCreneau(@Param("espaceId") Long espaceId, @Param("debut") Instant debut,
			@Param("fin") Instant fin);

	@Query("""
			select r from Reservation r
			where r.espace.id = :espaceId
			  and r.statut = com.smartcampus.booking.model.StatutReservation.CONFIRMEE
			  and r.debut < :fin and r.fin > :debut
			order by r.debut
			""")
	List<Reservation> confirmeesSurCreneau(@Param("espaceId") Long espaceId, @Param("debut") Instant debut,
			@Param("fin") Instant fin);

	@Query("""
			select r from Reservation r
			where r.espace.id = :espaceId and r.statut = 'EN_ATTENTE'
			  and r.debut < :fin and r.fin > :debut
			order by r.id
			""")
	List<Reservation> enAttenteSurCreneau(@Param("espaceId") Long espaceId, @Param("debut") Instant debut,
			@Param("fin") Instant fin);

	List<Reservation> findByBlocageIdOrderByDebutAscIdAsc(Long blocageId);

	@Query("""
			select distinct r.espace.id from Reservation r
			where r.statut = com.smartcampus.booking.model.StatutReservation.CONFIRMEE
			  and r.debut < :fin and r.fin > :debut
			""")
	Set<Long> espacesReservesSurCreneau(@Param("debut") Instant debut, @Param("fin") Instant fin);

	Page<Reservation> findByUtilisateurId(Long utilisateurId, Pageable pageable);

	@Query("""
			select r from Reservation r
			where r.utilisateur.id = :utilisateurId
			  and r.statut in ('CONFIRMEE', 'EN_ATTENTE')
			  and r.fin > :maintenant
			""")
	Page<Reservation> aVenirDe(@Param("utilisateurId") Long utilisateurId, @Param("maintenant") Instant maintenant,
			Pageable pageable);

}
