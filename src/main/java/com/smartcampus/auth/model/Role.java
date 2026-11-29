package com.smartcampus.auth.model;

/**
 * Profils de l'application. Tous utilisent le domaine institutionnel.
 */
public enum Role {

	ETUDIANT,
	ENSEIGNANT,
	ADMINISTRATEUR;

	public static final String DOMAINE = "usms.ma";
	private static final java.util.regex.Pattern COURRIEL =
			java.util.regex.Pattern.compile("[^@\\s]+@usms[.]ma");

	public String domaine() {
		return DOMAINE;
	}

	/** Vrai si le courriel normalisé appartient au domaine institutionnel. */
	public static boolean courrielInstitutionnel(String courriel) {
		return courriel != null && COURRIEL.matcher(courriel).matches();
	}

	/** Nom de l'autorité Spring Security correspondante. */
	public String autorite() {
		return "ROLE_" + name();
	}

}
