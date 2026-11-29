package com.smartcampus.services;

import java.time.LocalDate;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.services.StatistiquesService.Statistiques;

@RestController
@RequestMapping("/api/statistiques")
public class StatistiquesController {

	private final StatistiquesService service;

	public StatistiquesController(StatistiquesService service) {
		this.service = service;
	}

	@GetMapping
	public Statistiques lire(@RequestParam(required = false) LocalDate du, @RequestParam(required = false) LocalDate au) {
		return service.lire(du, au);
	}

	@GetMapping("/export")
	public ResponseEntity<String> exporter(@RequestParam(required = false) LocalDate du,
			@RequestParam(required = false) LocalDate au) {
		String csv = service.exporter(service.lire(du, au));
		return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
			.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"smartcampus-statistiques.csv\"").body(csv);
	}
}
