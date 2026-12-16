package com.mokatest.platform.demos.accesslog;

import cn.dev33.satoken.util.SaResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mokatest.platform.demos.config.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class RequestLoggingTest {
    @TempDir Path dir;
    private final ObjectMapper json = new ObjectMapper();

    @RestController
    static class APIController {
        @PostMapping("/interface/saveCase")
        public SaResult saveCase(@RequestBody Map<String,Object> request) {
            return SaResult.ok().setData("private-response");
        }
        @GetMapping("/cases/{caseId}")
        public SaResult denied() { return SaResult.code(403).setMsg("private-error"); }
        @GetMapping("/failure")
        public void fail() { throw new IllegalStateException("private-exception"); }
    }

    private String contents(String prefix) throws Exception {
        try (var files = Files.list(dir.resolve(prefix))) {
            return Files.readString(files.filter(p -> p.toString().endsWith(".log")).findFirst().orElseThrow());
        }
    }

    @Test void realMvcChainWritesSafeJsonAndCorrelatedStack() throws Exception {
        var writer = new RequestLogWriter(dir, DataSize.ofGigabytes(4), DataSize.ofGigabytes(2));
        var advice = new RequestLogAdvice();
        var mvc = MockMvcBuilders.standaloneSetup(new APIController())
                .setControllerAdvice(advice, new GlobalExceptionHandler()).addInterceptors(advice)
                .addFilters(new RequestLogFilter(writer, true, 60_000)).build();
        writer.start();
        String trace;
        try {
            mvc.perform(post("/api/interface/saveCase").contextPath("/api").param("page", "3")
                    .param("token", "private-query").header("X-Real-IP", "192.0.2.3")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"sourceDratId\":38,\"password\":\"private-password\"}"));
            mvc.perform(get("/api/cases/17").contextPath("/api"));
            trace = mvc.perform(get("/api/failure").contextPath("/api")).andReturn().getResponse().getHeader("X-Trace-Id");
            assertNotNull(trace);
            assertNull(MDC.get("traceId"));
        } finally { writer.shutdown(); }
        String access = contents("access"), errors = contents("error");
        assertFalse((access + errors).contains("private-"));
        var lines = access.lines().toList();
        assertEquals(3, lines.size());
        var success = json.readTree(lines.get(0));
        assertEquals("保存接口用例", success.path("apiName").asText());
        assertEquals("/api/interface/saveCase", success.path("uri").asText());
        assertEquals("192.0.2.3", success.path("ip").asText());
        assertEquals(38, success.path("params").path("sourceDratId").asInt());
        assertEquals(3, success.path("params").path("page").asInt());
        var denied = json.readTree(lines.get(1));
        assertEquals(403, denied.path("code").asInt());
        assertEquals(200, denied.path("httpStatus").asInt());
        assertEquals(17, denied.path("params").path("caseId").asInt());
        assertEquals("WARN", denied.path("level").asText());
        var failed = json.readTree(lines.get(2));
        assertEquals("ERROR", failed.path("level").asText());
        assertEquals(trace, failed.path("traceId").asText());
        assertTrue(errors.contains(trace));
        assertTrue(errors.contains("IllegalStateException"));
        assertTrue(errors.contains("APIController.fail"));
    }

    @Test void springConfigurationAndShutdownDrain() throws Exception {
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withInitializer(ctx -> ctx.getBeanFactory().setConversionService(
                        new org.springframework.boot.convert.ApplicationConversionService()))
                .withPropertyValues("mokatest.logs.directory=" + dir)
                .withUserConfiguration(RequestLogWriter.class, RequestLogFilter.class, RequestLogAdvice.class)
                .run(ctx -> {
                    assertNull(ctx.getStartupFailure());
                    var filter = ctx.getBean(RequestLogFilter.class);
                    for (int i = 0; i < 32; i++) {
                        var req = new MockHttpServletRequest("GET", "/missing");
                        filter.doFilter(req, new MockHttpServletResponse(), (request, response) ->
                                ((jakarta.servlet.http.HttpServletResponse) response).setStatus(404));
                    }
                });
        var records = contents("access").lines().toList();
        assertEquals(32, records.size());
        assertEquals(404, json.readTree(records.get(31)).path("httpStatus").asInt());
    }

    @Test void asyncCompletionOnceAndHealthSkipped() throws Exception {
        var writer = new RequestLogWriter(dir, DataSize.ofGigabytes(4), DataSize.ofGigabytes(2));
        var filter = new RequestLogFilter(writer, false, 0);
        writer.start();
        try {
            var health = new MockHttpServletRequest("GET", "/api/actuator/health");
            health.setContextPath("/api");
            filter.doFilter(health, new MockHttpServletResponse(), (req,res) -> {});
            var request = new MockHttpServletRequest("GET", "/stream");
            request.setAsyncSupported(true);
            request.addHeader("X-Real-IP", "192.0.2.3");
            var response = new MockHttpServletResponse();
            filter.doFilter(request, response, (req,res) -> req.startAsync(req,res));
            request.getAsyncContext().complete();
            AccessEvent.get(request).finish(response, writer, 0);
        } finally { writer.shutdown(); }
        String line = contents("access");
        assertEquals(1, line.lines().count());
        assertTrue(json.readTree(line).path("slow").asBoolean());
        assertFalse(line.contains("192.0.2.3"));
    }
}
