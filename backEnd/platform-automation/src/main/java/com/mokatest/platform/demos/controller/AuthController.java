package com.mokatest.platform.demos.controller;

import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.register.RegisterProperties;
import com.mokatest.platform.demos.service.SmsCodeService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 免登录的认证相关接口：注册开关查询、短信验证码发送。
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Resource
    private RegisterProperties registerProperties;

    @Resource
    private SmsCodeService smsCodeService;

    /**
     * 前端据此决定是否显示「注册账号」入口。
     * 注册需要验证码，所以注册开关和发码开关都打开才算开放。
     */
    @GetMapping("/public-config")
    public SaResult publicConfig() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("registerEnabled", registerProperties.isEnabled() && registerProperties.isSmsEnabled());
        data.put("smsEnabled", registerProperties.isSmsEnabled());
        data.put("smsProvider", registerProperties.getSmsProvider());
        return SaResult.data(data);
    }

    /**
     * 发送注册验证码（无需登录，靠频控 + 验证码防刷）
     */
    @PostMapping("/sms/send")
    public SaResult sendSmsCode(@RequestBody(required = false) Map<String, String> body,
                                HttpServletRequest request) {
        String phone = body == null ? null : body.get("phone");
        return smsCodeService.sendRegisterCode(phone, resolveIp(request));
    }

    /**
     * 取真实客户端 IP：nginx 反代后 getRemoteAddr 是网关地址，需读转发头
     */
    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
