package com.nadeex.spring.observability;

import com.nadeex.spring.observability.env.ObservabilityDefaultsEnvironmentPostProcessor;
import com.nadeex.spring.observability.filter.TraceMdcFilter;
import com.nadeex.spring.observability.health.AppInfoContributor;
import com.nadeex.spring.observability.properties.ObservabilityProperties;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.test.simple.SimpleTracer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit tests for nadeex-spring-observability components.
 */
class ObservabilityTest {

    // ── TraceMdcFilter ────────────────────────────────────────────────────────

    @AfterEach
    void clearMdc() {
        MDC.remove(TraceMdcFilter.MDC_TRACE_ID);
        MDC.remove(TraceMdcFilter.MDC_SPAN_ID);
    }

    @Test
    @DisplayName("TraceMdcFilter: injects traceId and spanId into MDC when span is active")
    void traceMdcFilter_withActiveSpan_injectsMdcAndHeader() throws Exception {
        Tracer tracer     = mock(Tracer.class);
        Span span         = mock(Span.class);
        TraceContext ctx  = mock(TraceContext.class);

        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(ctx);
        when(ctx.traceId()).thenReturn("abc123");
        when(ctx.spanId()).thenReturn("def456");

        TraceMdcFilter filter = new TraceMdcFilter(tracer);
        MockHttpServletRequest  request  = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Capture MDC values during filter execution
        String[] capturedTrace = new String[1];
        String[] capturedSpan  = new String[1];
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req,
                                 jakarta.servlet.ServletResponse res)
                    throws java.io.IOException, jakarta.servlet.ServletException {
                capturedTrace[0] = MDC.get(TraceMdcFilter.MDC_TRACE_ID);
                capturedSpan[0]  = MDC.get(TraceMdcFilter.MDC_SPAN_ID);
            }
        };

        filter.doFilter(request, response, chain);

        assertThat(capturedTrace[0]).isEqualTo("abc123");
        assertThat(capturedSpan[0]).isEqualTo("def456");
        assertThat(response.getHeader(TraceMdcFilter.HEADER_TRACE_ID)).isEqualTo("abc123");
    }

    @Test
    @DisplayName("TraceMdcFilter: clears MDC after request completes")
    void traceMdcFilter_afterRequest_clearsMdc() throws Exception {
        Tracer tracer    = mock(Tracer.class);
        Span span        = mock(Span.class);
        TraceContext ctx = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(ctx);
        when(ctx.traceId()).thenReturn("aaa");
        when(ctx.spanId()).thenReturn("bbb");

        TraceMdcFilter filter = new TraceMdcFilter(tracer);
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                new MockFilterChain());

        assertThat(MDC.get(TraceMdcFilter.MDC_TRACE_ID)).isNull();
        assertThat(MDC.get(TraceMdcFilter.MDC_SPAN_ID)).isNull();
    }

    @Test
    @DisplayName("TraceMdcFilter: handles null span gracefully — no MDC, no header")
    void traceMdcFilter_withNoActiveSpan_doesNotSetMdcOrHeader() throws Exception {
        Tracer tracer = mock(Tracer.class);
        when(tracer.currentSpan()).thenReturn(null);

        TraceMdcFilter filter = new TraceMdcFilter(tracer);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

        assertThat(MDC.get(TraceMdcFilter.MDC_TRACE_ID)).isNull();
        assertThat(MDC.get(TraceMdcFilter.MDC_SPAN_ID)).isNull();
        assertThat(response.getHeader(TraceMdcFilter.HEADER_TRACE_ID)).isNull();
    }

    @Test
    @DisplayName("TraceMdcFilter: clears MDC even when filter chain throws")
    void traceMdcFilter_whenChainThrows_stillClearsMdc() throws Exception {
        Tracer tracer    = mock(Tracer.class);
        Span span        = mock(Span.class);
        TraceContext ctx = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(ctx);
        when(ctx.traceId()).thenReturn("t1");
        when(ctx.spanId()).thenReturn("s1");

        TraceMdcFilter filter = new TraceMdcFilter(tracer);
        MockFilterChain failingChain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req,
                                 jakarta.servlet.ServletResponse res)
                    throws java.io.IOException, jakarta.servlet.ServletException {
                throw new jakarta.servlet.ServletException("boom");
            }
        };

        try {
            filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), failingChain);
        } catch (jakarta.servlet.ServletException ignored) { /* expected */ }

        assertThat(MDC.get(TraceMdcFilter.MDC_TRACE_ID)).isNull();
        assertThat(MDC.get(TraceMdcFilter.MDC_SPAN_ID)).isNull();
    }

    // ── AppInfoContributor ────────────────────────────────────────────────────

    @Test
    @DisplayName("AppInfoContributor: contributes app name and active profiles")
    void appInfoContributor_buildsAppDetail() {
        ConfigurableEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(
                new org.springframework.core.env.MapPropertySource("test",
                        java.util.Map.of("spring.application.name", "my-service")));

        AppInfoContributor contributor = new AppInfoContributor(env);
        Info.Builder builder = new Info.Builder();
        contributor.contribute(builder);
        Info info = builder.build();

        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> app = (java.util.Map<String, Object>) info.getDetails().get("app");
        assertThat(app).isNotNull();
        assertThat(app.get("name")).isEqualTo("my-service");
        assertThat(app.get("profiles")).isNotNull();
    }

    @Test
    @DisplayName("AppInfoContributor: falls back to 'unknown' when app name is not set")
    void appInfoContributor_withoutAppName_usesUnknown() {
        ConfigurableEnvironment env = new StandardEnvironment();
        AppInfoContributor contributor = new AppInfoContributor(env);
        Info.Builder builder = new Info.Builder();
        contributor.contribute(builder);
        Info info = builder.build();

        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> app = (java.util.Map<String, Object>) info.getDetails().get("app");
        assertThat(app.get("name")).isEqualTo("unknown");
    }

    // ── ObservabilityDefaultsEnvironmentPostProcessor ─────────────────────────

    @Test
    @DisplayName("EnvironmentPostProcessor: sets management endpoint defaults")
    void environmentPostProcessor_setsDefaults() {
        ObservabilityDefaultsEnvironmentPostProcessor processor =
                new ObservabilityDefaultsEnvironmentPostProcessor();
        ConfigurableEnvironment env = new StandardEnvironment();
        processor.postProcessEnvironment(env, mock(SpringApplication.class));

        assertThat(env.getProperty("management.endpoints.web.exposure.include"))
                .isEqualTo("health,info,metrics,prometheus");
        assertThat(env.getProperty("management.endpoint.health.show-details"))
                .isEqualTo("always");
        assertThat(env.getProperty("management.tracing.sampling.probability"))
                .isEqualTo("1.0");
    }

    @Test
    @DisplayName("EnvironmentPostProcessor: app-level property overrides library default")
    void environmentPostProcessor_appPropertyTakesPrecedence() {
        ObservabilityDefaultsEnvironmentPostProcessor processor =
                new ObservabilityDefaultsEnvironmentPostProcessor();
        ConfigurableEnvironment env = new StandardEnvironment();

        // Simulate app's application.yml override — must be added BEFORE the processor runs
        env.getPropertySources().addFirst(
                new org.springframework.core.env.MapPropertySource("appOverride",
                        java.util.Map.of("management.tracing.sampling.probability", "0.1")));

        processor.postProcessEnvironment(env, mock(SpringApplication.class));

        // App value wins because processor adds at LAST (lowest priority)
        assertThat(env.getProperty("management.tracing.sampling.probability"))
                .isEqualTo("0.1");
    }

    // ── ObservabilityProperties ───────────────────────────────────────────────

    @Test
    @DisplayName("ObservabilityProperties: default tracing values are correct")
    void observabilityProperties_defaults() {
        ObservabilityProperties props = new ObservabilityProperties();

        assertThat(props.getTracing().getSamplingProbability()).isEqualTo(1.0);
        assertThat(props.getTracing().getEndpoint())
                .isEqualTo("http://localhost:4318/v1/traces");
    }
}

