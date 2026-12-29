package com.smartcampus.room.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartcampus.room.model.CategorieEspace;

public interface CategorieEspaceRepository extends JpaRepository<CategorieEspace, Long> {

	List<CategorieEspace> findAllByOrderByNomAsc();

	Optional<CategorieEspace> findByCode(String code);

	boolean existsByCode(String code);

	Optional<CategorieEspace> findByNomIgnoreCase(String nom);
}
