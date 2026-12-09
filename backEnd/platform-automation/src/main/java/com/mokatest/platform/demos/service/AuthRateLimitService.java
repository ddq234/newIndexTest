package com.mokatest.platform.demos.service;

/**
 * 登录/注册失败次数限流（两层）：
 * <ul>
 *   <li>精确层：IP + 用户名（登录）/ IP + 手机号（注册），默认 10 次 / 3 小时 → 封 3 小时</li>
 *   <li>兜底层：纯 IP，默认登录 50 次 / 15 分钟 → 封 30 分钟；注册 30 次 / 1 小时 → 封 30 分钟</li>
 * </ul>
 */
public interface AuthRateLimitService {

    /**
     * 返回 null 表示允许登录，否则返回封禁提示
     */
    String checkLoginBlocked(String ip, String username);

    /**
     * 返回 null 表示允许注册/发码，否则返回封禁提示
     */
    String checkRegisterBlocked(String ip, String phone);

    void recordLoginFailure(String ip, String username);

    void recordRegisterFailure(String ip, String phone);

    /**
     * 登录成功：只清空精确层，不清 IP 兜底层，避免攻击者用正常账号重置总量
     */
    void clearLoginFailures(String ip, String username);

    /**
     * 注册成功：只清空精确层
     */
    void clearRegisterFailures(String ip, String phone);
}
