package com.mokatest.platform.demos.accesslog;

import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** 握手由 HTTP 过滤器记录。后续仅记录连接生命周期，不读取消息、查询串或关闭原因。 */
@Component
public class SocketLog {
    private final RequestLogWriter writer;
    public SocketLog(RequestLogWriter writer) { this.writer = writer; }

    public WebSocketHandler wrap(WebSocketHandler handler, String path) {
        return new WebSocketHandlerDecorator(handler) {
            @Override public void handleTransportError(WebSocketSession session, Throwable error) throws Exception {
                record(session, path, null, error);
                super.handleTransportError(session, error);
            }
            @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
                record(session, path, status, null);
                super.afterConnectionClosed(session, status);
            }
        };
    }

    private void record(WebSocketSession session, String path, CloseStatus status, Throwable error) {
        Map<String,Object> row = new LinkedHashMap<>();
        String trace = (String) session.getAttributes().getOrDefault("accessTrace", "-");
        row.put("traceId", trace);
        row.put("time", RequestLogWriter.TIME.format(Instant.now()));
        row.put("uri", path);
        row.put("level", error == null ? "INFO" : "ERROR");
        row.put("apiName", error == null ? "WebSocket关闭" : "WebSocket传输异常");
        if (status != null) row.put("closeCode", status.getCode());
        if (error != null) {
            row.put("exception", error.getClass().getSimpleName());
            AccessEvent.withTrace(trace, () -> LoggerFactory.getLogger(SocketLog.class).error("WebSocket transport error", error));
        }
        writer.access(row);
    }
}
