package com.smartcampus.auth.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Réglages du verrouillage de compte ({@code smartcampus.auth.*}).
 *
 * @param maxEchecs         nombre d'échecs consécutifs qui verrouille le compte
 * @param seuilAudit        nombre d'échecs à partir duquel chaque échec est tracé dans le journal
 * @param dureeVerrouillage durée du verrouillage
 */
@ConfigurationProperties("smartcampus.auth")
public record AuthProperties(@DefaultValue("5") int maxEchecs, @DefaultValue("3") int seuilAudit,
		@DefaultValue("15m") Duration dureeVerrouillage) {
}
