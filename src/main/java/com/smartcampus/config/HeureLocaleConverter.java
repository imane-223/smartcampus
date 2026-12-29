package com.smartcampus.config;

import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Lit une heure de configuration au format ISO « 08:00 », indépendamment de la langue du
 * système (le format par défaut dépend de la locale : « 8:00 AM » sur un poste anglophone).
 */
@Component
@ConfigurationPropertiesBinding
public class HeureLocaleConverter implements Converter<String, LocalTime> {

	@Override
	public LocalTime convert(String source) {
		return LocalTime.parse(source.strip());
	}

}
