package com.mokatest.platform.demos.accesslog;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.AbstractList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SafeParamsTest {
    private enum Method { POST }

    private static class Page {
        private final Integer pageSize = 25;
    }

    private static class Request extends Page {
        private final Integer sourceDratId = 18;
        private final Method requestMethod = Method.POST;
        private final String apiName = "自由文本";
        private final Integer code = 123456;
        private final Object authConfig = this;
        private static final int teamId = 99;

        public Integer getSourceDratId() { throw new AssertionError("不要调用 DTO getter"); }
        public Object getAuthConfig() { throw new AssertionError("不要读取嵌套配置"); }
        @Override public String toString() { throw new AssertionError("不要序列化 DTO"); }
    }

    @Test
    void combinesQueryPathFormAndInheritedDtoFields() {
        SafeParams params = new SafeParams();
        params.add("projectId", new String[]{"35"});
        params.add("id", "2");
        params.add("status", "SUCCESS");
        params.add("code", "123456");
        params.body(new Request());
        assertEquals(Map.of("projectId", 35L, "id", 2L, "status", "SUCCESS", "sourceDratId", 18,
                "requestMethod", "POST", "pageSize", 25), params.result());
    }

    @Test
    void neverLogsCodesSecretsFreeTextOrNestedValues() {
        SafeParams params = new SafeParams();
        for (String key : List.of("code", "smsCode", "captcha", "password", "Authorization", "token", "apiKey",
                "sessionId", "username", "name", "description", "requestPath", "prompt", "sql", "unknownId")) {
            params.add(key, "123456");
        }
        params.body(Map.of("code", 123456, "teamId", 12, "requestMethod", "秘密", "query", Map.of("id", 1),
                "id", new Request(), "projectId", List.of(9), "body", new Request(), "type", "SECRET"));
        assertEquals(Map.of("teamId", 12), params.result());
    }

    @Test
    void dropsInvalidValuesWithoutStringifyingThem() {
        SafeParams params = new SafeParams();
        params.add(null, 1);
        params.add("id", null);
        params.add("projectId", "1\r\nFORGED");
        params.add("pageSize", "9".repeat(100_000));
        params.add("status", "SUCCESS\n");
        params.add("apiType", "1");
        params.add("userId", "１２３");
        params.add("sourceId", "9999999999999999999");
        params.add("id", 1.25);
        params.body("{\"id\":77}");
        assertTrue(params.result().isEmpty());
    }

    @Test
    void batchSamplesOnlyFirstTenAndKeepsTheCount() {
        SafeParams params = new SafeParams();
        params.body(new AbstractList<Integer>() {
            @Override public Integer get(int i) {
                assertTrue(i < 10);
                return i + 1;
            }
            @Override public int size() { return 1_000_000; }
        });
        assertEquals(Map.of("ids", List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), "idsCount", 1_000_000,
                "truncated", true), params.result());
    }

    @Test
    void acceptsNamedIdBatchesWithoutExpandingNestedElements() {
        SafeParams params = new SafeParams();
        params.add("caseIds", new String[]{"1", "2"});
        params.add("sceneIds", new String[]{"3,4"});
        params.body(Map.of("ids", List.of(12, new Request(), Map.of("id", 13), "private")));
        assertEquals(Map.of("caseIds", List.of(1L, 2L), "sceneIds", List.of(3L, 4L),
                "ids", List.of(12), "idsCount", 4, "truncated", true), params.result());
    }

    @Test
    void stopsScanningHugeBodies() {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < 64; i++) body.put("other" + i, i);
        body.put("id", 1);
        SafeParams params = new SafeParams();
        params.body(body);
        assertEquals(Map.of("truncated", true), params.result());
    }

    @Test
    void serializedSnapshotNeverExceedsUtf8Budget() throws Exception {
        SafeParams params = new SafeParams();
        params.add("teamId", Long.MAX_VALUE);
        Map<String, Object> first = params.result();
        for (String name : List.of("ids", "caseIds", "planCaseIds", "setIds", "sceneIds", "stepIds",
                "elementIds", "userIds", "apiIds")) {
            params.add(name, java.util.Collections.nCopies(10, Long.MAX_VALUE));
        }
        Map<String, Object> snapshot = params.result();
        assertEquals(Map.of("teamId", Long.MAX_VALUE), first);
        assertEquals(true, snapshot.get("truncated"));
        assertTrue(snapshot.containsKey("ids"));
        assertTrue(new ObjectMapper().writeValueAsBytes(snapshot).length <= 1024);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.put("id", 1));
    }
}
