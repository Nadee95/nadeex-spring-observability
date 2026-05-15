package com.nadeex.spring.observability.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for {@code nadeex-spring-observability}.
 *
 * <p>Bind via {@code app.observability.*} in your {@code application.yml}.</p>
 *
 * <pre>{@code
 * app:
 *   observability:
 *     tracing:
 *       sampling-probability: 0.1     # 10% in production
 *       endpoint: http://jaeger:4318/v1/traces
 * }</pre>
 */
@Data
@ConfigurationProperties(prefix = "app.observability")
public class ObservabilityProperties {

    private Tracing tracing = new Tracing();

    /**
     * Tracing configuration for the Micrometer OTLP/Jaeger exporter.
     */
    @Data
    public static class Tracing {

        /**
         * Fraction of requests to sample. {@code 1.0} = 100% (dev),
         * {@code 0.1} = 10% (production). Defaults to {@code 1.0}.
         */
        private double samplingProbability = 1.0;

        /**
         * OTLP HTTP endpoint to which spans are exported.
         * Jaeger exposes this at {@code http://<host>:4318/v1/traces} by default.
         */
        private String endpoint = "http://localhost:4318/v1/traces";
    }
}

