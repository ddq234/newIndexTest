package com.mokatest.platform.demos.domain.ui.vo;

import lombok.Data;

import java.util.Date;

/**
 * 团队升级申请 VO（审批列表/申请人查看）
 */
@Data
public class TeamUpgradeRequestVO {

    /**
     * 申请ID
     */
    private Long id;

    /**
     * 团队ID
     */
    private Integer teamId;

    /**
     * 团队当前名称（团队已删除时为空）
     */
    private String currentTeamName;

    /**
     * 申请升级后的团队名称
     */
    private String teamName;

    /**
     * 申请升级后的团队描述
     */
    private String description;

    /**
     * 申请人ID
     */
    private Long applicantId;

    /**
     * 申请人显示名（昵称优先，其次用户名）
     */
    private String applicantName;

    /**
     * 状态：0-待审批，1-已通过，2-已驳回
     */
    private Integer status;

    /**
     * 审批人ID
     */
    private Long reviewerId;

    /**
     * 审批人显示名
     */
    private String reviewerName;

    /**
     * 审批意见/驳回原因
     */
    private String reviewRemark;

    /**
     * 审批时间
     */
    private Date reviewedAt;

    /**
     * 申请时间
     */
    private Date createdAt;
}
