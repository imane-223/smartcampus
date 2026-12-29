package com.smartcampus.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import com.smartcampus.common.ApiException;

class NotificationServiceTest {

	@Test
	void laLectureDUneNotificationEstReserveeASonDestinataire() {
		var base = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).generateUniqueName(true).build();
		try {
			var jdbc = new JdbcTemplate(base);
			jdbc.execute("""
					CREATE TABLE notifications (id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
					    utilisateur_id bigint NOT NULL, message varchar(255), type_objet varchar(30),
					    objet_id bigint, lue boolean NOT NULL DEFAULT false, cree_le timestamp with time zone,
					    courriel_a_envoyer_le timestamp with time zone, courriel_demo boolean)
					""");
			var service = new NotificationService(jdbc, Clock.systemUTC(), false, false);
			service.envoyer(42L, "Demande confirmée", "RESERVATION", 7L);
			var notifications = service.lister(42L, 0, 10);
			assertThat(notifications.totalElements()).isEqualTo(1);
			var notification = notifications.content().get(0);
			assertThat(notification.lue()).isFalse();
			assertThat(service.lister(43L, 0, 10).content()).isEmpty();
			assertThatThrownBy(() -> service.marquerLue(43L, notification.id())).isInstanceOf(ApiException.class);
			service.marquerLue(42L, notification.id());
			assertThat(service.lister(42L, 0, 10).content().get(0).lue()).isTrue();
		}
		finally {
			base.shutdown();
		}
	}
}
