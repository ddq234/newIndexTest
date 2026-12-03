package com.mokatest.platform.demos.domain.ui;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 短信验证码
 *
 * @TableName sms_code
 */
@TableName(value = "sms_code")
@Data
public class SmsCode {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 验证码（6 位数字）
     */
    private String code;

    /**
     * 业务场景：register-注册
     */
    private String scene;

    /**
     * 过期时间
     */
    private Date expireAt;

    /**
     * 是否已使用：0-未使用，1-已使用
     */
    private Integer used;

    /**
     * 已输错次数
     */
    private Integer attempts;

    /**
     * 请求发送的客户端 IP
     */
    private String ip;

    /**
     * 创建时间
     */
    private Date createTime;
}
