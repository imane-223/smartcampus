package com.smartcampus.room.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.room.dto.EquipementRequest;
import com.smartcampus.room.dto.EquipementResponse;
import com.smartcampus.room.service.EquipementService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/equipements")
public class EquipementController {

	private final EquipementService equipementService;

	public EquipementController(EquipementService equipementService) {
		this.equipementService = equipementService;
	}

	@GetMapping
	public List<EquipementResponse> lister() {
		return equipementService.lister();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public EquipementResponse creer(@Valid @RequestBody EquipementRequest requete) {
		return equipementService.creer(requete);
	}

}
