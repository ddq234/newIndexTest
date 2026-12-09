package com.mokatest.platform.demos.domain.ui;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 登录/注册失败次数限流
 *
 * @TableName auth_rate_limit
 */
@TableName("auth_rate_limit")
@Data
public class AuthRateLimit {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 场景：LOGIN-登录，REGISTER-注册
     */
    private String scope;

    /**
     * 客户端IP
     */
    private String ip;

    /**
     * 精确层对象：登录=用户名，注册=手机号；IP兜底层为空
     */
    private String subject;

    /**
     * 窗口内失败次数
     */
    private Integer failCount;

    /**
     * 失败计数窗口开始时间
     */
    private Date windowStart;

    /**
     * 封禁截止时间
     */
    private Date blockedUntil;

    /**
     * 更新时间
     */
    private Date updatedAt;
}
