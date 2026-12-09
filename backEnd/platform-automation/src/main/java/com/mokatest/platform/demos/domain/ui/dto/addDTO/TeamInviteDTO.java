package com.mokatest.platform.demos.domain.ui.dto.addDTO;

import lombok.Data;

/**
 * 按个人码邀请成员参数
 */
@Data
public class TeamInviteDTO {

    /**
     * 团队ID
     */
    private Integer teamId;

    /**
     * 被邀请人的个人码
     */
    private String userCode;

    /**
     * 是否同时分配项目角色（可选）
     */
    private Boolean assignProjectRole;

    /**
     * 项目ID
     */
    private Integer projectId;

    /**
     * 项目角色ID（为空时默认项目成员）
     */
    private Long projectRoleId;

    /**
     * 是否指定为项目管理员（接受后生效）
     */
    private Boolean assignAsProjectAdmin;

    /**
     * 项目角色到期时间（yyyy-MM-dd HH:mm:ss），为空表示永久
     */
    private String expireTime;

    /**
     * 邀请过期时间（yyyy-MM-dd HH:mm:ss），为空默认 7 天
     */
    private String expireAt;
}
