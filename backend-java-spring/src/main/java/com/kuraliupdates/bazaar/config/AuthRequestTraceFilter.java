package com.kuraliupdates.bazaar.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Emits safe request lifecycle diagnostics for authentication endpoints.
 * Never records request bodies, identifiers, query strings, cookies or tokens.
 */
@Component
public class AuthRequestTraceFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(AuthRequestTraceFilter.class);
    private static final String REQUEST_ID = "requestId";
    private static final String RESPONSE_HEADER = "X-Request-Id";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path == null || !(path.equals("/auth") || path.startsWith("/auth/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        long startedAt = System.nanoTime();
        MDC.put(REQUEST_ID, requestId);
        response.setHeader(RESPONSE_HEADER, requestId);
        try {
            log.info("http.event=request_started method={} path={}", request.getMethod(), request.getServletPath());
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException exception) {
            log.warn("http.event=request_failed method={} path={} exception={}",
                    request.getMethod(), request.getServletPath(), exception.getClass().getSimpleName());
            throw exception;
        } finally {
            long durationMs = (System.nanoTime() - startedAt) / 1_000_000L;
            log.info("http.event=request_completed method={} path={} status={} durationMs={}",
                    request.getMethod(), request.getServletPath(), response.getStatus(), durationMs);
            MDC.remove(REQUEST_ID);
        }
    }
}
