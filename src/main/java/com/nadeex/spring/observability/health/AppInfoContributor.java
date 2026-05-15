package com.nadeex.spring.observability.health;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.core.env.Environment;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Enriches the {@code /actuator/info} endpoint with application-level metadata.
 *
 * <p>The contributed {@code app} block contains:</p>
 * <ul>
 *   <li>{@code name} — value of {@code spring.application.name} (or {@code "unknown"})</li>
 *   <li>{@code profiles} — array of active Spring profiles</li>
 * </ul>
 *
 * <p>Example response fragment:</p>
 * <pre>{@code
 * {
 *   "app": {
 *     "name": "user-service",
 *     "profiles": ["dev"]
 *   }
 * }
 * }</pre>
 *
 * <p>Registered automatically by
 * {@link com.nadeex.spring.observability.config.ObservabilityAutoConfiguration}.
 * Override by declaring your own {@code @Bean InfoContributor} named
 * {@code appInfoContributor}.</p>
 */
@RequiredArgsConstructor
public class AppInfoContributor implements InfoContributor {

    private final Environment environment;

    @Override
    public void contribute(Info.Builder builder) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name",     environment.getProperty("spring.application.name", "unknown"));
        details.put("profiles", Arrays.asList(environment.getActiveProfiles()));
        builder.withDetail("app", details);
    }
}

