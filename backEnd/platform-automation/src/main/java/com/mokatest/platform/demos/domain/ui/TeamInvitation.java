package com.mokatest.platform.demos.domain.ui;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 团队邀请（个人码邀请 + 对方接受/拒绝）
 *
 * @TableName team_invitation
 */
@TableName("team_invitation")
@Data
public class TeamInvitation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 团队ID
     */
    private Integer teamId;

    /**
     * 邀请人用户ID
     */
    private Long inviterId;

    /**
     * 被邀请人用户ID
     */
    private Long inviteeId;

    /**
     * 接受邀请后同时加入的项目ID
     */
    private Integer projectId;

    /**
     * 接受邀请后分配的项目角色ID
     */
    private Long projectRoleId;

    /**
     * 是否在对方接受后指定为项目管理员：0-否，1-是
     */
    private Integer assignAsProjectAdmin;

    /**
     * 项目角色到期时间，NULL 表示永久
     */
    private Date expireTime;

    /**
     * 邀请过期时间，超过后不可接受/拒绝
     */
    private Date expireAt;

    /**
     * 状态：0-待接受，1-已接受，2-已拒绝
     */
    private Integer status;

    /**
     * 接受/拒绝时间
     */
    private Date respondedAt;

    /**
     * 邀请时间
     */
    private Date createdAt;

    /**
     * 更新时间
     */
    private Date updatedAt;
}
