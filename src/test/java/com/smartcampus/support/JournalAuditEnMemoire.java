package com.smartcampus.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.smartcampus.common.audit.ActionAudit;
import com.smartcampus.common.audit.EvenementAudit;
import com.smartcampus.common.audit.JournalAudit;

/** Journal d'audit qui retient les événements, pour que les tests puissent les vérifier. */
public class JournalAuditEnMemoire implements JournalAudit {

	private final List<EvenementAudit> evenements = new CopyOnWriteArrayList<>();

	@Override
	public void enregistrer(EvenementAudit evenement) {
		evenements.add(evenement);
	}

	public List<ActionAudit> actions() {
		return evenements.stream().map(EvenementAudit::action).toList();
	}

	public List<EvenementAudit> evenements() {
		return List.copyOf(evenements);
	}

	public void vider() {
		evenements.clear();
	}

}
