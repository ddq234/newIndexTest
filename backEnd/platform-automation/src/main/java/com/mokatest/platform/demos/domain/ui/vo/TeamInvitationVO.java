package com.mokatest.platform.demos.domain.ui.vo;

import lombok.Data;

import java.util.Date;

/**
 * 团队邀请 VO
 */
@Data
public class TeamInvitationVO {

    private Long id;

    private Integer teamId;

    /**
     * 团队名称（团队已删除时为空）
     */
    private String teamName;

    private Long inviterId;

    /**
     * 邀请人显示名（昵称优先，其次用户名）
     */
    private String inviterName;

    private Long inviteeId;

    /**
     * 被邀请人显示名（发出邀请列表展示用）
     */
    private String inviteeName;

    private Integer projectId;

    private String projectName;

    private Long projectRoleId;

    private String projectRoleName;

    /**
     * 是否指定为项目管理员
     */
    private Integer assignAsProjectAdmin;

    private Date expireTime;

    /**
     * 邀请过期时间
     */
    private Date expireAt;

    /**
     * 状态：0-待接受，1-已接受，2-已拒绝，3-已撤回，4-已过期
     */
    private Integer status;

    private Date createdAt;

    private Date respondedAt;
}
