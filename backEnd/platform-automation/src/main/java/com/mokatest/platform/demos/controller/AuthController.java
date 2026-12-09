package com.mokatest.platform.demos.controller;

import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.register.RegisterProperties;
import com.mokatest.platform.demos.service.AuthRateLimitService;
import com.mokatest.platform.demos.service.CaptchaService;
import com.mokatest.platform.demos.service.SmsCodeService;
import com.mokatest.platform.demos.util.IpUtil;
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

    @Resource
    private CaptchaService captchaService;

    @Resource
    private AuthRateLimitService authRateLimitService;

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
     * 获取图片验证码（登录、注册发送短信前使用）
     */
    @GetMapping("/captcha")
    public SaResult captcha() {
        return captchaService.generate();
    }

    /**
     * 发送注册验证码（无需登录，靠图片验证码 + IP 频控 + 手机号频控防刷）
     */
    @PostMapping("/sms/send")
    public SaResult sendSmsCode(@RequestBody(required = false) Map<String, String> body,
                                HttpServletRequest request) {
        String ip = IpUtil.getClientIp(request);
        String phone = body == null ? null : body.get("phone");
        // 精确层按 IP + 手机号限流，兜底层按 IP 限流
        String blocked = authRateLimitService.checkRegisterBlocked(ip, phone);
        if (blocked != null) {
            return SaResult.error(blocked);
        }
        String captchaId = body == null ? null : body.get("captchaId");
        String captchaCode = body == null ? null : body.get("captchaCode");
        if (!captchaService.validate(captchaId, captchaCode)) {
            return SaResult.error("图片验证码错误或已失效");
        }
        return smsCodeService.sendRegisterCode(phone, ip);
    }
}
