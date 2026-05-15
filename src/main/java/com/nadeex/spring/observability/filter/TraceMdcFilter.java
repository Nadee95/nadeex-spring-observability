package com.nadeex.spring.observability.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Servlet filter that bridges Micrometer Tracing with SLF4J MDC.
 *
 * <p>After the tracing infrastructure has initialized a span for the incoming
 * request, this filter reads the current trace context and injects the
 * {@code traceId} and {@code spanId} values into the MDC so that every log
 * statement produced during the request automatically carries them.</p>
 *
 * <p>The filter also writes an {@code X-Trace-ID} response header so that
 * clients can correlate their requests with distributed traces in Jaeger.</p>
 *
 * <p>Both MDC keys are always cleared in a {@code finally} block to prevent
 * context leakage between requests on reused threads.</p>
 *
 * <p>Only registered when a {@link Tracer} bean is present on the classpath
 * and in the application context — see
 * {@link com.nadeex.spring.observability.config.ObservabilityAutoConfiguration}.</p>
 */
@RequiredArgsConstructor
public class TraceMdcFilter extends OncePerRequestFilter {

    /** MDC key for the distributed trace ID. */
    public static final String MDC_TRACE_ID = "traceId";

    /** MDC key for the current span ID. */
    public static final String MDC_SPAN_ID  = "spanId";

    /** HTTP response header carrying the trace ID back to the caller. */
    public static final String HEADER_TRACE_ID = "X-Trace-ID";

    private final Tracer tracer;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            Span currentSpan = tracer.currentSpan();
            if (currentSpan != null) {
                TraceContext ctx = currentSpan.context();
                String traceId = ctx.traceId();
                String spanId  = ctx.spanId();
                MDC.put(MDC_TRACE_ID, traceId);
                MDC.put(MDC_SPAN_ID,  spanId);
                response.setHeader(HEADER_TRACE_ID, traceId);
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_TRACE_ID);
            MDC.remove(MDC_SPAN_ID);
        }
    }
}

