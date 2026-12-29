package com.smartcampus.common.audit;

/**
 * Journal des actions sensibles. Les services n'en connaissent que cette interface ;
 * l'implémentation persistante (table journal_audit, migration V4) arrive en phase 5.
 */
public interface JournalAudit {

	void enregistrer(EvenementAudit evenement);

}
