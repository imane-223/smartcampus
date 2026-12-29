package com.smartcampus.auth.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.smartcampus.auth.model.Utilisateur;

import jakarta.persistence.LockModeType;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long>, JpaSpecificationExecutor<Utilisateur> {

	Optional<Utilisateur> findByCourriel(String courriel);

	boolean existsByCourriel(String courriel);

	boolean existsByIdAndActifTrueAndVersionSession(Long id, long versionSession);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from Utilisateur u where u.id = :id")
	Optional<Utilisateur> verrouiller(@Param("id") Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from Utilisateur u where u.role = 'ADMINISTRATEUR' and u.actif = true order by u.id")
	List<Utilisateur> verrouillerAdministrateurs();

	@Query("select u.id from Utilisateur u where u.role = 'ADMINISTRATEUR' and u.actif = true order by u.id")
	List<Long> idsAdministrateursActifs();

	/**
	 * Charge le compte en le verrouillant (SELECT ... FOR UPDATE) : des tentatives de connexion
	 * simultanées sur le même compte sont comptées une à une, sans perte d'incrément.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from Utilisateur u where u.courriel = :courriel")
	Optional<Utilisateur> findByCourrielPourMiseAJour(@Param("courriel") String courriel);

}
