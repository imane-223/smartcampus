package com.smartcampus.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/** Forme commune des réponses de liste paginées (voir docs/conventions.md, section 6). */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements) {

	public static final int TAILLE_PAR_DEFAUT = 20;

	public static final int TAILLE_MAX = 100;

	public static <E, T> PageResponse<T> depuis(Page<E> page, Function<E, T> conversion) {
		return new PageResponse<>(page.getContent().stream().map(conversion).toList(), page.getNumber(),
				page.getSize(), page.getTotalElements());
	}

	/** Ramène une taille de page demandée dans les bornes autorisées. */
	public static int borner(int taille) {
		return Math.max(1, Math.min(taille, TAILLE_MAX));
	}

}
