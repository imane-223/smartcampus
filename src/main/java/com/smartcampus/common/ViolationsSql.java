package com.smartcampus.common;

import java.sql.SQLException;

/** Lecture des refus de la base, sans dépendre du pilote JDBC. */
public final class ViolationsSql {

	/** SQLSTATE PostgreSQL « exclusion_violation ». */
	private static final String EXCLUSION = "23P01";

	private ViolationsSql() {
	}

	/** Vrai si l'exception provient du refus d'une contrainte EXCLUDE. */
	public static boolean estViolationExclusion(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql && EXCLUSION.equals(sql.getSQLState())) {
				return true;
			}
			if (cause.getCause() == cause) {
				break;
			}
		}
		return false;
	}

}
