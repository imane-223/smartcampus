package com.smartcampus.room.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartcampus.room.model.Batiment;

public interface BatimentRepository extends JpaRepository<Batiment, Long> {

	List<Batiment> findAllByOrderByNomAsc();

	Optional<Batiment> findByNomIgnoreCase(String nom);
}
