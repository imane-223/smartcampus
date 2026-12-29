package com.smartcampus.notification;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "smartcampus.courriel.enabled", havingValue = "true")
class CourrielsNotifications {

	private static final Logger log = LoggerFactory.getLogger(CourrielsNotifications.class);
	private static final int MAX_TENTATIVES = 5;

	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;
	private final Clock clock;
	private final JavaMailSender smtp;
	private final String expediteur;
	private final boolean demo;

	CourrielsNotifications(JdbcTemplate jdbc, TransactionTemplate transaction, Clock clock, JavaMailSender smtp,
			@Value("${smartcampus.courriel.expediteur}") String expediteur,
			@Value("${spring.mail.host}") String hote, @Value("${spring.mail.port}") int port,
			@Value("${smartcampus.demo-data.enabled}") boolean demo) {
		if (hote.isBlank() || expediteur.isBlank()) {
			throw new IllegalStateException("Renseignez SMTP_HOST et SMTP_FROM pour activer les courriels.");
		}
		if (demo && (!(hote.equals("127.0.0.1") || hote.equals("localhost")) || port != 1025)) {
			throw new IllegalStateException("Le mode démonstration utilise uniquement le SMTP local sur le port 1025.");
		}
		this.jdbc = jdbc;
		this.transaction = transaction;
		this.clock = clock;
		this.smtp = smtp;
		this.expediteur = expediteur;
		this.demo = demo;
	}

	@Scheduled(fixedDelay = 3000)
	public void traiter() {
		for (int i = 0; i < 10; i++) {
			if (!Boolean.TRUE.equals(transaction.execute(statut -> envoyerSuivant()))) {
				return;
			}
		}
	}

	private boolean envoyerSuivant() {
		var suivants = jdbc.query("""
				SELECT n.id, n.message, n.courriel_tentatives, u.courriel, u.actif
				FROM notifications n JOIN utilisateurs u ON u.id = n.utilisateur_id
				WHERE n.courriel_demo = ? AND n.courriel_a_envoyer_le <= ?
				ORDER BY n.courriel_a_envoyer_le, n.id LIMIT 1 FOR UPDATE OF n SKIP LOCKED
				""", (rs, ligne) -> new Envoi(rs.getLong("id"), rs.getString("message"),
					rs.getInt("courriel_tentatives"), rs.getString("courriel"), rs.getBoolean("actif")),
				demo, Timestamp.from(clock.instant()));
		if (suivants.isEmpty()) {
			return false;
		}
		Envoi envoi = suivants.get(0);
		if (!envoi.compteActif()) {
			mettreAJour(envoi, null, null, envoi.tentatives());
			return true;
		}
		int tentatives = envoi.tentatives() + 1;
		try {
			var message = new SimpleMailMessage();
			message.setFrom(expediteur);
			message.setTo(envoi.destinataire());
			message.setSubject("SmartCampus · Nouvelle notification");
			message.setText(envoi.message() + "\n\nRetrouvez les détails dans les notifications de SmartCampus.");
			smtp.send(message);
		}
		catch (MailException e) {
			Timestamp reprise = tentatives < MAX_TENTATIVES
					? Timestamp.from(clock.instant().plus(Duration.ofMinutes(1L << (tentatives - 1)))) : null;
			log.warn("Échec de l'envoi SMTP pour la notification {} (tentative {}/{}, {}).",
					envoi.id(), tentatives, MAX_TENTATIVES, e.getClass().getSimpleName());
			mettreAJour(envoi, reprise, null, tentatives);
			return true;
		}
		mettreAJour(envoi, null, Timestamp.from(clock.instant()), tentatives);
		return true;
	}

	private void mettreAJour(Envoi envoi, Timestamp reprise, Timestamp envoyeLe, int tentatives) {
		jdbc.update("""
				UPDATE notifications SET courriel_a_envoyer_le = ?, courriel_envoye_le = ?, courriel_tentatives = ?
				WHERE id = ?
				""", reprise, envoyeLe, tentatives, envoi.id());
	}

	private record Envoi(long id, String message, int tentatives, String destinataire, boolean compteActif) {
	}
}
