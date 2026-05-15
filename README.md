# nadeex-spring-observability

[![CI](https://github.com/Nadee95/nadeex-spring-observability/actions/workflows/ci.yml/badge.svg)](https://github.com/Nadee95/nadeex-spring-observability/actions/workflows/ci.yml)
[![GitHub Packages](https://img.shields.io/badge/GitHub%20Packages-0.1.0-blue)](https://github.com/Nadee95/nadeex-spring-observability/packages)

Spring Boot auto-configuration for production-grade observability.  
Zero configuration required — add one dependency and all services get consistent metrics, tracing MDC bridge, and health endpoints.

## What you get

| Component | Description |
|---|---|
| `spring-boot-starter-actuator` | Transitive `api` dep — services don't need to declare it |
| `micrometer-registry-prometheus` | Transitive `api` dep — Prometheus scrape endpoint at `/actuator/prometheus` |
| `ObservabilityDefaultsEnvironmentPostProcessor` | Sets default `management.*` properties at lowest priority (services can override) |
| `TraceMdcFilter` | Injects `traceId`/`spanId` from Micrometer `Tracer` into SLF4J MDC + `X-Trace-ID` response header |
| `AppInfoContributor` | Enriches `/actuator/info` with `app.name` and `app.profiles` |
| `ObservabilityProperties` | `@ConfigurationProperties("app.observability")` for sampling probability and OTLP endpoint |

## Default management properties (library-provided, lowest priority)

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: always
  tracing:
    sampling:
      probability: 1.0
```

Services can remove these lines from their own `application.yml` — the library provides them automatically.  
Override any of them by redeclaring in your service's config.

## Installation

### Gradle (Kotlin DSL)

```kotlin
repositories {
    maven {
        name = "GitHubPackages-Observability"
        url = uri("https://maven.pkg.github.com/Nadee95/nadeex-spring-observability")
        credentials {
            username = System.getenv("GITHUB_ACTOR")
            password = System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    implementation("com.nadeex.spring:observability:0.1.0")

    // Still needed — choose your tracing bridge (OTel recommended for Jaeger):
    implementation("io.micrometer:micrometer-tracing-bridge-otel")
    implementation("io.opentelemetry:opentelemetry-exporter-otlp")
    // OR Brave/Zipkin:
    // implementation("io.micrometer:micrometer-tracing-bridge-brave")
    // implementation("io.zipkin.reporter2:zipkin-reporter-brave")
}
```

## Package structure

```
com.nadeex.spring.observability
├── config/
│   └── ObservabilityAutoConfiguration   — @AutoConfiguration; registers all beans
├── env/
│   └── ObservabilityDefaultsEnvironmentPostProcessor — management.* defaults
├── filter/
│   └── TraceMdcFilter                   — traceId/spanId → MDC + X-Trace-ID header
│         Registered at HIGHEST_PRECEDENCE + 10 (after tracing filter, before most others)
│         Only registered when Tracer bean is present (@ConditionalOnBean)
│         No @Component — registered via FilterRegistrationBean in auto-config
├── health/
│   └── AppInfoContributor               — contributes app.name + app.profiles to /actuator/info
└── properties/
    └── ObservabilityProperties          — @ConfigurationProperties("app.observability")
          Fields: tracing.samplingProbability (1.0), tracing.endpoint ("http://localhost:4318/v1/traces")
```

## Service-level YAML (minimum required after adding this library)

Services only need to specify environment-specific overrides:

```yaml
# Only needed if using Jaeger (OTLP exporter)
management:
  otlp:
    tracing:
      endpoint: http://localhost:4318/v1/traces  # or http://jaeger:4318/v1/traces

# Override sampling in production:
# management:
#   tracing:
#     sampling:
#       probability: 0.1
```

## Filter order

| Order | Filter |
|---|---|
| `HIGHEST_PRECEDENCE` (Integer.MIN_VALUE) | `TenantResolutionFilter` (nadeex-multitenancy) |
| `HIGHEST_PRECEDENCE + 1` | Spring Boot `ServerHttpObservationFilter` (sets trace context) |
| `HIGHEST_PRECEDENCE + 10` | `TraceMdcFilter` (reads trace → MDC) |
| `HIGHEST_PRECEDENCE + 100` | `CorrelationIdFilter` (nadeex-logging) |

## Overriding beans

All beans use `@ConditionalOnMissingBean`. Declare your own to override:

```java
// Custom info contributor — replaces the default
@Bean
public AppInfoContributor appInfoContributor(Environment environment) {
    return new AppInfoContributor(environment) {
        @Override
        public void contribute(Info.Builder builder) {
            super.contribute(builder);
            builder.withDetail("version", "1.2.3");
        }
    };
}

// Disable TraceMdcFilter entirely
@Bean(name = "traceMdcFilterRegistration")
public FilterRegistrationBean<?> noOpTracer() {
    FilterRegistrationBean<Filter> reg = new FilterRegistrationBean<>(
        (req, res, chain) -> chain.doFilter(req, res));
    reg.setEnabled(false);
    return reg;
}
```

## Dependencies

| Dependency | Scope | Notes |
|---|---|---|
| `spring-boot-starter-actuator` | `api` | Consumers get it transitively |
| `micrometer-registry-prometheus` | `api` | Consumers get it transitively |
| `micrometer-tracing` | `compileOnly` | API only — bring your own bridge |
| `spring-boot-starter-web` | `compileOnly` | Servlet API for `TraceMdcFilter` |

No external nadeex-library dependencies.

## License

MIT — see [LICENSE](LICENSE)

