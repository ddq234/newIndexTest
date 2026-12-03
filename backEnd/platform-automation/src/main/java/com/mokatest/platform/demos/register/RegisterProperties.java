package com.mokatest.platform.demos.register;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 注册与短信验证码相关配置。
 *
 * <p>默认全部关闭：只有显式打开 REGISTER_ENABLED / SMS_ENABLED 后，
 * 前端才会出现注册入口，后端才会真正发送验证码并允许注册。</p>
 */
@Data
@Component
public class RegisterProperties {

    /** 注册总开关：关闭时注册接口直接拒绝，前端不显示入口 */
    @Value("${mokatest.register.enabled:false}")
    private boolean enabled;

    /** 短信验证码发送开关：关闭时不生成、不发送验证码 */
    @Value("${mokatest.register.sms-enabled:false}")
    private boolean smsEnabled;

    /** 发送通道：log（写后端日志，便于内网测试） / tencent（腾讯云短信） */
    @Value("${mokatest.register.sms-provider:log}")
    private String smsProvider;

    /** 验证码有效期（秒） */
    @Value("${mokatest.register.code-ttl-seconds:300}")
    private int codeTtlSeconds;

    /** 同一手机号两次发送的最小间隔（秒） */
    @Value("${mokatest.register.send-interval-seconds:60}")
    private int sendIntervalSeconds;

    /** 同一手机号每天最多发送次数 */
    @Value("${mokatest.register.daily-limit:10}")
    private int dailyLimit;

    /** 同一 IP 每小时最多发送次数 */
    @Value("${mokatest.register.ip-hourly-limit:10}")
    private int ipHourlyLimit;

    /** 同一验证码最多允许输错的次数，超过后作废 */
    @Value("${mokatest.register.max-attempts:5}")
    private int maxAttempts;
}
