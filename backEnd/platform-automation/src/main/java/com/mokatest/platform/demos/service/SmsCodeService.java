package com.mokatest.platform.demos.service;

import cn.dev33.satoken.util.SaResult;

/**
 * 短信验证码服务
 */
public interface SmsCodeService {

    /**
     * 生成并发送注册验证码
     *
     * @param phone 手机号
     * @param ip    请求方 IP（用于频控）
     */
    SaResult sendRegisterCode(String phone, String ip);

    /**
     * 校验并消费验证码
     *
     * @return null 表示校验通过并已标记使用；否则返回给前端的错误提示
     */
    String verifyAndConsume(String phone, String code, String scene);
}
