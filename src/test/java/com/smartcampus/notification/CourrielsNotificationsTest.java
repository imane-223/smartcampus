package com.smartcampus.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionTemplate;

import com.smartcampus.IntegrationTestBase;

class CourrielsNotificationsTest extends IntegrationTestBase {

	@Autowired
	TransactionTemplate transaction;

	@Test
	void laNotificationEstDisponibleQuandLeSmtpEchouePuisReessayee() {
		Long destinataire = comptes.etudiant("destinataire@usms.ma").getId();
		var service = new NotificationService(jdbc, horloge, true, true);
		service.envoyer(destinataire, "Demande confirmée", "RESERVATION", 1L);
		var smtp = mock(JavaMailSender.class);
		doThrow(new MailSendException("SMTP indisponible")).doNothing().when(smtp).send(any(SimpleMailMessage.class));
		var expediteur = new CourrielsNotifications(jdbc, transaction, horloge, smtp,
				"smartcampus@example.test", "127.0.0.1", 1025, true);
		expediteur.traiter();
		assertThat(service.lister(destinataire, 0, 10).totalElements()).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT courriel_tentatives FROM notifications", Integer.class)).isEqualTo(1);

		horloge.avancer(Duration.ofMinutes(1));
		var autreMode = new CourrielsNotifications(jdbc, transaction, horloge, smtp,
				"smartcampus@example.test", "smtp.example.test", 587, false);
		autreMode.traiter();
		assertThat(jdbc.queryForObject("SELECT count(courriel_envoye_le) FROM notifications", Integer.class)).isZero();
		expediteur.traiter();
		var messages = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(smtp, times(2)).send(messages.capture());
		assertThat(messages.getValue().getTo()).containsExactly("destinataire@usms.ma");
		assertThat(messages.getValue().getText()).contains("Demande confirmée");
		assertThat(jdbc.queryForObject("SELECT count(courriel_envoye_le) FROM notifications", Integer.class)).isEqualTo(1);
	}
}
