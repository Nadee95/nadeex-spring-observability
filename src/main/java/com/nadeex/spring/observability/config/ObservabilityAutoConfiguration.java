package com.nadeex.spring.observability.config;

import com.nadeex.spring.observability.filter.TraceMdcFilter;
import com.nadeex.spring.observability.health.AppInfoContributor;
import com.nadeex.spring.observability.properties.ObservabilityProperties;
import io.micrometer.tracing.Tracer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;

/**
 * Spring Boot auto-configuration for {@code nadeex-spring-observability}.
 *
 * <p>Automatically registered beans:</p>
 * <ul>
 *   <li>{@link AppInfoContributor} — enriches {@code /actuator/info} with service name + profiles.</li>
 *   <li>{@link TraceMdcFilter} — injects {@code traceId}/{@code spanId} from Micrometer
 *       {@link Tracer} into SLF4J MDC and the {@code X-Trace-ID} response header.
 *       Only registered when a {@link Tracer} bean is available (i.e. when a Micrometer
 *       tracing bridge such as {@code micrometer-tracing-bridge-otel} is on the classpath).</li>
 * </ul>
 *
 * <p>Default management endpoint configuration (exposed via
 * {@link com.nadeex.spring.observability.env.ObservabilityDefaultsEnvironmentPostProcessor}):</p>
 * <ul>
 *   <li>{@code management.endpoints.web.exposure.include=health,info,metrics,prometheus}</li>
 *   <li>{@code management.endpoint.health.show-details=always}</li>
 *   <li>{@code management.tracing.sampling.probability=1.0}</li>
 * </ul>
 *
 * <p>All beans use {@link ConditionalOnMissingBean} — override any of them in your
 * application by declaring your own bean of the same type.</p>
 */
@AutoConfiguration
@EnableConfigurationProperties(ObservabilityProperties.class)
public class ObservabilityAutoConfiguration {

    /**
     * Contributes application metadata to {@code /actuator/info}.
     *
     * @param environment Spring environment from which app name and profiles are read
     * @return the info contributor
     */
    @Bean
    @ConditionalOnMissingBean(AppInfoContributor.class)
    public AppInfoContributor appInfoContributor(Environment environment) {
        return new AppInfoContributor(environment);
    }

    // ── Tracing MDC bridge ────────────────────────────────────────────────────

    /**
     * Nested configuration activated only when Micrometer Tracing is on the classpath.
     *
     * <p>Services that do not include a tracing bridge (e.g. config-server, eureka-server)
     * will not have the {@link TraceMdcFilter} registered — avoiding an unnecessary
     * dependency on a {@link Tracer} bean that doesn't exist.</p>
     */
    @Configuration
    @ConditionalOnClass(name = "io.micrometer.tracing.Tracer")
    static class TracingMdcConfiguration {

        /**
         * Registers {@link TraceMdcFilter} as a servlet filter running immediately
         * after the tracing infrastructure ({@code HIGHEST_PRECEDENCE + 10}) so that
         * trace IDs are always available in the MDC for the duration of the request.
         *
         * <p>Order breakdown:</p>
         * <ul>
         *   <li>{@link Ordered#HIGHEST_PRECEDENCE} — {@code TenantResolutionFilter} (nadeex-multitenancy)</li>
         *   <li>{@code HIGHEST_PRECEDENCE + 1}  — Spring Boot {@code ServerHttpObservationFilter} (sets trace)</li>
         *   <li>{@code HIGHEST_PRECEDENCE + 10} — {@link TraceMdcFilter} (reads trace → MDC)</li>
         * </ul>
         *
         * @param tracer the Micrometer tracer provided by the bridge on the service's classpath
         * @return the filter registration
         */
        @Bean
        @ConditionalOnBean(Tracer.class)
        @ConditionalOnMissingBean(name = "traceMdcFilterRegistration")
        public FilterRegistrationBean<TraceMdcFilter> traceMdcFilterRegistration(Tracer tracer) {
            TraceMdcFilter filter = new TraceMdcFilter(tracer);
            FilterRegistrationBean<TraceMdcFilter> registration =
                    new FilterRegistrationBean<>(filter);
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
            registration.addUrlPatterns("/*");
            return registration;
        }
    }
}

