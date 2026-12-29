package com.smartcampus.notification;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartcampus.common.ApiException;
import com.smartcampus.common.PageResponse;

@Service
public class NotificationService {

	private final JdbcTemplate jdbc;
	private final Clock clock;
	private final boolean courrielActif;
	private final boolean demo;

	public NotificationService(JdbcTemplate jdbc, Clock clock,
			@Value("${smartcampus.courriel.enabled}") boolean courrielActif,
			@Value("${smartcampus.demo-data.enabled}") boolean demo) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.courrielActif = courrielActif;
		this.demo = demo;
	}

	/** L'événement et la notification sont enregistrés dans la même transaction. */
	public void envoyer(Long utilisateurId, String message, String typeObjet, Long objetId) {
		Timestamp maintenant = Timestamp.from(clock.instant());
		jdbc.update("""
				INSERT INTO notifications (utilisateur_id, message, type_objet, objet_id, cree_le,
				    courriel_a_envoyer_le, courriel_demo)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				""", utilisateurId, message, typeObjet, objetId, maintenant, courrielActif ? maintenant : null, demo);
	}

	@Transactional(readOnly = true)
	public PageResponse<NotificationResponse> lister(Long utilisateurId, int page, int size) {
		PageRequest pagination = PageRequest.of(Math.max(0, page), PageResponse.borner(size));
		var contenu = jdbc.query("""
				SELECT id, message, type_objet, objet_id, lue, cree_le FROM notifications
				WHERE utilisateur_id = ? ORDER BY cree_le DESC, id DESC LIMIT ? OFFSET ?
				""", (rs, ligne) -> new NotificationResponse(rs.getLong("id"), rs.getString("message"),
						rs.getString("type_objet"), rs.getLong("objet_id"), rs.getBoolean("lue"),
						rs.getObject("cree_le", OffsetDateTime.class).toInstant()),
				utilisateurId, pagination.getPageSize(), pagination.getOffset());
		Long total = jdbc.queryForObject("SELECT count(*) FROM notifications WHERE utilisateur_id = ?",
				Long.class, utilisateurId);
		return new PageResponse<>(contenu, pagination.getPageNumber(), pagination.getPageSize(), total);
	}

	public void marquerLue(Long utilisateurId, Long id) {
		if (jdbc.update("UPDATE notifications SET lue = true WHERE id = ? AND utilisateur_id = ?", id,
				utilisateurId) == 0) {
			throw ApiException.introuvable("Notification introuvable.");
		}
	}

	public record NotificationResponse(Long id, String message, String typeObjet, Long objetId, boolean lue,
			Instant creeLe) {
	}
}
