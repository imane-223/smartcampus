package com.smartcampus.room.dto;

import java.time.Instant;
import java.util.Set;

import com.smartcampus.room.model.StatutEspace;

/**
 * Critères de recherche d'espaces. Tout critère {@code null} ou vide est ignoré.
 *
 * @param q               texte cherché dans le code et le libellé
 * @param debut           avec {@code fin} : ne garder que les espaces libres sur tout le créneau
 * @param fin             fin (exclue) du créneau de disponibilité
 * @param equipementIds   ne garder que les espaces qui possèdent tous ces équipements
 * @param inclureInactifs n'a d'effet que pour un administrateur
 */
public record RechercheEspaces(String type, Long categorieId, Integer capaciteMin, String batiment, Long batimentId,
		StatutEspace statut, String q, Instant debut, Instant fin, Set<Long> equipementIds,
		boolean inclureInactifs, int page, int size) {
}
