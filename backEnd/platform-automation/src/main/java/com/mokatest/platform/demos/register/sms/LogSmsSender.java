package com.mokatest.platform.demos.register.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 日志模式发送通道：不真正发短信，把验证码打到后端日志里。
 *
 * <p>用于没有短信服务商账号时的内网联调，或临时开通注册时人工取码。
 * 开启方式：SMS_PROVIDER=log。日志里的验证码等同敏感信息，用完记得关掉开关。</p>
 */
@Slf4j
@Component
public class LogSmsSender implements SmsSender {

    @Override
    public String provider() {
        return "log";
    }

    @Override
    public void send(String phone, String code, int ttlSeconds) {
        log.info("[SMS][log] 验证码 phone={} code={} ttl={}s（log 通道：未真发短信，仅打印到后端日志）",
                phone, code, ttlSeconds);
    }
}
