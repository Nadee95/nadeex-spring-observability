# Changelog

All notable changes to `nadeex-spring-observability` will be documented here.

## [0.1.0] — 2026-05-15

### Added
- `ObservabilityAutoConfiguration` — Spring Boot `@AutoConfiguration` with `@ConditionalOnMissingBean` guards
- `TraceMdcFilter` — bridges Micrometer `Tracer` to SLF4J MDC (`traceId`, `spanId`) and writes `X-Trace-ID` response header; only registered when `Tracer` bean is present
- `AppInfoContributor` — enriches `/actuator/info` with `app.name` and `app.profiles`
- `ObservabilityDefaultsEnvironmentPostProcessor` — sets low-priority defaults for `management.endpoints.web.exposure.include`, `management.endpoint.health.show-details`, and `management.tracing.sampling.probability`
- `ObservabilityProperties` — `@ConfigurationProperties("app.observability")` for `tracing.samplingProbability` and `tracing.endpoint`
- Transitive `api` dependencies: `spring-boot-starter-actuator` and `micrometer-registry-prometheus`
- 8 unit tests — all passing

