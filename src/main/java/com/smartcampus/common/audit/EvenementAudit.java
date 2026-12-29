package com.smartcampus.common.audit;

/**
 * Une entrée du journal d'audit.
 *
 * @param action   ce qui s'est passé
 * @param acteurId identifiant de l'utilisateur à l'origine de l'action, {@code null} s'il n'est pas authentifié
 * @param cible    ce sur quoi porte l'action (courriel du compte, identifiant de réservation...)
 * @param detail   précision libre, jamais de donnée secrète
 */
public record EvenementAudit(ActionAudit action, Long acteurId, String cible, String detail) {
}
