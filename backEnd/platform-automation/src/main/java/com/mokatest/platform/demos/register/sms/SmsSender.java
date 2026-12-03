package com.mokatest.platform.demos.register.sms;

/**
 * 短信发送通道。
 *
 * <p>通过 {@link #provider()} 与配置项 mokatest.register.sms-provider 匹配，
 * 新增通道时只需要实现本接口并注册为 Spring Bean。</p>
 */
public interface SmsSender {

    /**
     * 通道标识，需与配置值一致，例如 log / tencent
     */
    String provider();

    /**
     * 发送验证码短信
     *
     * @param phone      手机号
     * @param code       验证码
     * @param ttlSeconds 有效期（秒），用于短信文案
     */
    void send(String phone, String code, int ttlSeconds) throws Exception;
}
