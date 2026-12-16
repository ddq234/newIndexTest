package com.mokatest.platform.demos.accesslog;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLogFilter extends OncePerRequestFilter {
    private final RequestLogWriter writer;
    private final boolean trustProxy;
    private final long slowMs;

    RequestLogFilter(RequestLogWriter writer, @Value("${mokatest.logs.trust-proxy:false}") boolean trustProxy,
                     @Value("${mokatest.logs.slow-ms:2000}") long slowMs) {
        this.writer = writer;
        this.trustProxy = trustProxy;
        this.slowMs = slowMs;
    }

    @Override protected boolean shouldNotFilterAsyncDispatch() { return false; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        AccessEvent event = AccessEvent.get(request);
        boolean initial = event == null;
        if (initial) {
            event = new AccessEvent(request, trustProxy);
            request.setAttribute(AccessEvent.KEY, event);
            response.setHeader("X-Trace-Id", event.traceId);
        }
        String previous = MDC.get("traceId");
        MDC.put("traceId", event.traceId);
        try {
            chain.doFilter(request, response);
        } catch (ServletException | IOException | RuntimeException | Error ex) {
            event.failure = ex.getClass().getSimpleName();
            event.serverError = true;
            LoggerFactory.getLogger(RequestLogFilter.class).error("Unhandled request failure", ex);
            throw ex;
        } finally {
            if (previous == null) MDC.remove("traceId"); else MDC.put("traceId", previous);
            if (initial) {
                if (request.isAsyncStarted()) {
                    try {
                        request.getAsyncContext().addListener(new Completion(event, response));
                    } catch (IllegalStateException completed) {
                        event.finish(response, writer, slowMs);
                    }
                } else {
                    event.finish(response, writer, slowMs);
                }
            }
        }
    }

    private final class Completion implements AsyncListener {
        private final AccessEvent event;
        private final HttpServletResponse response;
        Completion(AccessEvent event, HttpServletResponse response) {
            this.event = event;
            this.response = response;
        }
        @Override public void onStartAsync(AsyncEvent e) { e.getAsyncContext().addListener(this); }
        @Override public void onComplete(AsyncEvent e) { event.finish(response, writer, slowMs); }
        @Override public void onTimeout(AsyncEvent e) { event.failure = "AsyncTimeout"; }
        @Override public void onError(AsyncEvent e) {
            Throwable cause = e.getThrowable();
            event.failure = cause == null ? "AsyncError" : cause.getClass().getSimpleName();
            event.serverError = true;
            AccessEvent.withTrace(event.traceId, () -> LoggerFactory.getLogger(RequestLogFilter.class).error("Async request failure", cause));
        }
    }
}
