package com.mokatest.platform.demos.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 登录/注册限流参数
 *
 * 默认值：
 *   登录精确层（IP+用户名）：10 次 / 3 小时窗口，封 3 小时
 *   登录兜底层（IP）：50 次 / 15 分钟窗口，封 30 分钟
 *   注册精确层（IP+手机号）：10 次 / 3 小时窗口，封 3 小时
 *   注册兜底层（IP）：30 次 / 1 小时窗口，封 30 分钟
 *
 * 需要调整时改 application.yaml 的 mokatest.auth.* 后重新部署即可。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mokatest.auth")
public class AuthSecurityProperties {

    private int loginPairMaxFailures = 10;
    private int loginPairWindowMinutes = 180;
    private int loginPairBlockMinutes = 180;

    private int loginIpMaxFailures = 50;
    private int loginIpWindowMinutes = 15;
    private int loginIpBlockMinutes = 30;

    private int registerPairMaxFailures = 10;
    private int registerPairWindowMinutes = 180;
    private int registerPairBlockMinutes = 180;

    private int registerIpMaxFailures = 30;
    private int registerIpWindowMinutes = 60;
    private int registerIpBlockMinutes = 30;
}
