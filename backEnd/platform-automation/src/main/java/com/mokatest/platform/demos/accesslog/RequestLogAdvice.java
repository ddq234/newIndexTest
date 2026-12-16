package com.mokatest.platform.demos.accesslog;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.config.saTokenConfig.ProjectContextHolder;
import com.mokatest.platform.demos.config.saTokenConfig.TeamContextHolder;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.MethodParameter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;

/** Collect only values already resolved by MVC. Never wrap, buffer or replay streams. */
@ControllerAdvice
public class RequestLogAdvice extends RequestBodyAdviceAdapter implements HandlerInterceptor, ResponseBodyAdvice<Object> {
    private final Properties names = new Properties();
    private static final Set<String> PUBLIC_ERRORS = Set.of("无权执行该操作", "未登录", "服务器异常", "用户名或密码错误",
            "账号已被禁用", "图片验证码错误或已失效", "缺少参数", "参数校验失败", "接口不存在", "缺少来源接口ID");

    public RequestLogAdvice() throws IOException {
        try (var input = new ClassPathResource("access-api-names.properties").getInputStream()) {
            names.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        AccessEvent event = AccessEvent.get(request);
        if (event == null || request.getDispatcherType() != DispatcherType.REQUEST) return true;
        if (handler instanceof HandlerMethod method) {
            String key = method.getBeanType().getSimpleName() + "." + method.getMethod().getName();
            event.fields.put("apiName", names.getProperty(key, key));
        }
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern != null) event.fields.put("uri", request.getContextPath() + pattern);
        event.team = TeamContextHolder.getTeamId();
        event.project = ProjectContextHolder.getProjectId();
        if (!request.getServletPath().equals("/user/login")) identity(event);
        event.params.body(request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE));
        event.params.body(request.getParameterMap());
        return true;
    }

    public static void serverFailure(Throwable ex) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            AccessEvent event = AccessEvent.get(attrs.getRequest());
            if (event != null) {
                event.failure = ex.getClass().getSimpleName();
                event.serverError = true;
            }
        }
    }

    static void identity(AccessEvent event) {
        try {
            Object id = StpUtil.getLoginIdDefaultNull();
            if (id == null) return;
            event.fields.put("userId", Long.parseLong(id.toString()));
            var session = StpUtil.getSession(false);
            Object name = session == null ? null : session.get("accessLogUsername");
            if (name instanceof String username) {
                if (username.contains("@") || username.matches("[0-9]{11,18}")) username = "***";
                event.fields.put("username", username.substring(0, Math.min(64, username.length())));
            }
        } catch (RuntimeException ignored) {
            // Anonymous requests and sessions created before rollout need no extra database lookup.
        }
    }

    @Override
    public boolean supports(MethodParameter parameter, Type type, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage input, MethodParameter parameter, Type type,
                                Class<? extends HttpMessageConverter<?>> converter) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            AccessEvent event = AccessEvent.get(attrs.getRequest());
            if (event != null) event.params.body(body);
        }
        return body;
    }

    @Override
    public boolean supports(MethodParameter parameter, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter parameter, MediaType type,
                                  Class<? extends HttpMessageConverter<?>> converter,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof SaResult result && request instanceof ServletServerHttpRequest servlet) {
            AccessEvent event = AccessEvent.get(servlet.getServletRequest());
            if (event != null) {
                event.code = result.getCode();
                if (event.code == 200 && !event.fields.containsKey("userId")) identity(event);
                if (event.code != 200) {
                    String message = result.getMsg();
                    event.fields.put("msg", message != null && PUBLIC_ERRORS.contains(message) ? message : "业务请求失败");
                }
            }
        }
        return body;
    }
}
