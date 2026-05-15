package com.nadeex.spring.observability.env;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Provides low-priority default values for Spring Boot management/actuator properties.
 *
 * <p>These defaults are added to the <em>end</em> of the property source chain, meaning
 * any property set in the application's {@code application.yml} or environment variables
 * takes precedence and overrides them.</p>
 *
 * <p>Defaults provided:</p>
 * <ul>
 *   <li>{@code management.endpoints.web.exposure.include=health,info,metrics,prometheus}</li>
 *   <li>{@code management.endpoint.health.show-details=always}</li>
 *   <li>{@code management.tracing.sampling.probability=1.0}</li>
 * </ul>
 *
 * <p>Consuming services can remove the corresponding YAML block because the
 * library supplies these defaults automatically.</p>
 */
public class ObservabilityDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "nadeexObservabilityDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment,
                                       SpringApplication application) {
        // Skip if already registered (e.g. when running multiple application contexts in tests)
        if (environment.getPropertySources().contains(PROPERTY_SOURCE_NAME)) {
            return;
        }

        Map<String, Object> defaults = new LinkedHashMap<>();

        // Expose the four standard endpoints used across all nadeex services
        defaults.put("management.endpoints.web.exposure.include",
                "health,info,metrics,prometheus");

        // Always show health details (security-controlled via SecurityConfig in each service)
        defaults.put("management.endpoint.health.show-details", "always");

        // 100% sampling in dev — services override to 0.1 in production
        defaults.put("management.tracing.sampling.probability", "1.0");

        // Add at lowest priority — service-level config always wins
        environment.getPropertySources().addLast(
                new MapPropertySource(PROPERTY_SOURCE_NAME, defaults)
        );
    }
}

