package com.mokatest.platform.demos.domain.ui.dto.user;


import lombok.Data;

@Data
public class UserInfoDTO {
    private String username;
    private String password;
    /** 注册时使用：手机号 */
    private String phone;
    /** 注册时使用：短信验证码 */
    private String code;

    /** 登录/发码时使用：图片验证码ID */
    private String captchaId;

    /** 登录/发码时使用：图片验证码 */
    private String captchaCode;
}
