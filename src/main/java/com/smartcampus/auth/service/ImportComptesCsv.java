package com.smartcampus.auth.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.smartcampus.common.ApiException;

/** Lit un CSV UTF-8, y compris les champs entre guillemets et les guillemets doublés. */
final class ImportComptesCsv {

	private static final List<String> COLONNES = List.of("courriel", "prenom", "nom", "role", "numero",
			"codeMassar", "filiere", "niveau", "codeEnseignant", "grade", "specialite");

	private static final int MAX_COMPTES = 200;

	private ImportComptesCsv() {
	}

	static List<Map<String, String>> lire(String texte) {
		if (texte.startsWith("\uFEFF")) {
			texte = texte.substring(1);
		}
		String premier = texte.split("\\R", 2)[0];
		char separateur = premier.indexOf(';') >= 0 ? ';' : ',';
		List<List<String>> lignes = separer(texte, separateur);
		if (lignes.size() < 2 || lignes.size() > MAX_COMPTES + 1) {
			throw invalide("Le fichier doit contenir de 1 à " + MAX_COMPTES + " comptes.");
		}
		List<String> entetes = lignes.get(0).stream().map(String::strip).toList();
		if (!entetes.equals(COLONNES)) {
			throw invalide("L'en-tête doit être : " + String.join(String.valueOf(separateur), COLONNES) + ".");
		}

		List<Map<String, String>> comptes = new ArrayList<>();
		for (int i = 1; i < lignes.size(); i++) {
			List<String> ligne = lignes.get(i);
			if (ligne.size() != entetes.size()) {
				throw invalide("Ligne " + (i + 1) + " : le nombre de colonnes est incorrect.");
			}
			Map<String, String> compte = new HashMap<>();
			for (int j = 0; j < entetes.size(); j++) {
				compte.put(entetes.get(j), ligne.get(j).strip());
			}
			comptes.add(compte);
		}
		return comptes;
	}

	private static List<List<String>> separer(String texte, char separateur) {
		List<List<String>> lignes = new ArrayList<>();
		List<String> ligne = new ArrayList<>();
		StringBuilder valeur = new StringBuilder();
		boolean cite = false;
		boolean ferme = false;
		for (int i = 0; i < texte.length(); i++) {
			char c = texte.charAt(i);
			if (cite) {
				if (c == '"' && i + 1 < texte.length() && texte.charAt(i + 1) == '"') {
					valeur.append(c);
					i++;
				}
				else if (c == '"') {
					cite = false;
					ferme = true;
				}
				else {
					valeur.append(c);
				}
			}
			else if (c == separateur || c == '\r' || c == '\n') {
				ligne.add(valeur.toString());
				valeur.setLength(0);
				ferme = false;
				if (c != separateur) {
					ajouterLigne(lignes, ligne);
					ligne = new ArrayList<>();
					if (c == '\r' && i + 1 < texte.length() && texte.charAt(i + 1) == '\n') {
						i++;
					}
				}
			}
			else if (c == '"' && valeur.isEmpty() && !ferme) {
				cite = true;
			}
			else if (ferme || c == '"') {
				throw invalide("Les guillemets du fichier CSV sont mal placés.");
			}
			else {
				valeur.append(c);
			}
		}
		if (cite) {
			throw invalide("Un champ entre guillemets n'est pas fermé.");
		}
		ligne.add(valeur.toString());
		ajouterLigne(lignes, ligne);
		return lignes;
	}

	private static void ajouterLigne(List<List<String>> lignes, List<String> ligne) {
		if (ligne.size() != 1 || !ligne.get(0).isBlank()) {
			lignes.add(ligne);
		}
	}

	static ApiException invalide(String message) {
		return ApiException.regleMetier("IMPORT_CSV_INVALIDE", message);
	}
}
