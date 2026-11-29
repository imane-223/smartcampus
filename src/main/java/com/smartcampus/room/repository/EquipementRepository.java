package com.smartcampus.room.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartcampus.room.model.Equipement;

public interface EquipementRepository extends JpaRepository<Equipement, Long> {

	boolean existsByCode(String code);

	List<Equipement> findAllByOrderByLibelleAsc();

}
