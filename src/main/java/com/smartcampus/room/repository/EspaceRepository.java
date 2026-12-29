package com.smartcampus.room.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import com.smartcampus.room.model.Espace;

public interface EspaceRepository extends JpaRepository<Espace, Long>, JpaSpecificationExecutor<Espace> {

	boolean existsByCode(String code);

	boolean existsByCodeAndIdNot(String code, Long id);

	/**
	 * Charge un espace en verrouillant sa ligne jusqu'à la fin de la transaction : tout autre
	 * appelant de cette méthode pour le même espace attend son tour.
	 */
	@org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Espace e where e.id = :id")
	java.util.Optional<Espace> verrouiller(@org.springframework.data.repository.query.Param("id") Long id);

	boolean existsByCategorieId(Long id);

	boolean existsByBatimentId(Long id);

	@Query("select distinct e.batiment.nom from Espace e where e.statut = 'ACTIF' order by e.batiment.nom")
	List<String> batimentsActifs();

}
