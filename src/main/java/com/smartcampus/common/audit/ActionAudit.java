package com.smartcampus.common.audit;

/** Actions sensibles tracées dans le journal d'audit. */
public enum ActionAudit {

	CONNEXION_REUSSIE,
	/** Au moins trois mots de passe refusés de suite sur un même compte. */
	CONNEXION_ECHECS_REPETES,
	COMPTE_VERROUILLE,
	COMPTE_CREE,
	COMPTE_DESACTIVE,
	RESERVATION_ANNULEE_PAR_ADMIN

}
