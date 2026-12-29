package com.smartcampus.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smartcampus.auth.model.Niveau;

public interface NiveauRepository extends JpaRepository<Niveau, Long> {

	List<Niveau> findAllByOrderByIdAsc();

	Optional<Niveau> findByNom(String nom);
}
