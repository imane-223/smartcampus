package com.smartcampus.booking.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.smartcampus.booking.model.Blocage;

public interface BlocageRepository extends JpaRepository<Blocage, Long> {

	@Query("""
			select b from Blocage b
			where b.espace.id = :espaceId and b.leveLe is null and b.debut < :fin and b.fin > :debut
			order by b.debut
			""")
	List<Blocage> surCreneau(@Param("espaceId") Long espaceId, @Param("debut") Instant debut,
			@Param("fin") Instant fin);

	@Query("select distinct b.espace.id from Blocage b where b.leveLe is null and b.debut < :fin and b.fin > :debut")
	Set<Long> espacesBloquesSurCreneau(@Param("debut") Instant debut, @Param("fin") Instant fin);

	/** Blocages en cours ou à venir. */
	@Query("select b from Blocage b where b.leveLe is null and b.fin > :maintenant order by b.debut")
	List<Blocage> nonTermines(@Param("maintenant") Instant maintenant);

	List<Blocage> findAllByOrderByDebutAsc();

	@Query("select b.espace.id from Blocage b where b.id = :id")
	Optional<Long> espaceDe(@Param("id") Long id);

}
