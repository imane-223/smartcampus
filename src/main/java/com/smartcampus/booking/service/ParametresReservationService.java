package com.smartcampus.booking.service;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.booking.service.ReservationProperties.DureeMax;
import com.smartcampus.common.ApiException;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
public class ParametresReservationService {

	private final JdbcTemplate jdbc;
	private final ReservationProperties defauts;
	private final Clock clock;

	public ParametresReservationService(JdbcTemplate jdbc, ReservationProperties defauts, Clock clock) {
		this.jdbc = jdbc;
		this.defauts = defauts;
		this.clock = clock;
	}

	public ReservationProperties charger() {
		Map<String, String> lues = jdbc.query("SELECT cle, valeur FROM parametres WHERE cle LIKE 'reservation.%'", rs -> {
			Map<String, String> valeurs = new LinkedHashMap<>();
			while (rs.next()) {
				valeurs.put(rs.getString("cle").substring("reservation.".length()), rs.getString("valeur"));
			}
			return valeurs;
		});
		if (lues.isEmpty()) {
			return defauts;
		}
		Parametres base = Parametres.depuis(defauts);
		return new Parametres(
				LocalTime.parse(lues.getOrDefault("ouverture", base.ouverture().toString())),
				LocalTime.parse(lues.getOrDefault("fermeture", base.fermeture().toString())),
				lues.containsKey("jours") ? Arrays.stream(lues.get("jours").split(","))
					.map(DayOfWeek::valueOf).collect(Collectors.toSet()) : base.joursOuverts(),
				entier(lues, "demande", base.delaiDemandeMinutes()), entier(lues, "annulation", base.delaiAnnulationMinutes()),
				entier(lues, "horizon", base.horizonJours()), entier(lues, "pas", base.granulariteMinutes()),
				entier(lues, "minimum", base.dureeMinMinutes()), entier(lues, "etudiant", base.maxEtudiantMinutes()),
				entier(lues, "enseignant", base.maxEnseignantMinutes()), entier(lues, "administrateur", base.maxAdminMinutes()))
			.versConfiguration(defauts);
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	public Parametres lire() {
		return Parametres.depuis(charger());
	}

	@PreAuthorize("hasRole('ADMINISTRATEUR')")
	@Transactional
	public Parametres modifier(Parametres saisie, UtilisateurConnecte admin) {
		ReservationProperties configuration;
		try {
			configuration = saisie.versConfiguration(defauts);
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.regleMetier("PARAMETRES_INCOHERENTS", ex.getMessage());
		}
		Timestamp maintenant = Timestamp.from(clock.instant());
		saisie.valeurs().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entree ->
			jdbc.update("""
					INSERT INTO parametres (cle, valeur, modifie_par, modifie_le) VALUES (?, ?, ?, ?)
					ON CONFLICT (cle) DO UPDATE SET valeur = EXCLUDED.valeur,
					    modifie_par = EXCLUDED.modifie_par, modifie_le = EXCLUDED.modifie_le
					""", "reservation." + entree.getKey(), entree.getValue(), admin.id(), maintenant));
		return Parametres.depuis(configuration);
	}

	private static int entier(Map<String, String> valeurs, String cle, int defaut) {
		return Integer.parseInt(valeurs.getOrDefault(cle, Integer.toString(defaut)));
	}

	public record Parametres(@NotNull LocalTime ouverture, @NotNull LocalTime fermeture,
			@NotEmpty @Size(max = 7) Set<@NotNull DayOfWeek> joursOuverts,
			@Min(0) @Max(525600) int delaiDemandeMinutes, @Min(0) @Max(525600) int delaiAnnulationMinutes,
			@Min(1) @Max(365) int horizonJours, @Min(1) @Max(720) int granulariteMinutes,
			@Min(1) @Max(1440) int dureeMinMinutes, @Min(1) @Max(1440) int maxEtudiantMinutes,
			@Min(1) @Max(1440) int maxEnseignantMinutes, @Min(1) @Max(1440) int maxAdminMinutes) {

		static Parametres depuis(ReservationProperties p) {
			return new Parametres(p.ouverture(), p.fermeture(), p.joursOuverts(), (int) p.delaiDemande().toMinutes(),
					(int) p.delaiAnnulation().toMinutes(), (int) p.horizon().toDays(), (int) p.granularite().toMinutes(),
					(int) p.dureeMin().toMinutes(), (int) p.dureeMax().etudiant().toMinutes(),
					(int) p.dureeMax().enseignant().toMinutes(), (int) p.dureeMax().administrateur().toMinutes());
		}

		ReservationProperties versConfiguration(ReservationProperties defauts) {
			return new ReservationProperties(defauts.fuseau(), Duration.ofMinutes(dureeMinMinutes),
					Duration.ofMinutes(granulariteMinutes), new DureeMax(Duration.ofMinutes(maxEtudiantMinutes),
							Duration.ofMinutes(maxEnseignantMinutes), Duration.ofMinutes(maxAdminMinutes)),
					Duration.ofDays(horizonJours), ouverture, fermeture, joursOuverts,
					Duration.ofMinutes(delaiDemandeMinutes), Duration.ofMinutes(delaiAnnulationMinutes));
		}

		Map<String, String> valeurs() {
			Map<String, String> valeurs = new LinkedHashMap<>();
			valeurs.put("ouverture", ouverture.toString());
			valeurs.put("fermeture", fermeture.toString());
			valeurs.put("jours", joursOuverts.stream().sorted().map(Enum::name).collect(Collectors.joining(",")));
			valeurs.put("demande", Integer.toString(delaiDemandeMinutes));
			valeurs.put("annulation", Integer.toString(delaiAnnulationMinutes));
			valeurs.put("horizon", Integer.toString(horizonJours));
			valeurs.put("pas", Integer.toString(granulariteMinutes));
			valeurs.put("minimum", Integer.toString(dureeMinMinutes));
			valeurs.put("etudiant", Integer.toString(maxEtudiantMinutes));
			valeurs.put("enseignant", Integer.toString(maxEnseignantMinutes));
			valeurs.put("administrateur", Integer.toString(maxAdminMinutes));
			return valeurs;
		}
	}
}
