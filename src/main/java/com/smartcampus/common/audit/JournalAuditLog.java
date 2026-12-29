package com.smartcampus.common.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Implémentation provisoire : écrit dans les logs applicatifs, sous le logger « audit ».
 * Sera remplacée par l'écriture en base en phase 5.
 */
@Component
public class JournalAuditLog implements JournalAudit {

	private static final Logger log = LoggerFactory.getLogger("audit");

	@Override
	public void enregistrer(EvenementAudit evenement) {
		log.info("action={} acteur={} cible={} detail={}", evenement.action(), evenement.acteurId(),
				evenement.cible(), evenement.detail());
	}

}
