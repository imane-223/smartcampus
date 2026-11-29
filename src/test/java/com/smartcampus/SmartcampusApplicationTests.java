package com.smartcampus;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SmartcampusApplicationTests extends IntegrationTestBase {

	@Autowired
	Clock clock;

	@Test
	void leContexteDemarreSurUnPostgresql16() {
		String version = jdbc.queryForObject("SHOW server_version", String.class);
		assertThat(version).startsWith("16.");
	}

	@Test
	void lHorlogeApplicativeEstEnUtc() {
		assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
	}

}
