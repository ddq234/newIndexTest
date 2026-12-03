package com.mokatest.platform.demos.register.sms;

import org.springframework.stereotype.Component;

/**
 * 腾讯云短信通道（预留实现）。
 *
 * <p>要启用真实短信，按下面步骤补齐后把 SMS_PROVIDER 改成 tencent：</p>
 * <ol>
 *   <li>在 platform-automation/pom.xml 引入
 *       {@code com.tencentcloudapi:tencentcloud-sdk-java-sms}</li>
 *   <li>在配置里补 SecretId / SecretKey / SdkAppId / 签名内容 / 模板ID
 *       （均建议从环境变量注入，不要写死在仓库）</li>
 *   <li>在 {@link #send(String, String, int)} 内调用 SendSms 接口，
 *       模板参数一般传验证码和有效期</li>
 * </ol>
 *
 * <p>未配置上述内容前调用本通道会直接报错，避免误以为短信已经发出去。</p>
 */
@Component
public class TencentSmsSender implements SmsSender {

    @Override
    public String provider() {
        return "tencent";
    }

    @Override
    public void send(String phone, String code, int ttlSeconds) {
        throw new UnsupportedOperationException(
                "腾讯云短信通道尚未接入：请先按 TencentSmsSender 注释配置 SDK 与密钥，或把 SMS_PROVIDER 改回 log");
    }
}
