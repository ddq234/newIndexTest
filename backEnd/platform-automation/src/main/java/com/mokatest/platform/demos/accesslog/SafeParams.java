package com.mokatest.platform.demos.accesslog;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 每个请求独享。只摘取顶层白名单字段，绝不序列化原对象、调用业务 getter 或展开嵌套配置。 */
final class SafeParams {
    private static final int MAX_FIELDS = 64;
    private static final int MAX_IDS = 10;
    private static final int MAX_BYTES = 1024;

    // 不能按后缀猜测是否安全，尤其不能收录 code（验证码）、文件名、请求内容等字段。
    private static final Set<String> NUMBERS = Set.of(
            "id", "parentId", "projectId", "teamId", "userId", "roleId", "folderId", "moduleId",
            "apiId", "apiRequestId", "sourceId", "sourceDratId", "envId", "environmentId", "templateId",
            "caseId", "testCaseId", "setId", "planCaseId", "planId", "testPlanId", "reviewId",
            "requirementId", "bugId", "sceneId", "taskId", "reportId", "stepId", "elementId",
            "page", "pageNum", "pageNo", "pageSize", "current", "size", "limit", "offset", "sort");
    private static final Set<String> BATCHES = Set.of(
            "ids", "caseIds", "planCaseIds", "setIds", "sceneIds", "stepIds", "elementIds", "userIds", "apiIds");
    private static final Map<String, Set<String>> ENUMS = Map.of(
            "requestMethod", Set.of("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS"),
            "apiNode", Set.of("INTERFACE", "FOLDER"),
            "apiType", Set.of("HTTP", "TCP", "SQL", "WEBSOCKET", "DUBBO"),
            "status", Set.of("SUCCESS", "FAIL", "FAILED", "RUNNING", "PENDING", "PASS", "SKIP", "BLOCKED", "DONE"),
            "priority", Set.of("P0", "P1", "P2", "P3", "P4", "HIGH", "MEDIUM", "LOW"));

    private static boolean allowed(String key) {
        return key != null && key.length() <= 24 && (NUMBERS.contains(key) || BATCHES.contains(key)
                || ENUMS.containsKey(key) || "type".equals(key));
    }

    // 只缓存字段元数据，兼容继承分页参数的 DTO 和 record，不缓存请求值。
    private static final ClassValue<List<Field>> DTO_FIELDS = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            List<Field> fields = new ArrayList<>();
            for (Class<?> c = type; c != null && c.getName().startsWith("com.mokatest.platform."); c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()
                            && allowed(field.getName()) && field.trySetAccessible()) {
                        fields.add(field);
                        if (fields.size() == MAX_FIELDS) return fields;
                    }
                }
            }
            return fields;
        }
    };

    private final Map<String, Object> summary = new LinkedHashMap<>();
    private int remaining = MAX_BYTES - "{\"truncated\":true}".length();
    private boolean truncated;

    SafeParams() {
    }

    void add(String name, Object value) {
        if (value == null || !allowed(name) || summary.containsKey(name)) return;
        if (BATCHES.contains(name)) {
            batch(name, value);
            return;
        }
        // Servlet 参数表的值通常是 String[]，单值字段只取第一个。
        if (value instanceof String[] strings) {
            if (strings.length == 0 || strings[0] == null) return;
            value = strings[0];
        }
        Set<String> choices = ENUMS.get(name);
        if (choices != null) {
            String token = value instanceof Enum<?> e ? e.name() : value instanceof String s ? s : null;
            if (token != null && token.length() <= 24 && choices.contains(token)) {
                put(name, token, token.length() + 2);
                return;
            }
            if (!"status".equals(name) && !"priority".equals(name)) return;
        }
        Number number = integer(value);
        if (number != null) put(name, number, 20);
    }

    void body(Object value) {
        if (value == null) return;
        try {
            if (value instanceof Map<?, ?> map) {
                int seen = 0;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (++seen > MAX_FIELDS) {
                        truncated = true;
                        break;
                    }
                    if (entry.getKey() instanceof String key && allowed(key)) add(key, entry.getValue());
                }
            } else if (value instanceof List<?> || value instanceof int[] || value instanceof long[]) {
                batch("ids", value);
            } else {
                for (Field field : DTO_FIELDS.get(value.getClass())) add(field.getName(), field.get(value));
            }
        } catch (IllegalAccessException | RuntimeException ignored) {
            // 摘要失败不能干扰业务，也不能回退到打印原始内容或异常信息。
            truncated = true;
        }
    }

    private void batch(String name, Object value) {
        if (summary.containsKey(name)) return;
        if (value instanceof String[] strings && strings.length == 1 && strings[0] != null) value = strings[0];
        if (value instanceof String s) {
            if (s.length() > 256) {
                truncated = true;
                return;
            }
            value = s.split(",", -1);
        }
        List<?> list = value instanceof List<?> values ? values : null;
        if (list == null && !(value instanceof String[] || value instanceof Integer[] || value instanceof Long[]
                || value instanceof int[] || value instanceof long[])) return;
        int count = list != null ? list.size() : Array.getLength(value);
        List<Number> ids = new ArrayList<>(MAX_IDS);
        for (int i = 0; i < Math.min(count, MAX_IDS); i++) {
            Number id = integer(list != null ? list.get(i) : Array.get(value, i));
            if (id != null) ids.add(id);
        }
        if (!ids.isEmpty()) put(name, List.copyOf(ids), 2 + ids.size() * 21);
        if (count > ids.size()) {
            put(name + "Count", count, 10);
            truncated = true;
        }
    }

    // 不接受任意 Number、浮点数、超长数字或非 ASCII 数字，避免隐式调用外部类型的转换方法。
    private static Number integer(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            Number n = (Number) value;
            return n.longValue() >= 0 ? n : null;
        }
        if (!(value instanceof String s) || s.isEmpty() || s.length() > 19) return null;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < '0' || s.charAt(i) > '9') return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    // 所有输出键和枚举均为无需转义的 ASCII。按紧凑 JSON 上界扣减预算，预留花括号和截断标记。
    private void put(String key, Object value, int maxValueBytes) {
        int bytes = key.length() + 4 + maxValueBytes; // ,"key":value
        if (bytes > remaining) {
            truncated = true;
        } else if (summary.putIfAbsent(key, value) == null) {
            remaining -= bytes;
        }
    }

    Map<String, Object> result() {
        Map<String, Object> snapshot = new LinkedHashMap<>(summary);
        if (truncated) snapshot.put("truncated", true);
        return Collections.unmodifiableMap(snapshot);
    }
}
