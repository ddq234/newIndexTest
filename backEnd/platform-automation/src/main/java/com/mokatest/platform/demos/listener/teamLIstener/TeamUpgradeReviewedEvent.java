package com.mokatest.platform.demos.listener.teamLIstener;

import org.springframework.context.ApplicationEvent;

/**
 * 个人团队升级申请审批完成事件
 *
 * 由 platform-automation 发布，platform-qa 的消息监听器消费后给申请人发站内信
 * （qa 模块依赖 automation，反向依赖会形成循环，因此用事件解耦）。
 */
public class TeamUpgradeReviewedEvent extends ApplicationEvent {

    /**
     * 团队ID
     */
    private final Integer teamId;

    /**
     * 申请人用户ID
     */
    private final Long applicantId;

    /**
     * 审批人用户ID
     */
    private final Long reviewerId;

    /**
     * 审批人显示名
     */
    private final String reviewerName;

    /**
     * 是否通过
     */
    private final boolean approved;

    /**
     * 审批前团队名称
     */
    private final String currentTeamName;

    /**
     * 申请升级后的团队名称
     */
    private final String requestedTeamName;

    /**
     * 审批意见/驳回原因
     */
    private final String reviewRemark;

    public TeamUpgradeReviewedEvent(Object source, Integer teamId, Long applicantId, Long reviewerId,
                                    String reviewerName, boolean approved, String currentTeamName,
                                    String requestedTeamName, String reviewRemark) {
        super(source);
        this.teamId = teamId;
        this.applicantId = applicantId;
        this.reviewerId = reviewerId;
        this.reviewerName = reviewerName;
        this.approved = approved;
        this.currentTeamName = currentTeamName;
        this.requestedTeamName = requestedTeamName;
        this.reviewRemark = reviewRemark;
    }

    public Integer getTeamId() {
        return teamId;
    }

    public Long getApplicantId() {
        return applicantId;
    }

    public Long getReviewerId() {
        return reviewerId;
    }

    public String getReviewerName() {
        return reviewerName;
    }

    public boolean isApproved() {
        return approved;
    }

    public String getCurrentTeamName() {
        return currentTeamName;
    }

    public String getRequestedTeamName() {
        return requestedTeamName;
    }

    public String getReviewRemark() {
        return reviewRemark;
    }
}
