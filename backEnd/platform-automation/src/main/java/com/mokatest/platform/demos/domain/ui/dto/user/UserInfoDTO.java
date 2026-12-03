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
}
